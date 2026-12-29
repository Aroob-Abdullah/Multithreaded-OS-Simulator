package osscheduler;

// Tracks how much of the 2048 MB of simulated memory is in use
public class MemoryManager {
    public static final int TOTAL_MEMORY = 2048;
    private int usedMemory = 0;

    // Free memory is the total capacity minus the amount in use
    public int getAvailableMemory() {
        return TOTAL_MEMORY - usedMemory;
    }

    // Memory in use as a percentage of the total
    public double getUsagePercentage() {
        return usagePercentageWith(0);
    }

    // What the percentage would become if this amount was also reserved
    public double usagePercentageWith(int amount) {
        return (usedMemory + amount) * 100.0 / TOTAL_MEMORY;
    }

    // Reserve memory only if the amount is positive and fits
    public boolean reserveMemory(int amount) {
        if (amount <= 0 || amount > getAvailableMemory()) {
            return false;
        }

        usedMemory += amount;
        return true;
    }

    // Subtract the released amount from used memory
    public void releaseMemory(int amount) {
        if (amount > 0 && amount <= usedMemory) {
            usedMemory -= amount;
        }
    }
}
