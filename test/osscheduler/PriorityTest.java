package osscheduler;

import java.util.LinkedList;
import java.util.List;
import java.util.Queue;

/**
 * Test cases for PriorityScheduler and SimulationClock.
 * Expected values were calculated by hand. Run this class and check PASS/FAIL.
 */
public class PriorityTest {
    static int passed = 0;
    static int failed = 0;

    public static void main(String[] args) throws InterruptedException {
        testSampleFile();
        testEqualPriorities();
        testStarvationLimit();
        testMemoryFull();
        testSwapOutAndIn();
        testClockOwner();

        System.out.println();
        System.out.println("Passed: " + passed + "   Failed: " + failed);
    }

    // Sample job.txt: P2 and P3 have the same priority, so P2 runs first.
    // P1 is starved at 6 ms, aged to 2, and runs before P3.
    static void testSampleFile() {
        System.out.println("Test 1: sample job.txt");
        Simulation sim = new Simulation("1:25:4;500", "2:13:3;700", "3:20:3;100");
        sim.runToEnd();
        PriorityScheduler s = sim.scheduler;

        check("Gantt chart", "P2[0-13] P1[13-38] P3[38-58]", gantt(s));
        check("P1", "13 38 13 38", row(sim.job(1)));
        check("P2", "0 13 0 13", row(sim.job(2)));
        check("P3", "38 58 38 58", row(sim.job(3)));
        check("Average waiting", "17.00", format(s.getAverageWaitingTime()));
        check("Average turnaround", "36.33", format(s.getAverageTurnaroundTime()));
        check("Starved processes", "[1, 3]", ids(s.getStarvedProcesses()));
        check("P1 priority after aging", "2", "" + sim.job(1).priority);
        check("P3 priority after aging (not below 1)", "1", "" + sim.job(3).priority);

        s.printStarvedProcesses();
    }

    // Equal priorities are served in arrival order. Nobody waits long enough to starve.
    static void testEqualPriorities() {
        System.out.println("\nTest 2: equal priorities");
        Simulation sim = new Simulation("1:4:5;100", "2:3:5;100", "3:2:2;100", "4:1:5;100");
        sim.runToEnd();
        PriorityScheduler s = sim.scheduler;

        check("Gantt chart", "P3[0-2] P1[2-6] P2[6-9] P4[9-10]", gantt(s));
        check("Average waiting", "4.25", format(s.getAverageWaitingTime()));
        check("Average turnaround", "6.75", format(s.getAverageTurnaroundTime()));
        check("Starved processes", "[]", ids(s.getStarvedProcesses()));
    }

    // P4 waits exactly 20 ms = 4 x 5, which is not MORE than the limit, so it is not starved.
    // P1 (priority 30) is aged at 6, 10, 14, 18, 22, 26 and 30 ms -> priority 23.
    static void testStarvationLimit() {
        System.out.println("\nTest 3: starvation limit and aging every 4 ms");
        Simulation sim = new Simulation("1:10:30;100", "2:10:1;100", "3:10:1;100", "4:10:1;100");
        sim.runToEnd();
        PriorityScheduler s = sim.scheduler;

        check("Gantt chart", "P2[0-10] P3[10-20] P4[20-30] P1[30-40]", gantt(s));
        check("Starved processes", "[1]", ids(s.getStarvedProcesses()));
        check("P1 priority after aging", "23", "" + sim.job(1).priority);
        check("Average waiting", "15.00", format(s.getAverageWaitingTime()));
    }

    // P2 does not fit in memory until P1 finishes at 10 ms. P3 waits behind it (file order).
    static void testMemoryFull() {
        System.out.println("\nTest 4: memory full");
        Simulation sim = new Simulation("1:10:3;1500", "2:5:1;1000", "3:5:2;400");
        sim.runToEnd();
        PriorityScheduler s = sim.scheduler;

        check("Gantt chart", "P1[0-10] P2[10-15] P3[15-20]", gantt(s));
        check("P2", "10 15 10 15", row(sim.job(2)));
        check("Average waiting", "8.33", format(s.getAverageWaitingTime()));
        check("Average turnaround", "15.00", format(s.getAverageTurnaroundTime()));
    }

    // P1 is swapped out at 0 ms and swapped back in at 5 ms (done here by hand,
    // the way Thread 3 would do it). It must never run while suspended.
    static void testSwapOutAndIn() {
        System.out.println("\nTest 5: swap out and swap in");
        Simulation sim = new Simulation("1:5:1;500", "2:5:2;500", "3:5:3;500", "4:5:4;500");
        PCB p1 = sim.job(1);

        while (true) {
            int now = sim.clock.getTime();
            sim.scheduler.finishProcess();
            sim.loadJobs();

            if (now == 0) {                       // swap out
                sim.readyQueue.remove(p1);
                sim.memory.releaseMemory(p1.memoryRequired);
                p1.state = "Suspended";
            }
            if (now == 5) {                       // swap in
                sim.memory.reserveMemory(p1.memoryRequired);
                p1.state = "Ready";
                sim.readyQueue.add(p1);
            }

            if (sim.isDone() && !p1.state.equals("Suspended")) {
                break;
            }
            sim.scheduler.runOneMs();
            sim.clock.tick();
        }

        PriorityScheduler s = sim.scheduler;
        check("Gantt chart", "P2[0-5] P1[5-10] P3[10-15] P4[15-20]", gantt(s));
        check("P1 starts only after swap in", "5 10 5 10", row(p1));
        check("Average waiting", "7.50", format(s.getAverageWaitingTime()));
        check("All memory released at the end", "2048", "" + sim.memory.getAvailableMemory());
    }

    // Only the thread that created the clock can call tick()
    static void testClockOwner() throws InterruptedException {
        System.out.println("\nTest 6: clock can only be advanced by the main thread");
        final SimulationClock clock = new SimulationClock();
        clock.tick();

        final boolean[] refused = {false};
        Thread other = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    clock.tick();
                } catch (IllegalStateException e) {
                    refused[0] = true;
                }
            }
        });
        other.start();
        other.join();

        check("Other thread refused", "true", "" + refused[0]);
        check("Time", "1", "" + clock.getTime());
    }

    // ------------------------------------------------------------------

    // Small single-threaded simulation used only by these tests
    static class Simulation {
        Queue<PCB> jobQueue = new LinkedList<>();
        Queue<PCB> readyQueue = new LinkedList<>();
        MemoryManager memory = new MemoryManager();
        SimulationClock clock = new SimulationClock();
        PriorityScheduler scheduler = new PriorityScheduler(readyQueue, memory, clock);
        List<PCB> all = new LinkedList<>();

        // Each job is written like a line of job.txt: "ID:Burst:Priority;Memory"
        Simulation(String... jobs) {
            for (String line : jobs) {
                String[] parts = line.split("[:;]");
                jobQueue.add(new PCB(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]),
                        Integer.parseInt(parts[2]), Integer.parseInt(parts[3])));
            }
            all.addAll(jobQueue);
        }

        // Same rule as Thread 2: load jobs in file order, only if memory is available
        void loadJobs() {
            while (!jobQueue.isEmpty() && memory.reserveMemory(jobQueue.peek().memoryRequired)) {
                PCB job = jobQueue.remove();
                job.state = "Ready";
                readyQueue.add(job);
            }
        }

        boolean isDone() {
            return jobQueue.isEmpty() && readyQueue.isEmpty() && !scheduler.isCpuBusy();
        }

        void runToEnd() {
            while (true) {
                scheduler.finishProcess();
                loadJobs();
                if (isDone()) {
                    break;
                }
                scheduler.runOneMs();
                clock.tick();
            }
        }

        PCB job(int id) {
            for (PCB p : all) {
                if (p.id == id) {
                    return p;
                }
            }
            return null;
        }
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

    static String gantt(PriorityScheduler s) {
        String text = "";
        for (PriorityScheduler.GanttBlock b : s.getGanttChart()) {
            String name = (b.processId == PriorityScheduler.IDLE) ? "Idle" : "P" + b.processId;
            text += (text.isEmpty() ? "" : " ") + name + "[" + b.start + "-" + b.end + "]";
        }
        return text;
    }

    // start, termination, waiting, turnaround
    static String row(PCB p) {
        return p.startTime + " " + p.terminationTime + " " + p.waitingTime + " " + p.turnaroundTime;
    }

    static String ids(List<PCB> list) {
        String text = "[";
        for (int i = 0; i < list.size(); i++) {
            text += (i > 0 ? ", " : "") + list.get(i).id;
        }
        return text + "]";
    }

    static String format(double value) {
        return String.format("%.2f", value);
    }
}
