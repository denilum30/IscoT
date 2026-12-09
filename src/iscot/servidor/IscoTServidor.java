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
import iscot.events.HighLevelOrderEvent;
import iscot.events.RegistrationEvent;
import iscot.events.SensorEvent;

public class IscoTServidor {

    // Mapas de registo partilhados por tópico
    private final Map<String, List<DealWithCliente>> decisoresMap = new HashMap<>();
    private final Map<String, List<DealWithCliente>> atuadoresMap = new HashMap<>();
    private final Map<String, List<DealWithCliente>> sensoresMap = new HashMap<>();

    // Mapas de filas de eventos por tópico (Produtor-Consumidor)
    private final Map<String, EventQueue> filasPorTopico = new HashMap<>();

    public static void main(String[] args) {
        if (args.length != 1) {
            System.out.println("Insira o porto do servidor");
            return;
        }

        int porto;
        try {
            porto = Integer.parseInt(args[0]);
        } catch (NumberFormatException e) {
            System.err.println("Porto tem de ser um número");
            return;
        }

        try {
            new IscoTServidor().StartServer(porto);
        } catch (IOException e) {
            System.err.println("Problema na ligação: " + e.getMessage());
        }
    }

    private void StartServer(int porto) throws IOException {
        try (ServerSocket servidor = new ServerSocket(porto)) {
            System.out.println("À espera de clientes no porto " + porto);

            while (true) {
                Socket cliente = servidor.accept();
                System.out.println("Cliente ligado: " + cliente.getRemoteSocketAddress());

                DealWithCliente dealWithCliente = new DealWithCliente(cliente, this);
                dealWithCliente.start();
            }
        }
    }

    public synchronized EventQueue obterFila(String chave) {
        return filasPorTopico.computeIfAbsent(chave, k -> new EventQueue());
    }

    public synchronized void registarCliente(RegistrationEvent registo, DealWithCliente dwc) {
        if (registo.getType() == Type.SENSOR) {
    String chave = registo.getArea().name();
    List<DealWithCliente> lista = sensoresMap.get(chave);
    if (lista == null) {
        lista = new ArrayList<>();
        sensoresMap.put(chave, lista);
    }
    lista.add(dwc);
    System.out.println("Sensor registado para a área: " + registo.getArea());
    return;
}

        if (registo.getTargetEventClass() == null) {
            System.err.println("Registo inválido: Decisor/Atuador sem targetEventClass");
            return;
        }

        String chave = registo.getArea().name() + ":" + registo.getTargetEventClass().getName();
        Map<String, List<DealWithCliente>> mapaAlvo = (registo.getType() == Type.DECIDER) ? decisoresMap : atuadoresMap;

        mapaAlvo.computeIfAbsent(chave, k -> new ArrayList<>()).add(dwc);
        System.out.println("Cliente " + registo.getType() + " registado com a chave: " + chave);
    }

    public synchronized void encaminharEvento(Event evento) {
        
    String chave = evento.getArea().name() + ":" + evento.getClass().getName();
    obterFila(chave).put(evento);  
    System.out.println("Evento colocado na fila: " + chave);
}
    

    public synchronized void removerCliente(DealWithCliente dwc) {
        for (List<DealWithCliente> lista : decisoresMap.values()) {
            lista.remove(dwc);
        }
        for (List<DealWithCliente> lista : atuadoresMap.values()) {
            lista.remove(dwc);
        }
        System.out.println("Cliente removido das estruturas do servidor.");
    
    for (List<DealWithCliente> lista : sensoresMap.values()) {
    lista.remove(dwc);
}
    }
}