package iscot.client;

import java.awt.BorderLayout;
import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import iscot.client.gui.IrrigationIcon;
import iscot.enums.Areas;
import iscot.enums.Type;
import iscot.events.AreaIrrigationOrderEvent;
import iscot.events.Event;
import iscot.events.RegistrationEvent;

public class Irrigation {

    private final IrrigationIcon rega = new IrrigationIcon();
    private final JTextArea historico = new JTextArea(8, 25);

    public Irrigation(Areas area) {
        JFrame janela = new JFrame("Rega em " + area);
        janela.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        historico.setEditable(false);

        JPanel painel = new JPanel(new BorderLayout());
        painel.add(rega, BorderLayout.CENTER);
        painel.add(new JScrollPane(historico), BorderLayout.SOUTH);

        janela.setContentPane(painel);
        janela.setLocationByPlatform(true);
        janela.pack();
        janela.setVisible(true);
    }

    public void handle(Event e) {
        if (e instanceof AreaIrrigationOrderEvent) {
            AreaIrrigationOrderEvent ordem = (AreaIrrigationOrderEvent) e;
            rega.setAtiva(ordem.isOn());
            if (ordem.isOn()) {
                registar("Rega ligada");
            } else {
                registar("Rega desligada");
            }
        }
    }

    private void registar(String acao) {
        String hora = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        SwingUtilities.invokeLater(() -> historico.append(acao + " - " + hora + "\n"));
    }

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

        Irrigation atuador = new Irrigation(area);

        new Thread(() -> {
            try {
                Socket socket = new Socket(args[0], porto);

                ObjectOutputStream saida = new ObjectOutputStream(socket.getOutputStream());
                saida.flush();
                ObjectInputStream entrada = new ObjectInputStream(socket.getInputStream());

                // Registaindicando a ordem que trata
                RegistrationEvent registo = new RegistrationEvent(area, tipo, AreaIrrigationOrderEvent.class);
                saida.writeObject(registo);
                saida.flush();

                System.out.println("Pedido de registo enviado: " + registo);

                while (true) {
                    Object recebido = entrada.readObject();
                    if (recebido instanceof Event) {
                        Event evento = (Event) recebido;
                        System.out.println("Atuador recebeu ordem: " + evento);
                        atuador.handle(evento);
                    }
                }

            } catch (EOFException e) {
                System.out.println("Ligacao ao servidor terminada.");
            } catch (IOException e) {
                System.err.println("Nao foi possivel manter a ligacao: " + e.getMessage());
            } catch (ClassNotFoundException e) {
                System.err.println("Objeto recebido nao reconhecido: " + e.getMessage());
            }
        }).start();
    }
}