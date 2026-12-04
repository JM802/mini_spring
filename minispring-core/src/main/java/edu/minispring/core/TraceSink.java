package edu.minispring.core;

@FunctionalInterface public interface TraceSink {
    void record(String message);
    default void recordElapsedNanos(long elapsedNanos) {}

}
