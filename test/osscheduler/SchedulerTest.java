package osscheduler;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Test cases for SJF, Round Robin, the medium-term scheduler and the job reader.
 * They use the full simulation with its three threads.
 * Expected values were calculated by hand. Run this class and check PASS/FAIL.
 */
public class SchedulerTest {
    static int passed = 0;
    static int failed = 0;

    public static void main(String[] args) throws Exception {
        testSJF();
        testSJFWaitsForMemory();
        testRoundRobin();
        testSwapOutAndIn();
        testNoThrashing();
        testHugeProcess();
        testSameJobsForEveryAlgorithm();
        testRandomWorkloads();
        testJobReader();

        System.out.println();
        System.out.println("Passed: " + passed + "   Failed: " + failed);
        if (failed > 0)
            System.exit(1);
    }

    // The shortest job runs first. P2 and P3 are equal, so the first in the file wins.
    static void testSJF() throws InterruptedException {
        System.out.println("Test 1: SJF");
        Simulation run = run(Algorithm.SJF, false, "1:8:3:300", "2:4:2:400", "3:4:5:500", "4:6:1:200");
        AlgorithmResult r = run.getResult();

        check("Gantt chart", "P2[0-4] P3[4-8] P4[8-14] P1[14-22]", gantt(r));
        check("Average waiting", "6.50", format(r.averageWaitingTime()));
        check("Average turnaround", "12.00", format(r.averageTurnaroundTime()));
        check("Longest wait", "14", "" + r.longestWaitingTime());
        check("Context switches", "3", "" + r.contextSwitches());
    }

    // P2 is the shortest, but it does not fit in memory until P1 finishes at 9 ms.
    static void testSJFWaitsForMemory() throws InterruptedException {
        System.out.println("\nTest 2: SJF can only choose from jobs that are in memory");
        Simulation run = run(Algorithm.SJF, false, "1:9:1:1500", "2:1:1:1000", "3:2:1:100");

        check("Gantt chart", "P1[0-9] P2[9-10] P3[10-12]", gantt(run.getResult()));
    }

    // P2 needs exactly one quantum, so it must finish without going back to the queue.
    static void testRoundRobin() throws InterruptedException {
        System.out.println("\nTest 3: Round Robin, quantum 5 ms");
        Simulation run = run(Algorithm.ROUND_ROBIN, false, "1:12:1:100", "2:5:1:100", "3:7:1:100");
        AlgorithmResult r = run.getResult();

        check("Gantt chart", "P1[0-5] P2[5-10] P3[10-15] P1[15-20] P3[20-22] P1[22-24]", gantt(r));
        check("Average waiting", "10.67", format(r.averageWaitingTime()));
        check("Average response", "5.00", format(r.averageResponseTime()));
    }

    // All five jobs use 2000 MB = 97.7%, so the largest (P1) is swapped out at 0 ms.
    // When P2 finishes at 4 ms memory drops to 1100 MB = 53.7% and P1 comes back.
    static void testSwapOutAndIn() throws InterruptedException {
        System.out.println("\nTest 4: medium-term scheduler");
        String[] jobs = {"1:10:1:500", "2:4:1:400", "3:6:1:400", "4:7:1:400", "5:8:1:300"};
        Simulation run = run(Algorithm.SJF, true, jobs);

        check("Swaps", "0:P1 out 4:P1 in", swaps(run));
        check("Gantt chart", "P2[0-4] P3[4-10] P4[10-17] P5[17-25] P1[25-35]", gantt(run.getResult()));
        check("Memory released", "2048", "" + run.getAvailableMemory());
        check("No swaps when it is off", "", swaps(run(Algorithm.SJF, false, jobs)));
    }

    // P1 is swapped out at 0 ms, which leaves 1100 MB = 53.7%. P1 fits again right away,
    // but it would bring memory back to 97.7%. It must wait until P2 finishes at 6 ms.
    static void testNoThrashing() throws InterruptedException {
        System.out.println("\nTest 5: a process is not swapped in just to be swapped out again");
        Simulation run = run(Algorithm.SJF, true, "1:20:3:900", "2:6:2:700", "3:9:5:400");

        check("Swaps", "0:P1 out 6:P1 in", swaps(run));
        check("Gantt chart", "P2[0-6] P3[6-15] P1[15-35]", gantt(run.getResult()));
    }

    // P1 needs 97.7% of memory, so it can only come back when memory is empty.
    static void testHugeProcess() throws InterruptedException {
        System.out.println("\nTest 6: a process larger than 90% of memory still finishes");
        Simulation run = run(Algorithm.SJF, true, "1:5:1:2000", "2:3:1:40");

        check("Swaps", "0:P1 out 3:P1 in", swaps(run));
        check("Gantt chart", "P2[0-3] P1[3-8]", gantt(run.getResult()));
    }

    // Aging changes the priority of a process, but only inside its own run.
    static void testSameJobsForEveryAlgorithm() throws InterruptedException {
        System.out.println("\nTest 7: running one algorithm does not change the jobs for the next");
        List<PCB> jobs = jobs("1:8:3:300", "2:4:2:400", "3:4:5:500", "4:6:1:200");
        String before = gantt(new Simulation(jobs, Algorithm.PRIORITY, true).run().getResult());
        for (Algorithm algorithm : Algorithm.values())
            new Simulation(jobs, algorithm, true).run();
        String after = gantt(new Simulation(jobs, Algorithm.PRIORITY, true).run().getResult());

        check("Same result again", before, after);
        check("Priorities unchanged", "3 2 5 1", jobs.get(0).priority + " " + jobs.get(1).priority
                + " " + jobs.get(2).priority + " " + jobs.get(3).priority);
    }

    // Rules that must hold for any workload.
    static void testRandomWorkloads() throws InterruptedException {
        System.out.println("\nTest 8: 200 random workloads, every algorithm, medium-term scheduler on");
        Random random = new Random(7);
        int wrongTime = 0, memoryLeft = 0, earlySwapIns = 0;

        for (int i = 0; i < 200; i++) {
            List<PCB> jobs = Benchmark.randomJobs(random, 1 + random.nextInt(9));
            int totalBurst = 0;
            for (PCB job : jobs) totalBurst += job.burstTime;

            for (Algorithm algorithm : Algorithm.values()) {
                Simulation run = new Simulation(jobs, algorithm, true).run();
                if (run.getEndTime() != totalBurst || !everyJobGotItsBurst(run.getResult()))
                    wrongTime++;
                if (run.getAvailableMemory() != MemoryManager.TOTAL_MEMORY)
                    memoryLeft++;
                for (SwapRecord swap : run.getSwaps()) {
                    if (swap.action.equals("Swap In") && swap.beforePercentage > 0
                            && swap.afterPercentage > 90)
                        earlySwapIns++;
                }
            }
        }
        check("Runs where a job got the wrong CPU time", "0", "" + wrongTime);
        check("Runs that did not release all memory", "0", "" + memoryLeft);
        check("Swap-ins that went above 90%", "0", "" + earlySwapIns);
    }

    static void testJobReader() throws IOException {
        System.out.println("\nTest 9: job reader");
        System.out.println("  (each rejected file prints one \"Invalid input\" line)");
        check("Valid file, both separators", "2", "" + read("1:8:3:300\n\n2:4:2;400\n"));
        check("Missing field", "0", "" + read("1:8:3:300\n2:4:2\n"));
        check("Not a number", "0", "" + read("1:abc:3:300\n"));
        check("Priority out of range", "0", "" + read("1:8:31:300\n"));
        check("More memory than the machine has", "0", "" + read("1:8:3:2049\n"));
        check("Duplicate process ID", "0", "" + read("1:8:3:300\n1:4:2:400\n"));
    }

    // ------------------------------------------------------------------

    static Simulation run(Algorithm algorithm, boolean mediumTerm, String... lines)
            throws InterruptedException {
        return new Simulation(jobs(lines), algorithm, mediumTerm).run();
    }

    // Each job is written like a line of job.txt: "ID:Burst:Priority:Memory"
    static List<PCB> jobs(String... lines) {
        List<PCB> jobs = new ArrayList<>();
        for (String line : lines) {
            String[] parts = line.split(":");
            jobs.add(new PCB(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]),
                    Integer.parseInt(parts[2]), Integer.parseInt(parts[3])));
        }
        return jobs;
    }

    // Writes the text to a temporary file and returns how many jobs were read from it
    static int read(String text) throws IOException {
        File file = File.createTempFile("jobs", ".txt");
        try (FileWriter writer = new FileWriter(file)) {
            writer.write(text);
        }
        JobReader reader = new JobReader(file.getPath());
        reader.run();
        file.delete();
        return reader.getJobs().size();
    }

    static boolean everyJobGotItsBurst(AlgorithmResult r) {
        for (ProcessResult p : r.processes) {
            int time = 0;
            for (GanttSegment s : r.gantt) {
                if (s.pid == p.pid) time += s.end - s.start;
            }
            if (time != p.burstTime) return false;
        }
        return true;
    }

    static void check(String name, String expected, String actual) {
        if (expected.equals(actual)) {
            passed++;
            System.out.println("  PASS  " + name + ": " + actual);
        } else {
            failed++;
            System.out.println("  FAIL  " + name + ": expected " + expected + " but got " + actual);
        }
    }

    static String gantt(AlgorithmResult r) {
        String text = "";
        for (GanttSegment s : r.gantt)
            text += (text.isEmpty() ? "" : " ") + s.label() + "[" + s.start + "-" + s.end + "]";
        return text;
    }

    // time, process and direction, such as "0:P1 out 4:P1 in"
    static String swaps(Simulation run) {
        String text = "";
        for (SwapRecord s : run.getSwaps())
            text += (text.isEmpty() ? "" : " ") + s.time + ":P" + s.processId
                    + (s.action.equals("Swap Out") ? " out" : " in");
        return text;
    }

    static String format(double value) {
        return String.format("%.2f", value);
    }
}
