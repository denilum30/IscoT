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

import iscot.client.gui.VentilatorIcon;
import iscot.enums.Areas;
import iscot.enums.DeviceType;
import iscot.enums.Type;
import iscot.events.AreaVentilationOrderEvent;
import iscot.events.Event;
import iscot.events.RegistrationEvent;

public class Ventilator {

    private final VentilatorIcon ventilador = new VentilatorIcon();
    private final JTextArea historico = new JTextArea(8, 25);

    public Ventilator(Areas area) {
        JFrame janela = new JFrame("Ventilador em " + area);
        janela.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        historico.setEditable(false);

        JPanel painel = new JPanel(new BorderLayout());
        painel.add(ventilador, BorderLayout.CENTER);
        painel.add(new JScrollPane(historico), BorderLayout.SOUTH);

        janela.setContentPane(painel);
        janela.setLocationByPlatform(true);
        janela.pack();
        janela.setVisible(true);
    }

    public void handle(Event e) {
        if (e instanceof AreaVentilationOrderEvent) {
            AreaVentilationOrderEvent ordem = (AreaVentilationOrderEvent) e;
            ventilador.setLigado(ordem.isOn());
            if (ordem.isOn()) {
                registar("Ventilador ligado");
            } else {
                registar("Ventilador desligado");
            }
        }
    }

    private void registar(final String acao) {
        final String hora = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                historico.append(acao + " - " + hora + "\n");
            }
        });
    }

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
        if (tipo != DeviceType.VENTILATOR) {
            System.err.println("Este programa e do tipo VENTILATOR, nao de " + tipo + ". Ligacao recusada.");
            return;
        }

        final Ventilator atuador = new Ventilator(area);

        // A escuta de rede corre numa thread separada da GUI
        new Thread(new Runnable() {
            public void run() {
                try {
                    Socket socket = new Socket(args[0], porto);

                    ObjectOutputStream saida = new ObjectOutputStream(socket.getOutputStream());
                    saida.flush();
                    ObjectInputStream entrada = new ObjectInputStream(socket.getInputStream());

                    // Regista-se indicando a area e o tipo de dispositivo
                    RegistrationEvent registo = new RegistrationEvent(area, Type.ACTUATOR, tipo);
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
            }
        }).start();
    }
}
