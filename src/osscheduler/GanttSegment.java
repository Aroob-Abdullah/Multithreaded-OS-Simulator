package osscheduler;

// One block of the Gantt chart: a process (or idle) from start to end.
public class GanttSegment {
    public static final int IDLE = -1; // pid used when the CPU is idle

    public final int pid;
    public final int start;
    public int end;

    public GanttSegment(int pid, int start, int end) {
        this.pid = pid;
        this.start = start;
        this.end = end;
    }

    // text shown in the chart: P1, P2,.. or IDLE
    public String label() {
        return pid == IDLE ? "IDLE" : "P" + pid;
    }
}
