package com.example.executorlab.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Tunable ThreadPoolExecutor settings. Keep them small locally so queueing and rejection are visible.
 */
@ConfigurationProperties(prefix = "app.executor")
public class ExecutorPoolProperties {

    private int corePoolSize = 2;
    private int maxPoolSize = 3;
    private int queueCapacity = 2;
    private long keepAliveSeconds = 60;
    private String threadNamePrefix = "downstream-pool-";
    /** ABORT | CALLER_RUNS | DISCARD | DISCARD_OLDEST */
    private String rejectionPolicy = "ABORT";
    private long shutdownAwaitSeconds = 10;

    public int getCorePoolSize() {
        return corePoolSize;
    }

    public void setCorePoolSize(int corePoolSize) {
        this.corePoolSize = corePoolSize;
    }

    public int getMaxPoolSize() {
        return maxPoolSize;
    }

    public void setMaxPoolSize(int maxPoolSize) {
        this.maxPoolSize = maxPoolSize;
    }

    public int getQueueCapacity() {
        return queueCapacity;
    }

    public void setQueueCapacity(int queueCapacity) {
        this.queueCapacity = queueCapacity;
    }

    public long getKeepAliveSeconds() {
        return keepAliveSeconds;
    }

    public void setKeepAliveSeconds(long keepAliveSeconds) {
        this.keepAliveSeconds = keepAliveSeconds;
    }

    public String getThreadNamePrefix() {
        return threadNamePrefix;
    }

    public void setThreadNamePrefix(String threadNamePrefix) {
        this.threadNamePrefix = threadNamePrefix;
    }

    public String getRejectionPolicy() {
        return rejectionPolicy;
    }

    public void setRejectionPolicy(String rejectionPolicy) {
        this.rejectionPolicy = rejectionPolicy;
    }

    public long getShutdownAwaitSeconds() {
        return shutdownAwaitSeconds;
    }

    public void setShutdownAwaitSeconds(long shutdownAwaitSeconds) {
        this.shutdownAwaitSeconds = shutdownAwaitSeconds;
    }
}
