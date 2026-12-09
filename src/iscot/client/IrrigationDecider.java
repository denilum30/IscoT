package iscot.client;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

import iscot.enums.Areas;
import iscot.enums.Type;
import iscot.events.GroundMoistureSensorEvent;
import iscot.events.AreaIrrigationOrderEvent;
import iscot.events.RegistrationEvent;

public class IrrigationDecider {
// valor nao vem do enunciado, confirmar com o stor
// o enunciado diz so "terra seca", sem numero
// O enunciado nao pede ordens de desligar, por isso este decisor so envia a ordem de ligar.
    
    private static final double HUMIDADE_SOLO_MINIMA = 30.0;

    public static void main(String[] args) {
        if (args.length != 4) {
            System.err.println("Uso: <host> <porto> <area> <tipo>");
            return;
        }

        int porto;
        Areas area = Areas.valueOf(args[2]);
        Type tipo;

        try {
            porto = Integer.parseInt(args[1]);
        } catch (NumberFormatException e) {
            System.err.println("O porto tem de ser um numero.");
            return;
        }

        try {
            tipo = Type.valueOf(args[3]);
        } catch (IllegalArgumentException e) {
            System.err.println("Tipo inexistente: " + args[3] + " (valores: SENSOR, DECIDER, ACTUATOR). Ligacao recusada.");
            return;
        }

        try {
            Socket socket = new Socket(args[0], porto);

            ObjectOutputStream saida = new ObjectOutputStream(socket.getOutputStream());
            saida.flush();
            ObjectInputStream entrada = new ObjectInputStream(socket.getInputStream());

            RegistrationEvent registo = new RegistrationEvent(area, tipo, GroundMoistureSensorEvent.class);
            saida.writeObject(registo);
            saida.flush();

            System.out.println("Decisor de rega ligado e registado na area: " + area);
            System.out.println("[PROVISORIO] limiar = " + HUMIDADE_SOLO_MINIMA + " % (valor nao definido no enunciado)");

            while (true) {
                Object recebido = entrada.readObject();

                if (recebido instanceof GroundMoistureSensorEvent) {
                    GroundMoistureSensorEvent sensorEvent = (GroundMoistureSensorEvent) recebido;
                    System.out.println("Decisor recebeu humidade do solo: " + sensorEvent.getValue() + " %");

                    if (sensorEvent.getValue() < HUMIDADE_SOLO_MINIMA) {
                        AreaIrrigationOrderEvent ordem = new AreaIrrigationOrderEvent(area, true);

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