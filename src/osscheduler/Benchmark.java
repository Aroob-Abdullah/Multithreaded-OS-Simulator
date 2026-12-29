package osscheduler;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Compares the algorithms on 300 random workloads instead of a single one.
 * The seed is fixed, so the numbers are the same every time.
 */
public class Benchmark {
    private static final int WORKLOADS = 300;
    private static final int JOBS = 8;

    public static void main(String[] args) throws InterruptedException {
        System.out.println("Average of " + WORKLOADS + " random workloads, " + JOBS + " jobs each (ms)");
        for (boolean mediumTerm : new boolean[] {false, true}) {
            System.out.println();
            System.out.println("Medium-term scheduler " + (mediumTerm ? "on" : "off"));
            System.out.printf("%-14s %-9s %-11s %-9s %-9s %-9s %-6s%n", "Algorithm",
                    "Waiting", "Turnaround", "Response", "Longest", "Switches", "Swaps");
            for (Algorithm algorithm : Algorithm.values())
                printAverages(algorithm, mediumTerm);
        }
    }

    private static void printAverages(Algorithm algorithm, boolean mediumTerm)
            throws InterruptedException {
        double waiting = 0, turnaround = 0, response = 0, longest = 0, switches = 0, swaps = 0;
        Random random = new Random(1); // every algorithm gets the same workloads
        for (int i = 0; i < WORKLOADS; i++) {
            Simulation run = new Simulation(randomJobs(random, JOBS), algorithm, mediumTerm).run();
            AlgorithmResult r = run.getResult();
            waiting += r.averageWaitingTime();
            turnaround += r.averageTurnaroundTime();
            response += r.averageResponseTime();
            longest += r.longestWaitingTime();
            switches += r.contextSwitches();
            swaps += run.getSwaps().size();
        }
        System.out.printf("%-14s %-9.1f %-11.1f %-9.1f %-9.1f %-9.1f %-6.1f%n", algorithm,
                waiting / WORKLOADS, turnaround / WORKLOADS, response / WORKLOADS,
                longest / WORKLOADS, switches / WORKLOADS, swaps / WORKLOADS);
    }

    // Burst 1-25 ms, priority 1-30, memory 100-900 MB
    static List<PCB> randomJobs(Random random, int count) {
        List<PCB> jobs = new ArrayList<>();
        for (int id = 1; id <= count; id++) {
            jobs.add(new PCB(id, 1 + random.nextInt(25), 1 + random.nextInt(30),
                    100 + random.nextInt(801)));
        }
        return jobs;
    }
}
