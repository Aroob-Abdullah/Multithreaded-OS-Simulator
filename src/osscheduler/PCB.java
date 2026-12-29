package osscheduler;

// Stores the information and timing values for one simulated process
public class PCB {
    int id;
    String state;
    int burstTime;
    int priority;
    int memoryRequired;
    int remainingTime;

    // All processes arrive at simulation time 0
    int arrivalTime = 0;

    // -1 means these times have not been recorded yet
    int startTime = -1;
    int terminationTime = -1;

    int waitingTime;
    int turnaroundTime;

    public PCB(int id, int burstTime, int priority, int memoryRequired) {
        this.id = id;
        this.state = "New";
        this.burstTime = burstTime;
        this.priority = priority;
        this.memoryRequired = memoryRequired;

        // Before the process runs, its full CPU burst is still remaining
        this.remainingTime = burstTime;
    }

    // A fresh copy that has not run yet, so the same job can be simulated again
    public PCB copy() {
        PCB p = new PCB(id, burstTime, priority, memoryRequired);
        p.arrivalTime = arrivalTime;
        return p;
    }
}
