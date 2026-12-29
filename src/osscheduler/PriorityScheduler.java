package osscheduler;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Queue;

/**
 * Non-preemptive Priority scheduling with starvation detection and aging.
 *
 * - Priority 1 is the highest and 30 is the lowest.
 * - Equal priorities: the process that entered the ready queue first runs first.
 * - Starvation: a process waits in the ready queue more than N x 5 ms,
 *   where N = number of processes in the ready queue when it entered (counting itself).
 * - Aging: a starved process gets priority - 1 right away, then - 1 every 4 ms
 *   while it keeps waiting. The priority never goes below 1.
 *
 * The main thread calls in every ms:
 *   finishProcess()  at the start of the ms
 *   runOneMs()       after Thread 2 and Thread 3 have done their work
 */
public class PriorityScheduler {
    public static final int IDLE = -1;

    // One block of the Gantt chart
    public static class GanttBlock {
        public int processId;   // IDLE if the CPU had nothing to run
        public int start;
        public int end;

        GanttBlock(int processId, int start, int end) {
            this.processId = processId;
            this.start = start;
            this.end = end;
        }
    }

    // What we need to know about a process while it waits in the ready queue
    private static class WaitInfo {
        int entryTime;            // when it entered the ready queue
        int n;                    // N, fixed when it entered
        boolean starved = false;
        int lastAgingTime;
    }

    private Queue<PCB> readyQueue;
    private MemoryManager memory;
    private SimulationClock clock;

    private PCB running = null;
    private HashMap<PCB, WaitInfo> waiting = new HashMap<>();
    private HashMap<PCB, Integer> originalPriority = new HashMap<>();

    private List<GanttBlock> gantt = new ArrayList<>();
    private List<PCB> finished = new ArrayList<>();
    private List<PCB> starved = new ArrayList<>();

    public PriorityScheduler(Queue<PCB> readyQueue, MemoryManager memory, SimulationClock clock) {
        this.readyQueue = readyQueue;
        this.memory = memory;
        this.clock = clock;
    }

    // If the running process has no time left: terminate it and free its memory
    public PCB finishProcess() {
        if (running == null || running.remainingTime > 0) {
            return null;
        }
        PCB done = running;
        done.terminationTime = clock.getTime();
        done.turnaroundTime = done.terminationTime - done.arrivalTime;
        done.waitingTime = done.turnaroundTime - done.burstTime;
        done.state = "Terminated";
        memory.releaseMemory(done.memoryRequired);
        finished.add(done);
        running = null;
        return done;
    }

    // Check starvation and aging, pick a process if the CPU is free, run it for 1 ms
    public void runOneMs() {
        int now = clock.getTime();

        synchronized (readyQueue) {
            checkStarvation(now);
            if (running == null) {
                dispatch(now);
            }
        }

        if (running != null) {
            running.remainingTime--;
            addToGantt(running.id, now);
        } else {
            addToGantt(IDLE, now);
        }
    }

    private void checkStarvation(int now) {
        // Forget processes that left the ready queue (dispatched or swapped out)
        waiting.keySet().retainAll(readyQueue);

        int position = 0;
        for (PCB p : readyQueue) {
            position++;
            WaitInfo info = waiting.get(p);

            if (info == null) {
                // Just entered the ready queue. New processes are added at the end,
                // so their position is the number of processes in the queue (N).
                info = new WaitInfo();
                info.entryTime = now;
                info.n = position;
                waiting.put(p, info);
                originalPriority.putIfAbsent(p, p.priority);
            }

            int waited = now - info.entryTime;
            if (!info.starved && waited > info.n * 5) {
                info.starved = true;
                if (!starved.contains(p)) {
                    starved.add(p);
                }
                age(p, info, now);
            } else if (info.starved && now - info.lastAgingTime >= 4) {
                age(p, info, now);
            }
        }
    }

    private void age(PCB p, WaitInfo info, int now) {
        if (p.priority > 1) {
            p.priority--;
        }
        info.lastAgingTime = now;
    }

    // Smallest priority number wins. Using "<" keeps arrival order on ties.
    private void dispatch(int now) {
        PCB best = null;
        for (PCB p : readyQueue) {
            if (p.state.equals("Ready") && (best == null || p.priority < best.priority)) {
                best = p;
            }
        }
        if (best == null) {
            return;
        }
        readyQueue.remove(best);
        best.state = "Running";
        if (best.startTime == -1) {
            best.startTime = now;
        }
        running = best;
    }

    // Extend the last block if it is the same process, otherwise start a new block
    private void addToGantt(int processId, int now) {
        if (!gantt.isEmpty()) {
            GanttBlock last = gantt.get(gantt.size() - 1);
            if (last.processId == processId && last.end == now) {
                last.end = now + 1;
                return;
            }
        }
        gantt.add(new GanttBlock(processId, now, now + 1));
    }

    public boolean isCpuBusy() {
        return running != null;
    }

    public List<GanttBlock> getGanttChart() {
        return gantt;
    }

    public List<PCB> getFinishedProcesses() {
        return finished;
    }

    public List<PCB> getStarvedProcesses() {
        return starved;
    }

    public double getAverageWaitingTime() {
        double total = 0;
        for (PCB p : finished) {
            total += p.waitingTime;
        }
        return finished.isEmpty() ? 0 : total / finished.size();
    }

    public double getAverageTurnaroundTime() {
        double total = 0;
        for (PCB p : finished) {
            total += p.turnaroundTime;
        }
        return finished.isEmpty() ? 0 : total / finished.size();
    }

    public void printStarvedProcesses() {
        if (starved.isEmpty()) {
            System.out.println("No process suffered from starvation.");
            return;
        }
        System.out.println("Processes that suffered from starvation:");
        for (PCB p : starved) {
            System.out.println("  P" + p.id + " (priority " + originalPriority.get(p)
                    + " -> " + p.priority + " after aging)");
        }
    }
}
