package osscheduler;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;
import java.util.function.Consumer;

// Simulates the CPU 1 ms at a time. The main thread calls tick() every ms.
// It records the Gantt chart and calculates the times of each process.
public class CpuSimulator {
    private final CpuScheduler scheduler;
    private final GanttBuilder gantt = new GanttBuilder();
    private final List<PCB> finished = new ArrayList<>();
    private PCB running = null;  // process using the CPU (null = idle)
    private Consumer<PCB> onFinish = p -> { };  // called when a process finishes

    public CpuSimulator(CpuScheduler scheduler) {
        this.scheduler = scheduler;
    }

    // sets the action to run when a process finishes (used to release its memory)
    public void setOnFinish(Consumer<PCB> onFinish) {
        this.onFinish = onFinish;
    }

    // runs the CPU for 1 ms
    public void tick(int now, Queue<PCB> ready) {
        // if the quantum is over, send the process back to the ready queue
        if (running != null && scheduler.shouldPreempt(running, ready)) {
            running.state = "Ready";
            ready.add(running);
            running = null;
        }
        // if the CPU is free pick the next process
        if (running == null) {
            running = scheduler.pickNext(ready);
            if (running != null) {
                if (running.startTime < 0) running.startTime = now;
                running.state = "Running";
            }
        }
        // no process to run: CPU is idle
        if (running == null) {
            gantt.record(GanttSegment.IDLE, now);
            return;
        }
        gantt.record(running.id, now);
        running.remainingTime--;
        scheduler.onTick(running);
        // process finished: calculate its times
        if (running.remainingTime <= 0) {
            running.terminationTime = now + 1;
            running.turnaroundTime = running.terminationTime - running.arrivalTime;
            running.waitingTime = running.turnaroundTime - running.burstTime;
            running.state = "Terminated";
            finished.add(running);
            PCB done = running;
            running = null;
            onFinish.accept(done);
        }
    }

    public boolean isCpuBusy() {
        return running != null;
    }

    public int finishedCount() {
        return finished.size();
    }

    // returns the final result (Gantt chart + table rows sorted by process ID)
    public AlgorithmResult getResult() {
        List<ProcessResult> rows = new ArrayList<>();
        List<PCB> sorted = new ArrayList<>(finished);
        sorted.sort(Comparator.comparingInt(p -> p.id));
        for (PCB p : sorted) rows.add(ProcessResult.from(p));
        return new AlgorithmResult(scheduler.getName(), rows, gantt.getSegments());
    }

    // helper for testing a scheduler alone (no threads, no memory limit)
    public static AlgorithmResult runStandalone(CpuScheduler scheduler, List<PCB> input) {
        CpuSimulator sim = new CpuSimulator(scheduler);
        List<PCB> pending = new ArrayList<>();
        for (PCB p : input) pending.add(p.copy());
        int total = pending.size();
        Queue<PCB> ready = new LinkedList<>();

        int now = 0;
        while (sim.finishedCount() < total) {
            for (int i = 0; i < pending.size(); ) {
                if (pending.get(i).arrivalTime <= now) {
                    PCB p = pending.remove(i);
                    p.state = "Ready";
                    ready.add(p);
                } else {
                    i++;
                }
            }
            sim.tick(now, ready);
            now++;
            if (now > 1_000_000) throw new IllegalStateException("Simulation did not finish");
        }
        return sim.getResult();
    }
}
