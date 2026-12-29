package osscheduler;

import java.util.LinkedList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.Semaphore;

/**
 * Runs one algorithm on a list of jobs, from time 0 until every job has finished.
 *
 * Thread 2 is the long-term scheduler and Thread 3 is the medium-term scheduler.
 * The main thread runs the CPU and advances the clock. Semaphores make the three
 * threads take turns in the same order every ms, so a run always gives the same result.
 */
public class Simulation {
    private final Algorithm algorithm;
    private final boolean mediumTermEnabled;
    private final int totalJobs;

    private final Queue<PCB> jobQueue = new LinkedList<>();
    private final Queue<PCB> readyQueue = new LinkedList<>();
    private final Queue<PCB> suspendQueue = new LinkedList<>();
    private final MemoryManager memory = new MemoryManager();

    // Zero-initialized semaphores order the three scheduling phases.
    private final Semaphore checkAdmission = new Semaphore(0);
    private final Semaphore admissionChecked = new Semaphore(0);
    private final Semaphore checkMemory = new Semaphore(0);
    private final Semaphore checkFinished = new Semaphore(0);

    private CpuSimulator cpu;                     // used by SJF and Round Robin
    private PriorityScheduler priorityScheduler;  // used by Priority
    private MediumTermScheduler mediumTerm;
    private SimulationClock clock;
    private AlgorithmResult result;

    // Works on copies, so the same jobs can be used again with another algorithm.
    public Simulation(List<PCB> jobs, Algorithm algorithm, boolean mediumTermEnabled) {
        for (PCB job : jobs)
            jobQueue.add(job.copy());
        this.totalJobs = jobs.size();
        this.algorithm = algorithm;
        this.mediumTermEnabled = mediumTermEnabled;
    }

    // Can be called once. Returns this object so the results can be read from it.
    public Simulation run() throws InterruptedException {
        clock = new SimulationClock();
        chooseCpuScheduler();
        mediumTerm = new MediumTermScheduler(readyQueue, suspendQueue, memory,
                checkMemory, checkFinished, mediumTermEnabled);

        Thread thread2 = new Thread(this::longTermScheduler);
        Thread thread3 = new Thread(mediumTerm);
        thread2.start();
        thread3.start();
        try {
            runUntilAllFinish();
        } finally {
            // Wake blocked workers so all threads can terminate.
            thread2.interrupt();
            mediumTerm.finish();
            thread2.join();
            thread3.join();
        }

        result = (cpu != null) ? cpu.getResult() : ResultPrinter.fromPriority(priorityScheduler);
        return this;
    }

    private void chooseCpuScheduler() {
        if (algorithm == Algorithm.PRIORITY) {
            // PriorityScheduler releases memory itself in finishProcess().
            priorityScheduler = new PriorityScheduler(readyQueue, memory, clock);
            return;
        }
        cpu = new CpuSimulator(algorithm == Algorithm.SJF ? new SJFScheduler() : new RRScheduler());
        cpu.setOnFinish(done -> memory.releaseMemory(done.memoryRequired));
    }

    // Main thread: advance the simulation exactly once per CPU interval.
    private void runUntilAllFinish() throws InterruptedException {
        while (true) {
            if (priorityScheduler != null)
                priorityScheduler.finishProcess();

            int completed = (cpu != null) ? cpu.finishedCount()
                    : priorityScheduler.getFinishedProcesses().size();
            if (completed == totalJobs)
                break;

            // Wait for Thread 2 before allowing Thread 3 to access memory.
            if (!jobQueue.isEmpty()) {
                checkAdmission.release();
                admissionChecked.acquire();
            }

            boolean cpuBusy = (cpu != null) ? cpu.isCpuBusy() : priorityScheduler.isCpuBusy();
            mediumTerm.prepare(clock.getTime(), cpuBusy);
            checkMemory.release();
            checkFinished.acquire();

            // Run the selected CPU scheduling algorithm for one ms.
            if (cpu != null)
                cpu.tick(clock.getTime(), readyQueue);
            else
                priorityScheduler.runOneMs();

            clock.tick();
        }
    }

    // Thread 2: once per ms, admit jobs in file order while they fit in memory.
    private void longTermScheduler() {
        try {
            while (true) {
                checkAdmission.acquire();
                while (!jobQueue.isEmpty()
                        && memory.reserveMemory(jobQueue.peek().memoryRequired)) {
                    PCB nextJob = jobQueue.remove();
                    nextJob.state = "Ready";
                    readyQueue.add(nextJob);
                }
                admissionChecked.release();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public AlgorithmResult getResult() {
        return result;
    }

    // The Priority scheduler with its starvation details, or null for SJF and Round Robin
    public PriorityScheduler getPriorityScheduler() {
        return priorityScheduler;
    }

    public Queue<SwapRecord> getSwaps() {
        return mediumTerm.getRecords();
    }

    public int getAvailableMemory() {
        return memory.getAvailableMemory();
    }

    public int getEndTime() {
        return clock.getTime();
    }
}
