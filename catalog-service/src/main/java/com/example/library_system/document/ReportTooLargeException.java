package com.example.library_system.document;

public class ReportTooLargeException extends RuntimeException {

    private final long actualRows;
    private final int maxRows;

    public ReportTooLargeException(long actualRows, int maxRows) {
        super("Звіт містить " + actualRows + " записів, а PDF дозволяє не більше " + maxRows);
        this.actualRows = actualRows;
        this.maxRows = maxRows;
    }

    public long getActualRows() {
        return actualRows;
    }

    public int getMaxRows() {
        return maxRows;
    }
}
