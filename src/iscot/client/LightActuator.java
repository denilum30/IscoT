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

import iscot.client.gui.LightIcon;
import iscot.enums.Areas;
import iscot.enums.Type;
import iscot.events.AreaLightingOrderEvent;
import iscot.events.Event;
import iscot.events.RegistrationEvent;

public class LightActuator {

    private final LightIcon luz = new LightIcon();
    private final JTextArea historico = new JTextArea(8, 25);

    public LightActuator(Areas area) {
        JFrame janela = new JFrame("Luz em " + area);
        janela.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        historico.setEditable(false);

        JPanel painel = new JPanel(new BorderLayout());
        painel.add(luz, BorderLayout.CENTER);
        painel.add(new JScrollPane(historico), BorderLayout.SOUTH);

        janela.setContentPane(painel);
        janela.setLocationByPlatform(true);
        janela.pack();
        janela.setVisible(true);
    }

    public void handle(Event e) { 
        if (e instanceof AreaLightingOrderEvent) {
            AreaLightingOrderEvent ordem = (AreaLightingOrderEvent) e;
            luz.setLigada(ordem.isOn());
            if (ordem.isOn()) {
                registar("Lâmpada ligada");
            } else {
                registar("Lâmpada desligada");
            }
        }
    }

    private void registar(String acao) {
        String hora = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        SwingUtilities.invokeLater(() -> historico.append(acao + " - " + hora + "\n"));
    }

    public static void main(String[] args) {
        if (args.length != 3) {
            System.err.println("Argumentos inválidos!");
            return;
        }

        int porto;
        Areas area = Areas.valueOf(args[2]);

        try {
            porto = Integer.parseInt(args[1]);
        } catch (NumberFormatException e) {
            System.err.println("O porto tem de ser um número.");
            return;
        }

        LightActuator atuador = new LightActuator(area);

        // Lançar a escuta de rede numa Thread separada da GUI
        new Thread(() -> {
            try {
                Socket socket = new Socket(args[0], porto);

                ObjectOutputStream saida = new ObjectOutputStream(socket.getOutputStream());
                saida.flush();
                ObjectInputStream entrada = new ObjectInputStream(socket.getInputStream());

                // Registar no servidor indicando a ordem de iluminação que trata
                RegistrationEvent registo = new RegistrationEvent(area, Type.ACTUATOR, AreaLightingOrderEvent.class);
                saida.writeObject(registo);
                saida.flush();

                System.out.println("Pedido de registo enviado: " + registo);

                // Ciclo de leitura contínuo
                while (true) {
                    Object recebido = entrada.readObject();
                    if (recebido instanceof Event) {
                        Event evento = (Event) recebido;
                        System.out.println("Atuador recebeu ordem: " + evento);
                        atuador.handle(evento);
                    }
                }

            } catch (EOFException e) {
                System.out.println("Ligação ao servidor terminada.");
            } catch (IOException e) {
                System.err.println("Não foi possível manter a ligação: " + e.getMessage());
            } catch (ClassNotFoundException e) {
                System.err.println("Objeto recebido não reconhecido: " + e.getMessage());
            }
        }).start();
    }
}