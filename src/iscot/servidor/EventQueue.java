package iscot.servidor;

import java.util.LinkedList;
import java.util.Queue;

import iscot.events.Event;

// Varios clientes podem estar subscritos ao mesmo topico, o evento que esta
//  atual e entregue a todos so avanca para o proximo
// quando todos o consumirem, ou passado o tempo de espera (enunciado 2.2).
public class EventQueue {

    // PROVISORIO: o enunciado fala num tempo de espera pre definido mas nao da o valor.
    private static final int TEMPO_ESPERA_MS = 3000;

    private final Queue<Event> pendentes = new LinkedList<>(); //eventos pendentes
    private Event atual = null;                       // evento a cabeca da fila
    private ModifiedCountdownLatch latchAtual = null; // conta quantos ja o consumiram
    private int subscritores = 0; //clientes ouvintes

    // Chamado quando um evento e publicado (sensor ou decisor, atraves do servidor)
    public synchronized void put(Event evento) {
        pendentes.add(evento); //poe o evento na fila
        notifyAll(); //acorda a thread despachante
    }

    public synchronized Event subscrever() {
        subscritores++;
        return atual;
    }

    //O consumidor de um cliente espera até haver um evento à cabeça que ainda não tratou. 
    //O atual == ultimo impede o mesmo cliente de consumir duas vezes o mesmo evento enquanto os outros não acabam.

    public synchronized Event get(Event ultimo) throws InterruptedException {
        while (atual == null || atual == ultimo) {
            wait();
        }
        return atual;
    }

    public synchronized void consumido(Event evento) {
        if (evento == atual && latchAtual != null) {
            latchAtual.countdown();
        }
    } 
    
    //O cliente caiu,se ainda não tinha consumido o evento à cabeça, conta-se como consumido para ninguém ficar à espera dele
    public synchronized void cancelar(Event ultimo) {
        subscritores--;
        if (atual != null && atual != ultimo && latchAtual != null) {
            latchAtual.countdown();
        }
    }

    // espera por um evento pendente, torna-o o evento atual, cria o latch com o número de subscritos e acorda os consumidores
    private synchronized ModifiedCountdownLatch avancar() throws InterruptedException {
        while (pendentes.isEmpty()) {
            wait();
        }
        atual = pendentes.poll();
        latchAtual = new ModifiedCountdownLatch(subscritores);
        notifyAll(); // acorda os consumidores
        return latchAtual;
    }

    private synchronized void concluir() {
        atual = null;
        latchAtual = null;
        notifyAll();
    }

    // Lanca a thread que vai avancando evento a evento
    public void iniciar() {
        Thread despachante = new Thread(() -> {
            try {
                while (true) {
                    ModifiedCountdownLatch latch = avancar();
                    latch.await(TEMPO_ESPERA_MS); // fora do cadeado da fila para nao ficar tudo parado
                    concluir(); // atual = null, notifyAll
                }
            } catch (InterruptedException e) {
                System.out.println("Despachante de fila terminado.");
            }
        });
        despachante.setDaemon(true);
        despachante.start();
    }
}