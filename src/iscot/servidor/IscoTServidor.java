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

public class IscoTServidor {

    private final Map<String, List<DealWithCliente>> sensoresMap = new HashMap<>();
    private final Map<String, List<DealWithCliente>> decisoresMap = new HashMap<>();
    private final Map<String, List<DealWithCliente>> atuadoresMap = new HashMap<>();

    // Uma fila por topico (area:classe do evento)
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
        EventQueue fila = filasPorTopico.get(chave);
        if (fila == null) {
            fila = new EventQueue();
            filasPorTopico.put(chave, fila);
            fila.iniciar();
        }
        return fila;
    }

    public synchronized void registarCliente(RegistrationEvent registo, DealWithCliente dwc) {
        Map<String, List<DealWithCliente>> mapaAlvo;
        String chave;

        if (registo.getType() == Type.SENSOR) {
            mapaAlvo = sensoresMap;
            chave = registo.getArea().name();
        } else if (registo.getType() == Type.DECIDER || registo.getType() == Type.ACTUATOR) {
            if (registo.getTargetEventClass() == null) {
                System.err.println("Registo inválido: Decisor/Atuador sem targetEventClass");
                return;
            }
            mapaAlvo = (registo.getType() == Type.DECIDER) ? decisoresMap : atuadoresMap;
            chave = registo.getArea().name() + ":" + registo.getTargetEventClass().getName();
        } else {
            System.out.println("Tipo " + registo.getType() + " ignorado.");
            return;
        }

        List<DealWithCliente> lista = mapaAlvo.get(chave);
        if (lista == null) {
            lista = new ArrayList<>();
            mapaAlvo.put(chave, lista);
        }
        lista.add(dwc);
        System.out.println("Cliente " + registo.getType() + " registado com a chave: " + chave);
    }

    public void encaminharEvento(Event evento) {
        String chave = evento.getArea().name() + ":" + evento.getClass().getName();
        obterFila(chave).put(evento);
        System.out.println("Evento colocado na fila: " + chave);
    }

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