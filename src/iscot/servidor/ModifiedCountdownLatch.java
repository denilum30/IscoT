package iscot.servidor;

//contador diz quantos clientes faltam

public class ModifiedCountdownLatch {
    private int count;

    public ModifiedCountdownLatch(int count) {
        this.count = count;
    }

    //cada cliente que consome x evento chama esse metodo para decrementar o contador (apenas se for maior que 0)
    public synchronized void countdown() {
        if (count > 0) {
            count--;
            if (count == 0) {
                notifyAll(); // Liberta as threads quando o contador chega a zero, acorda quem estiver a espera
            }
        }
    }

    //calcula a hora limite mais o tempo de espera 
    //Enquanto faltarem clientes, vê quanto tempo resta
    // Se acabou sai. Senão faz wait(resta), que larga o cadeado e espera.
    //Sai por dois motivos: o contador chegou a 0, ou o tempo esgotou. O while volta a verificar a condição sempre que a thread acorda.
    //O getCount só devolve o valor.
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