package iscot.servidor;

import java.util.LinkedList;
import java.util.Queue;

import iscot.events.Event;

// fila de um topico, um topico é uma area mais um tipo de evento
// o evento que está à cabeça é entregue a todos os clientes subscritos
// só avança para o seguinte quando todos o consumirem ou quando passar o tempo limite
public class EventQueue {

    // tempo limite escolhido pelo grupo, o enunciado fala num tempo pre definido
    private static final int TEMPO_ESPERA_MS = 3000;

    private final Queue<Event> pendentes = new LinkedList<>();   // eventos à espera da sua vez
    private Event atual = null;                                  // evento que está à cabeça
    private ModifiedCountdownLatch latchAtual = null;            // conta quantos já consumiram o atual
    private int subscritores = 0;                                // clientes que ouvem este topico

    // chamado pelo servidor quando chega um evento, ou de um sensor ou de um decisor
    public synchronized void put(Event evento) {
        pendentes.add(evento);
        notifyAll();
    }

    // um cliente passa a ouvir o topico
    // devolve o evento que está à cabeça neste momento, esse o cliente não conta
    public synchronized Event subscrever() {
        subscritores++;
        return atual;
    }

    // consumidor de um cliente, espera por um evento à cabeça que ainda não tenha tratado
    public synchronized Event get(Event ultimo) throws InterruptedException {
        while (atual == null || atual == ultimo) {
            wait();
        }
        return atual;
    }

    // o cliente já recebeu este evento, só conta se ainda for o que está à cabeça
    public synchronized void consumido(Event evento) {
        if (evento == atual && latchAtual != null) {
            latchAtual.countdown();
        }
    }

    // o cliente deixou de ouvir o topico porque a ligação caiu
    // se ainda não tinha consumido o evento à cabeça conta como consumido para ninguém esperar por ele
    public synchronized void cancelar(Event ultimo) {
        subscritores--;
        if (atual != null && atual != ultimo && latchAtual != null) {
            latchAtual.countdown();
        }
    }

    // passo do despachante, espera por um evento pendente e torna o evento atual
    private synchronized ModifiedCountdownLatch avancar() throws InterruptedException {
        while (pendentes.isEmpty()) {
            wait();
        }
        atual = pendentes.poll();
        latchAtual = new ModifiedCountdownLatch(subscritores);
        notifyAll();   // acorda os consumidores
        return latchAtual;
    }

    private synchronized void concluir() {
        atual = null;
        latchAtual = null;
        notifyAll();
    }

    // lança a thread despachante desta fila, vai avançando evento a evento
    public void iniciar() {
        Thread despachante = new Thread() {
            public void run() {
                try {
                    while (true) {
                        ModifiedCountdownLatch latch = avancar();
                        latch.await(TEMPO_ESPERA_MS);   // fora do cadeado da fila para os consumidores poderem entrar
                        concluir();
                    }
                } catch (InterruptedException e) {
                    System.out.println("despachante de fila terminado");
                }
            }
        };
        despachante.start();
    }
}
