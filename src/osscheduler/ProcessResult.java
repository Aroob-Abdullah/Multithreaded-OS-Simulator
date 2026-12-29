package osscheduler;

// One row of the results table (the final times of one process).
public class ProcessResult {
    public final int pid;
    public final int burstTime;
    public final int startTime;
    public final int terminationTime;
    public final int waitingTime;
    public final int turnaroundTime;
    public final int responseTime; // from arrival until the process first runs

    public ProcessResult(int pid, int burstTime, int startTime, int terminationTime,
            int waitingTime, int turnaroundTime, int responseTime) {
        this.pid = pid;
        this.burstTime = burstTime;
        this.startTime = startTime;
        this.terminationTime = terminationTime;
        this.waitingTime = waitingTime;
        this.turnaroundTime = turnaroundTime;
        this.responseTime = responseTime;
    }

    public static ProcessResult from(PCB p) {
        return new ProcessResult(p.id, p.burstTime, p.startTime, p.terminationTime,
                p.waitingTime, p.turnaroundTime, p.startTime - p.arrivalTime);
    }
}
