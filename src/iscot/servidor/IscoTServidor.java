package iscot.servidor;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import iscot.enums.DeviceType;
import iscot.enums.Type;
import iscot.events.AreaIrrigationOrderEvent;
import iscot.events.AreaLightingOrderEvent;
import iscot.events.AreaTemperatureOrderEvent;
import iscot.events.AreaVentilationOrderEvent;
import iscot.events.Event;
import iscot.events.GroundMoistureSensorEvent;
import iscot.events.HumiditySensorEvent;
import iscot.events.LightSensorEvent;
import iscot.events.RegistrationEvent;
import iscot.events.TemperatureSensorEvent;

public class IscoTServidor {

    // nomes dos topicos, junto com a area formam a chave de cada fila
    private static final String LUZ = "LUZ";
    private static final String TEMPERATURA = "TEMPERATURA";
    private static final String HUMIDADE = "HUMIDADE";
    private static final String SOLO = "SOLO";
    private static final String ORDEM_LUZ = "ORDEM_LUZ";
    private static final String ORDEM_TEMPERATURA = "ORDEM_TEMPERATURA";
    private static final String ORDEM_VENTILACAO = "ORDEM_VENTILACAO";
    private static final String ORDEM_REGA = "ORDEM_REGA";

    // um mapa por cada tipo de cliente, a chave é a area e o tipo de dispositivo, por exemplo Garden:LIGHT_SENSOR
    // o valor é uma lista porque pode haver varios clientes iguais na mesma area
    private final Map<String, List<DealWithCliente>> sensoresMap = new HashMap<>();
    private final Map<String, List<DealWithCliente>> decisoresMap = new HashMap<>();
    private final Map<String, List<DealWithCliente>> atuadoresMap = new HashMap<>();

    // cada cliente tem um identificador unico, o mapa permite ir logo ao cliente pelo seu id
    private final Map<Integer, DealWithCliente> clientesPorId = new HashMap<>();
    private int proximoID = 1;

    // uma fila por topico, a chave é a area e o topico
    private final Map<String, EventQueue> filasPorTopico = new HashMap<>();

    public static void main(String[] args) { // vai validar o porto que é dado como argumento
        if (args.length != 1) { //se não vier nenhum argumento ou vierem mais que um, vai pedir o porto e termina
            System.out.println("Insira o porto do servidor");
            return;
        }

        int porto;

        try {
            porto = Integer.parseInt(args[0]);
        } catch (NumberFormatException e) { //se forem dados letras vai dar erro
            System.err.println("Porto tem de ser um número");
            return;
        }

        // o main é static, por isso cria o objeto servidor para ter acesso aos mapas e às filas
        try {
            new IscoTServidor().StartServer(porto);
        } catch (IOException e) {
            System.err.println("Problema na ligação: " + e.getMessage());
        }
    }

    // abre a porta e fica num ciclo infinito a aceitar clientes
    private void StartServer(int porto) throws IOException {
        // o try com recursos fecha o serversocket sozinho se houver erro
        try (ServerSocket servidor = new ServerSocket(porto)) {
            System.out.println("À espera de clientes no porto " + porto);

            while (true) {
                // o accept bloqueia até chegar um cliente e devolve uma socket só dessa ligação
                Socket cliente = servidor.accept();

                // o identificador é criado logo que o cliente se liga
                int id = gerarID();
                System.out.println("Cliente ligado com o id " + id + ": " + cliente.getRemoteSocketAddress());

                // cada cliente tem a sua thread dedicada no servidor, como pede o enunciado
                DealWithCliente dealWithCliente = new DealWithCliente(cliente, this, id);
                // o start lança a thread e o ciclo volta logo ao accept
                dealWithCliente.start();
            }
        }
    }

    // devolve o proximo id, é synchronized para dois clientes nunca receberem o mesmo
    private synchronized int gerarID() {
        return proximoID++;
    }

    // devolve a fila do tópico e, se ainda não existir, cria a fila e o seu despachante
    // é synchronized porque várias threads chamam ao mesmo tempo e podiam criar duas filas para o mesmo tópico
    public synchronized EventQueue obterFila(String chave) {
        EventQueue fila = filasPorTopico.get(chave);
        if (fila == null) {
            fila = new EventQueue();
            filasPorTopico.put(chave, fila);
            // o despachante é a thread da fila que escolhe o evento à cabeça e espera pelo latch
            fila.iniciar();
        }
        return fila;
    }

    // devolve a categoria de um dispositivo, sensor decisor ou atuador
    private Type categoriaDe(DeviceType dispositivo) {
        if (dispositivo == DeviceType.LIGHT_SENSOR || dispositivo == DeviceType.TEMPERATURE_SENSOR
                || dispositivo == DeviceType.HUMIDITY_SENSOR || dispositivo == DeviceType.GROUND_MOISTURE_SENSOR) {
            return Type.SENSOR;
        }
        if (dispositivo == DeviceType.LIGHTING_DECIDER || dispositivo == DeviceType.TEMPERATURE_DECIDER
                || dispositivo == DeviceType.VENTILATION_DECIDER || dispositivo == DeviceType.IRRIGATION_DECIDER) {
            return Type.DECIDER;
        }
        if (dispositivo == DeviceType.LIGHT_ACTUATOR || dispositivo == DeviceType.AIR_CONDITIONER
                || dispositivo == DeviceType.VENTILATOR || dispositivo == DeviceType.IRRIGATION_ACTUATOR) {
            return Type.ACTUATOR;
        }
        return null;
    }

    // devolve os topicos que um dispositivo consome, o ar condicionado consome dois
    // os sensores não consomem nenhum
    public String[] topicosConsumidos(DeviceType dispositivo) {
        if (dispositivo == DeviceType.LIGHTING_DECIDER) {
            return new String[] { LUZ };
        }
        if (dispositivo == DeviceType.TEMPERATURE_DECIDER) {
            return new String[] { TEMPERATURA };
        }
        if (dispositivo == DeviceType.VENTILATION_DECIDER) {
            return new String[] { HUMIDADE };
        }
        if (dispositivo == DeviceType.IRRIGATION_DECIDER) {
            return new String[] { SOLO };
        }
        if (dispositivo == DeviceType.LIGHT_ACTUATOR) {
            return new String[] { ORDEM_LUZ };
        }
        if (dispositivo == DeviceType.AIR_CONDITIONER) {
            return new String[] { ORDEM_TEMPERATURA, ORDEM_VENTILACAO };
        }
        if (dispositivo == DeviceType.VENTILATOR) {
            return new String[] { ORDEM_VENTILACAO };
        }
        if (dispositivo == DeviceType.IRRIGATION_ACTUATOR) {
            return new String[] { ORDEM_REGA };
        }
        return new String[0];
    }

    // devolve o topico de um evento, ou null se o evento não for conhecido
    private String topicoDoEvento(Event evento) {
        if (evento instanceof LightSensorEvent) {
            return LUZ;
        }
        if (evento instanceof TemperatureSensorEvent) {
            return TEMPERATURA;
        }
        if (evento instanceof HumiditySensorEvent) {
            return HUMIDADE;
        }
        if (evento instanceof GroundMoistureSensorEvent) {
            return SOLO;
        }
        if (evento instanceof AreaLightingOrderEvent) {
            return ORDEM_LUZ;
        }
        if (evento instanceof AreaTemperatureOrderEvent) {
            return ORDEM_TEMPERATURA;
        }
        if (evento instanceof AreaVentilationOrderEvent) {
            return ORDEM_VENTILACAO;
        }
        if (evento instanceof AreaIrrigationOrderEvent) {
            return ORDEM_REGA;
        }
        return null;
    }

    // guarda o cliente no mapa certo conforme o tipo
    // devolve false se o tipo for inválido e a ligação deve ser recusada
    // é synchronized para duas threads não mexerem nos mapas ao mesmo tempo
    public synchronized boolean registarCliente(RegistrationEvent registo, DealWithCliente dwc) {
        DeviceType dispositivo = registo.getDeviceType();

        // se o tipo não existe ou não corresponde à categoria indicada a ligação é recusada
        if (dispositivo == null || categoriaDe(dispositivo) != registo.getType()) {
            System.err.println("Registo inválido do cliente " + dwc.getID() + ", ligação recusada");
            return false;
        }

        Map<String, List<DealWithCliente>> mapaAlvo;
        if (registo.getType() == Type.SENSOR) {
            mapaAlvo = sensoresMap;
        } else if (registo.getType() == Type.DECIDER) {
            mapaAlvo = decisoresMap;
        } else {
            mapaAlvo = atuadoresMap;
        }

        // a chave junta a área e o tipo de dispositivo
        String chave = registo.getArea().name() + ":" + dispositivo.name();

        // se ainda não existe lista para esta chave cria uma nova
        // usamos get e put porque o computeifabsent não foi dado nas aulas
        List<DealWithCliente> lista = mapaAlvo.get(chave);
        if (lista == null) {
            lista = new ArrayList<>();
            mapaAlvo.put(chave, lista);
        }
        lista.add(dwc);
        clientesPorId.put(dwc.getID(), dwc);
        System.out.println("Cliente " + dwc.getID() + " " + registo.getType() + " registado com a chave: " + chave);
        return true;
    }

    // o servidor não decide quem recebe, só coloca o evento na fila do tópico
    // quem faz a entrega são as threads consumidoras de cada cliente subscrito
    // não precisa de ser synchronized porque o obterfila já protege o mapa e o put protege a fila
    public void encaminharEvento(Event evento) {
        String topico = topicoDoEvento(evento);
        if (topico == null) {
            System.out.println("Evento desconhecido ignorado: " + evento);
            return;
        }
        // a chave é a área do evento mais o tópico dele, igual à usada pelos consumidores
        String chave = evento.getArea().name() + ":" + topico;
        obterFila(chave).put(evento);
        System.out.println("Evento colocado na fila: " + chave);
    }

    // chamado quando a ligação acaba, tira o cliente de todos os mapas
    // assim nenhum evento é entregue a um cliente que já não existe
    public synchronized void removerCliente(DealWithCliente dwc) {
        clientesPorId.remove(dwc.getID());
        for (List<DealWithCliente> lista : sensoresMap.values()) {
            lista.remove(dwc);
        }
        for (List<DealWithCliente> lista : decisoresMap.values()) {
            lista.remove(dwc);
        }
        for (List<DealWithCliente> lista : atuadoresMap.values()) {
            lista.remove(dwc);
        }
        System.out.println("Cliente " + dwc.getID() + " removido das estruturas do servidor");
    }
}
