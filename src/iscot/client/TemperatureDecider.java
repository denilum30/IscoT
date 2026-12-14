package iscot.client;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

import iscot.enums.AirConditioningMode;
import iscot.enums.Areas;
import iscot.enums.DeviceType;
import iscot.enums.Type;
import iscot.events.AreaTemperatureOrderEvent;
import iscot.events.RegistrationEvent;
import iscot.events.TemperatureSensorEvent;

public class TemperatureDecider {

    // as temperaturas alvo tem de estar entre 16 e 30 (limite do ACIcon)
    private static final double TEMPERATURA_MAXIMA = 26.0;   // acima disto frio
    private static final double TEMPERATURA_MINIMA = 18.0;   // abaixo disto aquecimento
    private static final double ALVO_FRIO = 24.0;
    private static final double ALVO_AQUECIMENTO = 21.0;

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
        if (tipo != DeviceType.TEMPERATURE_DECIDER) {
            System.err.println("Este programa e do tipo TEMPERATURE_DECIDER, nao de " + tipo + ". Ligacao recusada.");
            return;
        }

        AirConditioningMode modoAtual = AirConditioningMode.Desligado;

        try {
            Socket socket = new Socket(args[0], porto);

            ObjectOutputStream saida = new ObjectOutputStream(socket.getOutputStream());
            saida.flush();
            ObjectInputStream entrada = new ObjectInputStream(socket.getInputStream());

            RegistrationEvent registo = new RegistrationEvent(area, Type.DECIDER, tipo);
            saida.writeObject(registo);
            saida.flush();

            System.out.println("Decisor de temperatura ligado e registado na area: " + area);

            while (true) {
                Object recebido = entrada.readObject();

                if (recebido instanceof TemperatureSensorEvent) {
                    TemperatureSensorEvent sensorEvent = (TemperatureSensorEvent) recebido;
                    double temp = sensorEvent.getValue();
                    System.out.println("Decisor recebeu temperatura: " + temp + " °C");

                    AirConditioningMode novoModo;
                    double alvo = 0;

                    if (temp > TEMPERATURA_MAXIMA) {
                        novoModo = AirConditioningMode.Frio;
                        alvo = ALVO_FRIO;
                    } else if (temp < TEMPERATURA_MINIMA) {
                        novoModo = AirConditioningMode.Aquecimento;
                        alvo = ALVO_AQUECIMENTO;
                    } else {
                        novoModo = AirConditioningMode.Desligado;
                    }

                    // frio ou aquecimento quando passa os limites, desligado quando volta ao normal
                    if (novoModo != modoAtual) {
                        modoAtual = novoModo;
                        AreaTemperatureOrderEvent ordem = new AreaTemperatureOrderEvent(area, novoModo, alvo);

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
