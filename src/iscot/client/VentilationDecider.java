package iscot.client;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

import iscot.enums.Areas;
import iscot.enums.DeviceType;
import iscot.enums.Type;
import iscot.events.HumiditySensorEvent;
import iscot.events.AreaVentilationOrderEvent;
import iscot.events.RegistrationEvent;

public class VentilationDecider {

    private static final double HUMIDADE_MAXIMA = 70.0;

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

        DeviceType tipo;
        try {
            tipo = DeviceType.valueOf(args[3]);
        } catch (IllegalArgumentException e) {
            System.err.println("Tipo inexistente: " + args[3] + ". Ligacao recusada.");
            return;
        }
        if (tipo != DeviceType.VENTILATION_DECIDER) {
            System.err.println("Este programa e do tipo VENTILATION_DECIDER, nao de " + tipo + ". Ligacao recusada.");
            return;
        }

        boolean ligado = false;

        try {
            Socket socket = new Socket(args[0], porto);

            ObjectOutputStream saida = new ObjectOutputStream(socket.getOutputStream());
            saida.flush();
            ObjectInputStream entrada = new ObjectInputStream(socket.getInputStream());

            RegistrationEvent registo = new RegistrationEvent(area, Type.DECIDER, tipo);
            saida.writeObject(registo);
            saida.flush();

            System.out.println("Decisor de ventilacao ligado e registado na area: " + area);

            while (true) {
                Object recebido = entrada.readObject();

                if (recebido instanceof HumiditySensorEvent) {
                    HumiditySensorEvent sensorEvent = (HumiditySensorEvent) recebido;
                    System.out.println("Decisor recebeu leitura de humidade: " + sensorEvent.getValue() + " %");

                    boolean deveLigar = sensorEvent.getValue() > HUMIDADE_MAXIMA;

                    // liga quando passa o limite e desliga quando volta ao normal
                    if (deveLigar != ligado) {
                        ligado = deveLigar;
                        AreaVentilationOrderEvent ordem = new AreaVentilationOrderEvent(area, deveLigar);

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
