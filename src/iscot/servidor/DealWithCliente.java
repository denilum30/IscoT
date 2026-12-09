package iscot.servidor;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;

import iscot.enums.Type;
import iscot.events.Event;
import iscot.events.RegistrationEvent;

public class DealWithCliente extends Thread {

    private final Socket cliente;
    private final IscoTServidor servidor;
    private ObjectOutputStream saida;

    // Um cliente pode registar-se em varias chaves,
    // por isso pode ter varias threads consumidoras. So esta thread lhes mexe.
    private final List<Thread> consumidores = new ArrayList<>();

    public DealWithCliente(Socket cliente, IscoTServidor servidor) {
        this.cliente = cliente;
        this.servidor = servidor;
    }

    public void run() {
        try {
            saida = new ObjectOutputStream(cliente.getOutputStream());
            saida.flush();

            ObjectInputStream ligacao = new ObjectInputStream(cliente.getInputStream());

            while (true) {
                Object recebido = ligacao.readObject();

                if (recebido instanceof RegistrationEvent) {
                    RegistrationEvent registo = (RegistrationEvent) recebido;
                    servidor.registarCliente(registo, this);

                    // Atuador ou Decisor: passa a ouvir a fila desta chave
                    boolean consome = registo.getType() == Type.DECIDER || registo.getType() == Type.ACTUATOR;
                    if (consome && registo.getTargetEventClass() != null) {
                        String chave = registo.getArea().name() + ":" + registo.getTargetEventClass().getName();
                        iniciarConsumidorDeFila(chave);
                    }

                } else if (recebido instanceof Event) {
                    Event evento = (Event) recebido;
                    servidor.encaminharEvento(evento);
                } else {
                    System.out.println("O objeto enviado não é um evento válido.");
                }
            }
        } catch (EOFException e) {
            System.out.println("Ligação fechada pelo cliente.");
        } catch (IOException e) {
            System.err.println("Erro na ligação: " + e.getMessage());
        } catch (ClassNotFoundException e) {
            System.err.println("Classe recebida não reconhecida: " + e.getMessage());
        } finally {
            for (Thread t : consumidores) {
                t.interrupt();   // termina todos os consumidores se a ligacao cair
            }
            try {
                servidor.removerCliente(this);
                cliente.close();
            } catch (IOException e) {
                System.err.println("Erro ao fechar ligação: " + e.getMessage());
            }
        }
    }

    private void iniciarConsumidorDeFila(String chave) {
        EventQueue fila = servidor.obterFila(chave);

        Event inicial = fila.subscrever();

        Thread consumidor = new Thread(() -> {
            Event ultimo = inicial;   // ultimo evento ja tratado por este cliente
            try {
                while (!Thread.currentThread().isInterrupted()) {
                    Event evento = fila.get(ultimo);   // espera por um evento novo a cabeca da fila
                    enviarEvento(evento);              // entrega ao cliente remoto
                    ultimo = evento;
                    fila.consumido(evento);            // conta no latch do servidor
                }
            } catch (InterruptedException e) {
                System.out.println("Consumidor de fila terminado.");
            } catch (IOException e) {
                System.err.println("Erro ao enviar evento da fila para o cliente: " + e.getMessage());
            } finally {
                fila.cancelar(ultimo);
            }
        });

        consumidores.add(consumidor);
        consumidor.start();
    }

    public synchronized void enviarEvento(Event evento) throws IOException {
        saida.writeObject(evento);
        saida.flush();
    }
}