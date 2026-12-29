package osscheduler;

import java.util.Queue;

// Shortest Job First (non-preemptive).
// Picks the process with the smallest burst time; if equal, the earlier arrival.
public class SJFScheduler implements CpuScheduler {

    @Override
    public String getName() {
        return "SJF";
    }

    // finds the process with the shortest burst time and removes it from the queue
    @Override
    public PCB pickNext(Queue<PCB> ready) {
        PCB best = null;
        for (PCB c : ready) {
            if (best == null
                    || c.burstTime < best.burstTime
                    || (c.burstTime == best.burstTime && c.arrivalTime < best.arrivalTime)) {
                best = c;
            }
        }
        if (best != null) ready.remove(best);
        return best;
    }

    // SJF is non-preemptive, so never preempt
    @Override
    public boolean shouldPreempt(PCB running, Queue<PCB> ready) {
        return false;
    }

    @Override
    public void onTick(PCB running) {
    }
}
