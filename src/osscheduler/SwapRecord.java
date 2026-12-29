package osscheduler;

// Stores one intervention for the results section.
public class SwapRecord {
    int time;
    int processId;
    double beforePercentage;
    double afterPercentage;
    String action;
    String beforeState;
    String afterState;

    public SwapRecord(int time, int processId, double beforePercentage,
            double afterPercentage, String action, String beforeState,
            String afterState) {
        this.time = time;
        this.processId = processId;
        this.beforePercentage = beforePercentage;
        this.afterPercentage = afterPercentage;
        this.action = action;
        this.beforeState = beforeState;
        this.afterState = afterState;
    }
}
