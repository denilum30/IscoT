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
import iscot.events.LightSensorEvent;
import iscot.events.RegistrationEvent;

public class LightSensor {

    public static void main(String[] args) {
        if (args.length != 3) {
            System.err.println("Invalid arguments!");
        } else {
            int porto;
            Areas area = Areas.valueOf(args[2]);

            try {
                porto = Integer.parseInt(args[1]);
            } catch (NumberFormatException e) {
                System.err.println("Porto tem de ser um numero");
                return;
            }

            ObjectOutputStream saida;   

            try {
                Socket socket = new Socket(args[0], porto);
                saida = new ObjectOutputStream(socket.getOutputStream());

                RegistrationEvent registo = new RegistrationEvent(area, Type.SENSOR);
                saida.writeObject(registo);
                saida.flush();

                System.out.println("pedido de registo enviado" + registo);
            } catch (IOException e) {
                System.err.println("nao foi possivel enviar registo" + e.getMessage());
                return;
            }

            JFrame janela = new JFrame("Luz em " + area);
            janela.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

            JPanel painel = new JPanel();
            painel.setLayout(new BorderLayout());

            SensorControl sensorControl = new SensorControl("☀", "Luz - " + area, "%",
                    0, 100, 1, 50,
                    valor -> {
                        Event ev = new LightSensorEvent(area, valor);
                        try {
                            saida.writeObject(ev);   // escreve o evento na ligação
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
}