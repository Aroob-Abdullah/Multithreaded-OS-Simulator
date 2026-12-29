package osscheduler;

import java.util.Queue;

// Interface for the CPU scheduling algorithms (SJF and Round Robin).
// CpuSimulator uses these methods to decide which process runs.
public interface CpuScheduler {
    String getName();

    // choose the next process from the ready queue and remove it
    PCB pickNext(Queue<PCB> ready);

    // true if the running process must leave the CPU now
    boolean shouldPreempt(PCB running, Queue<PCB> ready);

    // called after the running process used 1 ms
    void onTick(PCB running);
}
