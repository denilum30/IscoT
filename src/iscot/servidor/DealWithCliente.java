package iscot.servidor;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;

import iscot.events.Event;
import iscot.events.RegistrationEvent;

// handler do servidor para uma ligação, uma thread por cliente como pede o enunciado
public class DealWithCliente extends Thread {

    // a socket é a ligação com este cliente, o servidor serve para registar e encaminhar eventos
    private final Socket cliente;
    private final IscoTServidor servidor;
    // identificador unico deste cliente, é dado pelo servidor quando o cliente se liga
    private final int id;
    // escreve objetos para o cliente, a entrada fica local ao run porque só esta thread lê
    private ObjectOutputStream saida;

    // um cliente pode ouvir varios topicos, o ar condicionado ouve dois
    // por isso pode ter varias threads consumidoras, so esta thread lhes mexe
    private final List<Thread> consumidores = new ArrayList<>();

    public DealWithCliente(Socket cliente, IscoTServidor servidor, int id) {
        this.cliente = cliente;
        this.servidor = servidor;
        this.id = id;
    }

    public int getID() {
        return id;
    }

    // corre na thread deste cliente e lê tudo o que ele envia até a ligação acabar
    public void run() {
        try {
            // cria primeiro a saída e faz flush, só depois a entrada
            // a entrada bloqueia a ler o cabeçalho, se os dois lados começassem pela entrada ficavam à espera um do outro
            saida = new ObjectOutputStream(cliente.getOutputStream());
            saida.flush();

            ObjectInputStream ligacao = new ObjectInputStream(cliente.getInputStream());

            while (true) {
                // o readobject bloqueia até o cliente enviar alguma coisa
                Object recebido = ligacao.readObject();

                // o primeiro objeto de cada cliente é o pedido de registo
                if (recebido instanceof RegistrationEvent) {
                    RegistrationEvent registo = (RegistrationEvent) recebido;

                    // o servidor guarda o cliente no mapa certo, se o tipo for inválido recusa a ligação
                    if (!servidor.registarCliente(registo, this)) {
                        System.out.println("Ligação recusada ao cliente " + id);
                        return;
                    }

                    // decisores e atuadores passam a ouvir os topicos que lhes dizem respeito
                    // os sensores só publicam, por isso a lista vem vazia e não têm thread consumidora
                    String[] topicos = servidor.topicosConsumidos(registo.getDeviceType());
                    for (String topico : topicos) {
                        iniciarConsumidorDeFila(registo.getArea().name() + ":" + topico);
                    }

                // qualquer outro evento é uma leitura de sensor ou uma ordem de decisor e vai para a fila do tópico
                } else if (recebido instanceof Event) {
                    Event evento = (Event) recebido;
                    servidor.encaminharEvento(evento);
                } else {
                    System.out.println("O objeto enviado não é um evento válido.");
                }
            }
        // eof quer dizer que o cliente fechou a ligação normalmente
        } catch (EOFException e) {
            System.out.println("Ligação fechada pelo cliente " + id);
        // ioexception acontece por exemplo quando o cliente é fechado à força
        } catch (IOException e) {
            System.err.println("Erro na ligação do cliente " + id + ": " + e.getMessage());
        } catch (ClassNotFoundException e) {
            System.err.println("Classe recebida não reconhecida: " + e.getMessage());
        // o finally corre sempre quando a ligação acaba, seja qual for o motivo
        } finally {
            // interrompe os consumidores parados no wait da fila para terminarem
            for (Thread t : consumidores) {
                t.interrupt();
            }
            try {
                // tira o cliente dos mapas do servidor e fecha a socket
                servidor.removerCliente(this);
                cliente.close();
            } catch (IOException e) {
                System.err.println("Erro ao fechar ligação: " + e.getMessage());
            }
        }
    }

    // cada subscrição tem a sua thread consumidora
    private void iniciarConsumidorDeFila(String chave) {
        final EventQueue fila = servidor.obterFila(chave);

        // subscrever conta este cliente no latch dos próximos eventos e devolve o evento que já estava à cabeça, esse não conta
        // faz se logo aqui, na thread do handler, antes de chegar qualquer evento
        final Event inicial = fila.subscrever();

        // esta thread entrega ao cliente os eventos da fila, um de cada vez
        Thread consumidor = new Thread() {
            public void run() {
                Event ultimo = inicial;
                try {
                    while (true) {
                        Event evento = fila.get(ultimo);   // espera por um evento novo à cabeça da fila
                        enviarEvento(evento);              // entrega ao cliente remoto
                        // guarda o evento para o get não o devolver outra vez enquanto os outros clientes ainda o consomem
                        ultimo = evento;
                        fila.consumido(evento);            // conta no latch do servidor
                    }
                // a interrupção vem do finally do run quando a ligação acaba
                } catch (InterruptedException e) {
                    System.out.println("Consumidor de fila terminado.");
                // falhou a escrever, o cliente provavelmente caiu
                } catch (IOException e) {
                    System.err.println("Erro ao enviar evento da fila para o cliente: " + e.getMessage());
                } finally {
                    // o cancelar tira este cliente da contagem
                    // se ainda não tinha consumido o evento à cabeça conta como consumido para ninguém ficar à espera dele
                    fila.cancelar(ultimo);
                }
            }
        };

        // guarda a thread para o finally do run a poder interromper
        consumidores.add(consumidor);
        consumidor.start();
    }

    // escreve o evento na ligação do cliente
    // é synchronized porque duas threads consumidoras do mesmo cliente podiam escrever ao mesmo tempo no mesmo stream e misturar os bytes
    public synchronized void enviarEvento(Event evento) throws IOException {
        saida.writeObject(evento);
        saida.flush();
    }
}
