package osscheduler;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

// Prints the results: Gantt chart, results table, averages and the medium-term log.
public class ResultPrinter {
    private static final int LINE_WIDTH = 96; // Gantt chart wraps after this width

    // prints the title, Gantt chart and table
    public static void printAll(AlgorithmResult r) {
        System.out.println();
        System.out.println("==================== " + r.algorithmName + " ====================");
        printGantt(r.gantt);
        printTable(r);
    }

    // prints the Gantt chart (names on one line, times on the line below)
    public static void printGantt(List<GanttSegment> segments) {
        System.out.println("Gantt Chart:");
        StringBuilder top = new StringBuilder();
        StringBuilder bottom = new StringBuilder();
        int lastEnd = 0;
        for (GanttSegment s : segments) {
            String label = s.label();
            int w = Math.max(label.length() + 2, String.valueOf(s.end).length() + 2);
            if (top.length() + w + 1 > LINE_WIDTH) {
                flushRow(top, bottom, lastEnd);
            }
            top.append('|').append(center(label, w));
            bottom.append(padRight(String.valueOf(s.start), w + 1));
            lastEnd = s.end;
        }
        if (top.length() > 0) flushRow(top, bottom, lastEnd);
    }

    // prints one line of the Gantt chart and clears the buffers
    private static void flushRow(StringBuilder top, StringBuilder bottom, int endTime) {
        System.out.println(top + "|");
        System.out.println(bottom + String.valueOf(endTime));
        top.setLength(0);
        bottom.setLength(0);
    }

    // prints the results table and the two averages
    public static void printTable(AlgorithmResult r) {
        System.out.println();
        System.out.printf("%-12s %-8s %-8s %-13s %-9s %-11s%n",
                "Process ID", "Burst", "Start", "Termination", "Waiting", "Turnaround");
        System.out.println("-".repeat(65));
        for (ProcessResult p : r.processes) {
            System.out.printf("%-12s %-8d %-8d %-13d %-9d %-11d%n",
                    "P" + p.pid, p.burstTime, p.startTime, p.terminationTime,
                    p.waitingTime, p.turnaroundTime);
        }
        System.out.println("-".repeat(65));
        System.out.printf("Average Waiting Time    = %.2f ms%n", r.averageWaitingTime());
        System.out.printf("Average Turnaround Time = %.2f ms%n", r.averageTurnaroundTime());
    }

    // prints the Gantt chart of every run, then one table that compares them
    public static void printComparison(List<Simulation> runs) {
        for (Simulation run : runs) {
            System.out.println();
            System.out.println("==================== " + run.getResult().algorithmName
                    + " ====================");
            printGantt(run.getResult().gantt);
        }

        System.out.println();
        System.out.println("==================== Comparison ====================");
        System.out.printf("%-22s %-9s %-11s %-9s %-8s %-9s %-6s%n",
                "Algorithm", "Avg", "Avg", "Avg", "Longest", "Context", "Swaps");
        System.out.printf("%-22s %-9s %-11s %-9s %-8s %-9s %-6s%n",
                "", "Waiting", "Turnaround", "Response", "Wait", "Switches", "");
        System.out.println("-".repeat(80));
        for (Simulation run : runs) {
            AlgorithmResult r = run.getResult();
            System.out.printf("%-22s %-9.2f %-11.2f %-9.2f %-8d %-9d %-6d%n",
                    r.algorithmName, r.averageWaitingTime(), r.averageTurnaroundTime(),
                    r.averageResponseTime(), r.longestWaitingTime(), r.contextSwitches(),
                    run.getSwaps().size());
        }
        System.out.println("-".repeat(80));
        System.out.println("Times are in ms. Every algorithm ran the same jobs.");
    }

    // prints the medium-term scheduler log as a table
    public static void printMediumTermLog(Collection<SwapRecord> log) {
        System.out.println();
        System.out.println("Medium-Term Scheduler Log:");
        if (log == null || log.isEmpty()) {
            System.out.println("(no interventions)");
            return;
        }
        System.out.printf("%-6s %-8s %-11s %-10s %-10s %-13s %-12s%n",
                "Time", "Process", "Mem Before", "Mem After", "Action", "State Before", "State After");
        System.out.println("-".repeat(80));
        for (SwapRecord e : log) {
            System.out.printf("%-6d %-8s %-11s %-10s %-10s %-13s %-12s%n",
                    e.time, "P" + e.processId,
                    String.format("%.1f%%", e.beforePercentage),
                    String.format("%.1f%%", e.afterPercentage),
                    e.action, e.beforeState, e.afterState);
        }
    }

    // converts the Priority scheduler's output to AlgorithmResult
    // so it is printed in the same format as SJF and RR
    public static AlgorithmResult fromPriority(PriorityScheduler s) {
        List<ProcessResult> rows = new ArrayList<>();
        List<PCB> sorted = new ArrayList<>(s.getFinishedProcesses());
        sorted.sort(Comparator.comparingInt(p -> p.id));
        for (PCB p : sorted) rows.add(ProcessResult.from(p));

        List<GanttSegment> segments = new ArrayList<>();
        for (PriorityScheduler.GanttBlock b : s.getGanttChart()) {
            segments.add(new GanttSegment(b.processId, b.start, b.end));
        }
        return new AlgorithmResult("Priority (with Aging)", rows, segments);
    }

    // centers a text in a field of width w
    private static String center(String s, int w) {
        int total = w - s.length();
        int left = total / 2;
        return " ".repeat(left) + s + " ".repeat(total - left);
    }

    // adds spaces on the right until the text has width w
    private static String padRight(String s, int w) {
        return s.length() >= w ? s : s + " ".repeat(w - s.length());
    }
}
