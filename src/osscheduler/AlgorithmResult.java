package osscheduler;

import java.util.List;

// Result of one algorithm: its name, the table rows and the Gantt chart.
// SJF, RR and Priority all use this class so they are printed the same way.
public class AlgorithmResult {
    public final String algorithmName;
    public final List<ProcessResult> processes;
    public final List<GanttSegment> gantt;

    public AlgorithmResult(String algorithmName, List<ProcessResult> processes,
            List<GanttSegment> gantt) {
        this.algorithmName = algorithmName;
        this.processes = processes;
        this.gantt = gantt;
    }

    // average waiting time of all processes
    public double averageWaitingTime() {
        if (processes.isEmpty()) return 0;
        double sum = 0;
        for (ProcessResult r : processes) sum += r.waitingTime;
        return sum / processes.size();
    }

    // average turnaround time of all processes
    public double averageTurnaroundTime() {
        if (processes.isEmpty()) return 0;
        double sum = 0;
        for (ProcessResult r : processes) sum += r.turnaroundTime;
        return sum / processes.size();
    }

    // average time until a process first gets the CPU
    public double averageResponseTime() {
        if (processes.isEmpty()) return 0;
        double sum = 0;
        for (ProcessResult r : processes) sum += r.responseTime;
        return sum / processes.size();
    }

    // the worst waiting time of any single process
    public int longestWaitingTime() {
        int longest = 0;
        for (ProcessResult r : processes) longest = Math.max(longest, r.waitingTime);
        return longest;
    }

    // how many times the CPU moved from one process to another
    public int contextSwitches() {
        return Math.max(0, gantt.size() - 1);
    }
}
