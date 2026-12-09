package iscot.servidor;

import java.util.LinkedList;
import java.util.Queue;
import iscot.events.Event;

public class EventQueue {

    private final Queue<Event> queue = new LinkedList<>();

    // Método invocado pelo produtor (Sensor ou Decisor através do Servidor)
    public synchronized void put(Event evento) {
        queue.add(evento);
        notifyAll(); // Notifica todas as threads consumidoras em espera
    }

    // Método invocado pelo consumidor (atuador ou decisor)
    public synchronized Event get() throws InterruptedException {
        while (queue.isEmpty()) {
            wait(); // Fica em espera bloqueante sem consumir CPU
        }
        return queue.poll();
    }

    public synchronized boolean isEmpty() {
        return queue.isEmpty();
    }
}