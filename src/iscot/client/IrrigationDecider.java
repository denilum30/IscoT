package iscot.client;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

import iscot.enums.Areas;
import iscot.enums.DeviceType;
import iscot.enums.Type;
import iscot.events.GroundMoistureSensorEvent;
import iscot.events.AreaIrrigationOrderEvent;
import iscot.events.RegistrationEvent;

public class IrrigationDecider {

    private static final double HUMIDADE_SOLO_MINIMA = 30.0;

    public static void main(String[] args) {
        if (args.length != 4) {
            System.err.println("Uso: <host> <porto> <area> <tipo>");
            return;
        }

        int porto;
        try {
            porto = Integer.parseInt(args[1]);
        } catch (NumberFormatException e) {
            System.err.println("O porto tem de ser um numero.");
            return;
        }

        Areas area;
        try {
            area = Areas.valueOf(args[2]);
        } catch (IllegalArgumentException e) {
            System.err.println("Area inexistente: " + args[2] + " (valores: Kitchen, WC, LivingRoom, BedRoom, Garden). Ligacao recusada.");
            return;
        }

        // o tipo tem de existir e tem de ser o deste dispositivo, senao a ligacao e recusada
        DeviceType tipo;
        try {
            tipo = DeviceType.valueOf(args[3]);
        } catch (IllegalArgumentException e) {
            System.err.println("Tipo inexistente: " + args[3] + ". Ligacao recusada.");
            return;
        }
        if (tipo != DeviceType.IRRIGATION_DECIDER) {
            System.err.println("Este programa e do tipo IRRIGATION_DECIDER, nao de " + tipo + ". Ligacao recusada.");
            return;
        }

        // estado da ultima ordem enviada: so se envia uma ordem quando o estado muda
        boolean ligado = false;

        try {
            Socket socket = new Socket(args[0], porto);

            ObjectOutputStream saida = new ObjectOutputStream(socket.getOutputStream());
            saida.flush();
            ObjectInputStream entrada = new ObjectInputStream(socket.getInputStream());

            RegistrationEvent registo = new RegistrationEvent(area, Type.DECIDER, tipo);
            saida.writeObject(registo);
            saida.flush();

            System.out.println("Decisor de rega ligado e registado na area: " + area);

            while (true) {
                Object recebido = entrada.readObject();

                if (recebido instanceof GroundMoistureSensorEvent) {
                    GroundMoistureSensorEvent sensorEvent = (GroundMoistureSensorEvent) recebido;
                    System.out.println("Decisor recebeu humidade do solo: " + sensorEvent.getValue() + " %");

                    boolean deveLigar = sensorEvent.getValue() < HUMIDADE_SOLO_MINIMA;

                    // liga quando passa o limiar e desliga quando volta ao normal
                    if (deveLigar != ligado) {
                        ligado = deveLigar;
                        AreaIrrigationOrderEvent ordem = new AreaIrrigationOrderEvent(area, deveLigar);

                        saida.writeObject(ordem);
                        saida.flush();
                        System.out.println("Decisor enviou ordem: " + ordem);
                    }
                }
            }

        } catch (EOFException e) {
            System.out.println("Ligacao ao servidor terminada.");
        } catch (IOException e) {
            System.err.println("Erro na comunicacao com o servidor: " + e.getMessage());
        } catch (ClassNotFoundException e) {
            System.err.println("Evento nao reconhecido: " + e.getMessage());
        }
    }
}
