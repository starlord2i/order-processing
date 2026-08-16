package com.example.concurrencylab.support;

/**
 * One breadcrumb: which logical step ran on which thread, and when.
 */
public record StepTrace(String step, String thread, long elapsedMs) {

    public static StepTrace now(String step, long startedAtNanos) {
        long elapsedMs = (System.nanoTime() - startedAtNanos) / 1_000_000;
        return new StepTrace(step, Thread.currentThread().getName(), elapsedMs);
    }
}
