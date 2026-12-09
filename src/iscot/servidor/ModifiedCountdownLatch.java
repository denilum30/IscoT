package iscot.servidor;

public class ModifiedCountdownLatch {
    private int count;

    public ModifiedCountdownLatch(int count) {
        this.count = count;
    }

    public synchronized void countdown() {
        if (count > 0) {
            count--;
            if (count == 0) {
                notifyAll(); // Liberta as threads quando o contador chega a zero
            }
        }
    }

    public synchronized void await(int waitPeriod) throws InterruptedException {
        long timeout = System.currentTimeMillis() + waitPeriod;
        while (count > 0) {
            long resta = timeout - System.currentTimeMillis();
            if (resta <= 0) {
                break; // Tempo esgotado
            }
            wait(resta);
        }
    }

    public synchronized int getCount() {
        return count;
    }
}