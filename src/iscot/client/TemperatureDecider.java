package iscot.client;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

import iscot.enums.AirConditioningMode;
import iscot.enums.Areas;
import iscot.enums.Type;
import iscot.events.AreaTemperatureOrderEvent;
import iscot.events.RegistrationEvent;
import iscot.events.TemperatureSensorEvent;

public class TemperatureDecider {
 // valor nao vem do enunciado, confirmar com o stor
    // o enunciado diz so "ultrapassagem de dada temperatura"
    // o enunciado nao diz que temperatura alvo usar (tem de estar entre 16 e 30, limite do ACIcon)
    // O enunciado nao pede ordens de desligar, por isso este decisor so envia Frio ou Aquecimento.
    
    private static final double TEMPERATURA_MAXIMA = 26.0;   // acima disto: frio
    private static final double TEMPERATURA_MINIMA = 18.0;   // abaixo disto: aquecimento
    private static final double ALVO_FRIO = 24.0;
    private static final double ALVO_AQUECIMENTO = 21.0;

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

            RegistrationEvent registo = new RegistrationEvent(area, tipo, TemperatureSensorEvent.class);
            saida.writeObject(registo);
            saida.flush();

            System.out.println("Decisor de temperatura ligado e registado na area: " + area);
            System.out.println("[PROVISORIO] frio acima de " + TEMPERATURA_MAXIMA + " (alvo " + ALVO_FRIO
                    + "), aquecimento abaixo de " + TEMPERATURA_MINIMA + " (alvo " + ALVO_AQUECIMENTO
                    + "); valores nao definidos no enunciado");

            while (true) {
                Object recebido = entrada.readObject();

                if (recebido instanceof TemperatureSensorEvent) {
                    TemperatureSensorEvent sensorEvent = (TemperatureSensorEvent) recebido;
                    double temp = sensorEvent.getValue();
                    System.out.println("Decisor recebeu temperatura: " + temp + " °C");

                    AreaTemperatureOrderEvent ordem = null;

                    if (temp > TEMPERATURA_MAXIMA) {
                        ordem = new AreaTemperatureOrderEvent(area, AirConditioningMode.Frio, ALVO_FRIO);
                    } else if (temp < TEMPERATURA_MINIMA) {
                        ordem = new AreaTemperatureOrderEvent(area, AirConditioningMode.Aquecimento, ALVO_AQUECIMENTO);
                    }

                    if (ordem != null) {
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