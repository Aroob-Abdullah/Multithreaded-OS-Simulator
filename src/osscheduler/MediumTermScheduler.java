package osscheduler;

import java.util.LinkedList;
import java.util.Queue;
import java.util.concurrent.Semaphore;

/**
 * Thread 3: the medium-term scheduler. It keeps memory use under control.
 *
 * - Above 90%: swap out the largest process in the ready queue.
 * - Below 70%: swap in the first suspended process that fits.
 *
 * A process only comes back if memory stays at 90% or less afterwards. Without this
 * check it would be swapped out again 1 ms later, then back in, and so on (thrashing).
 * The exception is empty memory: a process larger than 90% can only run alone.
 */
public class MediumTermScheduler implements Runnable {
    private static final double SWAP_OUT_ABOVE = 90;
    private static final double SWAP_IN_BELOW = 70;

    private Queue<PCB> readyQueue;
    private Queue<PCB> suspendQueue;
    private MemoryManager memory;
    private Queue<SwapRecord> records = new LinkedList<>();
    private Semaphore checkMemory;
    private Semaphore checkFinished;
    private boolean enabled;
    private boolean finished = false;
    private boolean cpuBusy;
    private int time;

    public MediumTermScheduler(Queue<PCB> readyQueue, Queue<PCB> suspendQueue,
            MemoryManager memory, Semaphore checkMemory,
            Semaphore checkFinished, boolean enabled) {
        this.readyQueue = readyQueue;
        this.suspendQueue = suspendQueue;
        this.memory = memory;
        this.checkMemory = checkMemory;
        this.checkFinished = checkFinished;
        this.enabled = enabled;
    }

    // Main passes the shared time before waking Thread 3.
    public void prepare(int time, boolean cpuBusy) {
        this.time = time;
        this.cpuBusy = cpuBusy;
    }

    public void finish() {
        finished = true;
        checkMemory.release();
    }

    public Queue<SwapRecord> getRecords() {
        return records;
    }

    public void run() {
        try {
            while (true) {
                checkMemory.acquire();
                if (finished)
                    break;

                if (enabled) {
                    double usage = memory.getUsagePercentage();
                    if (usage > SWAP_OUT_ABOVE)
                        swapOut();
                    else if (usage < SWAP_IN_BELOW)
                        swapIn();
                }

                checkFinished.release();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void swapOut() {
        // Do not suspend the last ready process when the CPU is idle.
        if (!cpuBusy && readyQueue.size() <= 1)
            return;

        PCB selected = null;
        for (PCB job : readyQueue) {
            if (job.state.equals("Ready")) {
                if (selected == null || job.memoryRequired > selected.memoryRequired)
                    selected = job;
            }
        }

        if (selected != null) {
            double before = memory.getUsagePercentage();
            String oldState = selected.state;
            readyQueue.remove(selected);
            memory.releaseMemory(selected.memoryRequired);
            selected.state = "Suspended";
            suspendQueue.add(selected);
            records.add(new SwapRecord(time, selected.id, before,
                    memory.getUsagePercentage(), "Swap Out", oldState, selected.state));
        }
    }

    private void swapIn() {
        PCB selected = null;
        // Choose the first suspended process that can stay in memory.
        for (PCB job : suspendQueue) {
            if (canStay(job)) {
                selected = job;
                break;
            }
        }

        if (selected != null) {
            double before = memory.getUsagePercentage();
            String oldState = selected.state;
            if (memory.reserveMemory(selected.memoryRequired)) {
                suspendQueue.remove(selected);
                selected.state = "Ready";
                readyQueue.add(selected);
                records.add(new SwapRecord(time, selected.id, before,
                        memory.getUsagePercentage(), "Swap In", oldState, selected.state));
            }
        }
    }

    // True if bringing this process back would not make swapOut() remove it again
    private boolean canStay(PCB job) {
        boolean memoryEmpty = memory.getAvailableMemory() == MemoryManager.TOTAL_MEMORY;
        return memoryEmpty || memory.usagePercentageWith(job.memoryRequired) <= SWAP_OUT_ABOVE;
    }
}
