package osscheduler;

import java.util.ArrayList;
import java.util.List;

// Builds the Gantt chart; same process in a row = one block
public class GanttBuilder {
    private final List<GanttSegment> segments = new ArrayList<>();

    // records that a process used the CPU during [time, time + 1)
    public void record(int pid, int time) {
        if (!segments.isEmpty()) {
            GanttSegment last = segments.get(segments.size() - 1);
            if (last.pid == pid && last.end == time) {
                last.end = time + 1; // same process continues
                return;
            }
        }
        segments.add(new GanttSegment(pid, time, time + 1));
    }

    public List<GanttSegment> getSegments() {
        return segments;
    }
}
