package iscot.servidor;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import iscot.enums.Type;
import iscot.events.Event;
import iscot.events.RegistrationEvent;

// servidor central do iscot, aceita as ligações e é dono dos registos e das filas

public class IscoTServidor {

    //um mapa por cada tipo de cliente, com a chave sendo a area ou area:classe do evento
    
    // os mapas servem de registo de quem está ligado, a entrega dos eventos é feita pelas filas
    // o valor é uma lista porque pode haver vários clientes com a mesma área e a mesma função

    private final Map<String, List<DealWithCliente>> sensoresMap = new HashMap<>();
    private final Map<String, List<DealWithCliente>> decisoresMap = new HashMap<>();
    private final Map<String, List<DealWithCliente>> atuadoresMap = new HashMap<>();

    // uma fila por topico (area:classe do evento)
    // cada fila tem o seu despachante e o seu latch, ver eventqueue

    private final Map<String, EventQueue> filasPorTopico = new HashMap<>();

    public static void main(String[] args) { // vai validar o porto que é dado como argumento
        if (args.length != 1) { //se não vier nenhum argumento ou vierem mais que um, vai pedir o porto e termina
            System.out.println("Insira o porto do servidor");
            return;
        }

        int porto;

        
        try {
            porto = Integer.parseInt(args[0]);
        } catch (NumberFormatException e) { //se forem dados letras vai dar erro
            System.err.println("Porto tem de ser um número");
            return;
        }

        // o main é static, por isso cria o objeto servidor para ter acesso aos mapas e às filas

        try {
            new IscoTServidor().StartServer(porto);
        } catch (IOException e) {
            System.err.println("Problema na ligação: " + e.getMessage());
        }
    }

    // abre a porta e fica num ciclo infinito a aceitar clientes

    private void StartServer(int porto) throws IOException {

        // o try com recursos fecha o serversocket sozinho se houver erro
        try (ServerSocket servidor = new ServerSocket(porto)) {
            System.out.println("À espera de clientes no porto " + porto);

            while (true) {

                // o accept bloqueia até chegar um cliente e devolve uma socket só dessa ligação

                Socket cliente = servidor.accept();
                System.out.println("Cliente ligado: " + cliente.getRemoteSocketAddress());

                // cada cliente tem a sua thread dedicada no servidor, como pede o enunciado

                DealWithCliente dealWithCliente = new DealWithCliente(cliente, this);
                
                // o start lança a thread e o ciclo volta logo ao accept
                dealWithCliente.start();
            }
        }
    }

    // devolve a fila do tópico e, se ainda não existir, cria a fila e o seu despachante
    // é synchronized porque várias threads chamam ao mesmo tempo e podiam criar duas filas para o mesmo tópico

    public synchronized EventQueue obterFila(String chave) {
        EventQueue fila = filasPorTopico.get(chave);
        if (fila == null) {
            fila = new EventQueue();
            filasPorTopico.put(chave, fila);

            // o despachante é a thread da fila que escolhe o evento à cabeça e espera pelo latch
            fila.iniciar();
        }
        return fila;
    }

    // guarda o cliente no mapa certo conforme o tipo
    // é synchronized para duas threads não mexerem nos mapas ao mesmo tempo

    public synchronized void registarCliente(RegistrationEvent registo, DealWithCliente dwc) {
        Map<String, List<DealWithCliente>> mapaAlvo;
        String chave;

        // os sensores só precisam da área como chave

        if (registo.getType() == Type.SENSOR) {
            mapaAlvo = sensoresMap;
            chave = registo.getArea().name();
        } else if (registo.getType() == Type.DECIDER || registo.getType() == Type.ACTUATOR) {

            // decisores e atuadores têm de dizer que evento tratam, senão não há forma de os encontrar

            if (registo.getTargetEventClass() == null) {
                System.err.println("Registo inválido: Decisor/Atuador sem targetEventClass");
                return;
            }

            // a chave junta a área e a classe do evento que o cliente trata
            mapaAlvo = (registo.getType() == Type.DECIDER) ? decisoresMap : atuadoresMap;
            chave = registo.getArea().name() + ":" + registo.getTargetEventClass().getName();
        } else {
            System.out.println("Tipo " + registo.getType() + " ignorado.");
            return;
        }

        // se ainda não existe lista para esta chave cria uma nova
        List<DealWithCliente> lista = mapaAlvo.get(chave);
        if (lista == null) {
            lista = new ArrayList<>();
            mapaAlvo.put(chave, lista);
        }
        lista.add(dwc);
        System.out.println("Cliente " + registo.getType() + " registado com a chave: " + chave);
    }

    // o servidor não decide quem recebe, só coloca o evento na fila do tópico
    // quem faz a entrega são as threads consumidoras de cada cliente subscrito
    // não precisa de ser synchronized porque o obterfila já protege o mapa e o put protege a fila

    public void encaminharEvento(Event evento) {

        // a chave é a área do evento mais a classe dele, igual à usada no registo dos clientes
        String chave = evento.getArea().name() + ":" + evento.getClass().getName();
        obterFila(chave).put(evento);
        System.out.println("Evento colocado na fila: " + chave);
    }

    // chamado quando a ligação acaba, tira o cliente das listas de todos os mapas
    // assim nenhum evento é entregue a um cliente que já não existe
    public synchronized void removerCliente(DealWithCliente dwc) {
        for (List<DealWithCliente> lista : sensoresMap.values()) {
            lista.remove(dwc);
        }
        for (List<DealWithCliente> lista : decisoresMap.values()) {
            lista.remove(dwc);
        }
        for (List<DealWithCliente> lista : atuadoresMap.values()) {
            lista.remove(dwc);
        }
        System.out.println("Cliente removido das estruturas do servidor.");
    }
}