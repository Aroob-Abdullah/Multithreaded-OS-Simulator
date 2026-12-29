package osscheduler;

import java.util.Queue;

// Round Robin with time quantum = 5 ms.
// Each process runs at most one quantum, then goes to the back of the queue.
public class RRScheduler implements CpuScheduler {
    public static final int DEFAULT_QUANTUM = 5;

    private final int quantum;
    private int usedInQuantum = 0;

    public RRScheduler() {
        this(DEFAULT_QUANTUM);
    }

    public RRScheduler(int quantum) {
        this.quantum = quantum;
    }

    @Override
    public String getName() {
        return "Round Robin (q=" + quantum + ")";
    }

    // takes the first process in the queue and starts a new quantum
    @Override
    public PCB pickNext(Queue<PCB> ready) {
        PCB next = ready.poll();
        if (next != null) usedInQuantum = 0;
        return next;
    }

    // true when the process used its whole quantum
    @Override
    public boolean shouldPreempt(PCB running, Queue<PCB> ready) {
        return usedInQuantum >= quantum;
    }

    @Override
    public void onTick(PCB running) {
        usedInQuantum++;
    }
}
