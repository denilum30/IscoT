package iscot.client;

import java.awt.BorderLayout;
import java.io.IOException;
import java.io.ObjectOutputStream;
import java.net.Socket;

import javax.swing.JFrame;
import javax.swing.JPanel;

import iscot.client.gui.SensorControl;
import iscot.enums.Areas;
import iscot.enums.Type;
import iscot.events.Event;
import iscot.events.GroundMoistureSensorEvent;
import iscot.events.RegistrationEvent;

public class GroundMoistureSensor {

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

        ObjectOutputStream saida;   // declarada fora do try para o callback a poder usar

        try {
            Socket socket = new Socket(args[0], porto);
            saida = new ObjectOutputStream(socket.getOutputStream());

            RegistrationEvent registo = new RegistrationEvent(area, tipo);
            saida.writeObject(registo);
            saida.flush();

            System.out.println("pedido de registo enviado" + registo);
        } catch (IOException e) {
            System.err.println("nao foi possivel enviar registo" + e.getMessage());
            return;
        }

        JFrame janela = new JFrame("Humidade do solo em " + area);
        janela.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        JPanel painel = new JPanel(new BorderLayout());

        SensorControl sensorControl = new SensorControl("🌱", "Humidade do solo - " + area, "%",
                0, 100, 1, 50,
                valor -> {
                    Event ev = new GroundMoistureSensorEvent(area, valor);
                    try {
                        saida.writeObject(ev);   // escreve o evento na ligacao
                        saida.flush();           // empurra os bytes para o servidor
                        System.out.println("enviado: " + ev);
                    } catch (IOException e) {
                        System.err.println("erro ao enviar evento: " + e.getMessage());
                    }
                });

        painel.add(sensorControl, BorderLayout.CENTER);
        janela.setContentPane(painel);
        janela.setLocationByPlatform(true);
        janela.pack();
        janela.setVisible(true);
    }
}