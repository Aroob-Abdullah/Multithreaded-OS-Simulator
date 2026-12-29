package osscheduler;

/**
 * Shared simulation clock. One tick = 1 ms.
 *
 * Only the thread that creates the clock (the main thread) can move time
 * forward. All other threads and the scheduling algorithms only read it.
 *
 * Order of events in every ms:
 *   1. Terminate the process that finished its burst and release its memory
 *   2. Thread 2 (long-term scheduler) loads jobs that fit in memory
 *   3. Thread 3 (medium-term scheduler) swaps out or swaps in
 *   4. The CPU scheduler chooses a process (if the CPU is free) and runs it for 1 ms
 *   5. The main thread calls tick()
 */
public class SimulationClock {
    private int time = 0;
    private final Thread owner;

    public SimulationClock() {
        owner = Thread.currentThread();
    }

    public synchronized int getTime() {
        return time;
    }

    public synchronized void tick() {
        if (Thread.currentThread() != owner) {
            throw new IllegalStateException("Only the main thread can advance the clock");
        }
        time++;
    }
}
