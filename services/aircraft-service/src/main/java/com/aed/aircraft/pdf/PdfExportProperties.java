package com.aed.aircraft.pdf;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 功能项 PDF 导出的并发与内存保护参数，对应配置前缀 {@code aircraft.pdf-export}。
 */
@ConfigurationProperties(prefix = "aircraft.pdf-export")
public class PdfExportProperties {

    /** 常驻线程数。与最大线程数相同，队列未满时也会按最大并发渲染。 */
    private int corePoolSize = 4;

    /** 最大线程数。PDF 渲染吃 CPU 和堆，不宜随请求数放大。 */
    private int maxPoolSize = 4;

    /** 等待队列长度。与最大线程数相加为同时受理的导出上限。 */
    private int queueCapacity = 8;

    /** 非核心线程空闲回收时间（秒）。 */
    private int keepAliveSeconds = 60;

    /**
     * 堆内存使用率达到该比例时拒绝新的导出。取值 (0, 1]，按
     * {@code (totalMemory - freeMemory) / maxMemory} 计算。
     */
    private double memoryUsageThreshold = 0.8;

    /** 单次导出异步写出的最长等待时间（秒），超时后容器中断本次下载。 */
    private int asyncTimeoutSeconds = 300;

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

    public int getKeepAliveSeconds() {
        return keepAliveSeconds;
    }

    public void setKeepAliveSeconds(int keepAliveSeconds) {
        this.keepAliveSeconds = keepAliveSeconds;
    }

    public double getMemoryUsageThreshold() {
        return memoryUsageThreshold;
    }

    public void setMemoryUsageThreshold(double memoryUsageThreshold) {
        this.memoryUsageThreshold = memoryUsageThreshold;
    }

    public int getAsyncTimeoutSeconds() {
        return asyncTimeoutSeconds;
    }

    public void setAsyncTimeoutSeconds(int asyncTimeoutSeconds) {
        this.asyncTimeoutSeconds = asyncTimeoutSeconds;
    }
}
