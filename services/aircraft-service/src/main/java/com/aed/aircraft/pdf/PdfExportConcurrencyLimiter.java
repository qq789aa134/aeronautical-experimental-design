package com.aed.aircraft.pdf;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 功能项 PDF 导出的并发闸门。
 * <p>
 * 线程池只跑 PDF 渲染。写出响应的容器异步线程不能复用这个池，否则在写出回调里再提交任务并等待，会把池占满后自己死锁。
 * 信号量容量等于最大线程数加队列容量，请求在进入渲染前先占槽；池或堆内存超过阈值时直接拒绝并说明原因。
 */
@Component
@EnableConfigurationProperties(PdfExportProperties.class)
public class PdfExportConcurrencyLimiter {

    private static final Logger log = LoggerFactory.getLogger(PdfExportConcurrencyLimiter.class);
    private static final int MAX_ADMISSION = 256;

    private final ThreadPoolExecutor executor;
    private final Semaphore permits;
    private final int queueCapacity;
    private final double memoryUsageThreshold;
    private final long asyncTimeoutMillis;

    public PdfExportConcurrencyLimiter(PdfExportProperties properties) {
        validate(properties);
        this.queueCapacity = properties.getQueueCapacity();
        this.memoryUsageThreshold = properties.getMemoryUsageThreshold();
        this.asyncTimeoutMillis = properties.getAsyncTimeoutSeconds() * 1000L;
        this.executor = new ThreadPoolExecutor(
                properties.getCorePoolSize(),
                properties.getMaxPoolSize(),
                properties.getKeepAliveSeconds(),
                TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(properties.getQueueCapacity()),
                new PdfExportThreadFactory(),
                new ThreadPoolExecutor.AbortPolicy());
        this.permits = new Semaphore(properties.getMaxPoolSize() + properties.getQueueCapacity(), true);
    }

    /**
     * 数据装载之后、开始渲染之前再查一次内存。超限时抛出 {@link PdfExportRejectedException}。
     */
    public void ensureMemoryAvailable() {
        String memoryMessage = memoryRejectionMessage();
        if (memoryMessage != null) {
            log.warn("拒绝 PDF 导出：{}", memoryMessage);
            throw new PdfExportRejectedException(memoryMessage);
        }
    }

    /**
     * 占用一个导出槽位。内存过高或槽位已满时抛出 {@link PdfExportRejectedException}，消息可直接返回调用方。
     */
    public PdfExportPermit acquire() {
        String memoryMessage = memoryRejectionMessage();
        if (memoryMessage != null) {
            log.warn("拒绝 PDF 导出：{}", memoryMessage);
            throw new PdfExportRejectedException(memoryMessage);
        }
        if (!permits.tryAcquire()) {
            String message = poolRejectionMessage();
            log.warn("拒绝 PDF 导出：{}", message);
            throw new PdfExportRejectedException(message);
        }
        memoryMessage = memoryRejectionMessage();
        if (memoryMessage != null) {
            permits.release();
            log.warn("拒绝 PDF 导出：{}", memoryMessage);
            throw new PdfExportRejectedException(memoryMessage);
        }
        return new PdfExportPermit(this);
    }

    /**
     * 把渲染任务提交到导出线程池，并在当前线程等待它写完。
     * 调用方必须已经持有 {@code permit}。任务结束（含失败）时由工作线程释放许可；提交被拒绝时由本方法释放。
     */
    public void writeOnPool(PdfExportPermit permit, Runnable task) throws IOException {
        permit.markHandedToPool();
        Future<?> future;
        try {
            future = executor.submit(() -> {
                try {
                    String rejection = memoryRejectionMessage();
                    if (rejection != null) {
                        log.warn("PDF 导出开始前内存超限，中止本次生成：{}", rejection);
                        throw new IllegalStateException(rejection);
                    }
                    task.run();
                } finally {
                    permit.release();
                }
            });
        } catch (RejectedExecutionException ex) {
            permit.clearHandedToPool();
            permit.release();
            throw new IOException("当前 PDF 导出任务过多，线程池已满，请稍后重试", ex);
        }
        try {
            future.get();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IOException("PDF 导出被中断", ex);
        } catch (ExecutionException ex) {
            Throwable cause = ex.getCause() == null ? ex : ex.getCause();
            if (cause instanceof UncheckedIOException unchecked && unchecked.getCause() != null) {
                throw unchecked.getCause();
            }
            if (cause instanceof IOException io) {
                throw io;
            }
            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }
            if (cause instanceof Error error) {
                throw error;
            }
            throw new IllegalStateException("PDF 生成失败", cause);
        }
    }

    /**
     * 单次导出允许的异步等待时间（毫秒）。
     */
    public long asyncTimeoutMillis() {
        return asyncTimeoutMillis;
    }

    void releasePermit() {
        permits.release();
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(15, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException ex) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private String memoryRejectionMessage() {
        Runtime runtime = Runtime.getRuntime();
        long max = runtime.maxMemory();
        if (max <= 0) {
            return null;
        }
        long used = runtime.totalMemory() - runtime.freeMemory();
        double ratio = (double) used / (double) max;
        if (ratio < memoryUsageThreshold) {
            return null;
        }
        return "当前服务内存占用过高（已用 " + percent(ratio)
                + "%，暂停阈值 " + percent(memoryUsageThreshold)
                + "%），已暂停 PDF 导出，请稍后重试";
    }

    private String poolRejectionMessage() {
        return "当前 PDF 导出任务过多，线程池繁忙（执行中 "
                + executor.getActiveCount() + "/" + executor.getMaximumPoolSize()
                + "，排队 " + executor.getQueue().size() + "/" + queueCapacity
                + "，同时受理上限 " + (executor.getMaximumPoolSize() + queueCapacity)
                + "），请稍后重试";
    }

    private static int percent(double ratio) {
        return (int) Math.round(ratio * 100);
    }

    private static void validate(PdfExportProperties properties) {
        int core = properties.getCorePoolSize();
        int max = properties.getMaxPoolSize();
        int queue = properties.getQueueCapacity();
        if (core < 1 || max < core || queue < 1 || max + queue > MAX_ADMISSION) {
            throw new IllegalArgumentException(
                    "aircraft.pdf-export 线程池配置不合法：corePoolSize、maxPoolSize、queueCapacity 须为正，"
                            + "maxPoolSize 不小于 corePoolSize，且 maxPoolSize + queueCapacity 不超过 " + MAX_ADMISSION);
        }
        if (properties.getKeepAliveSeconds() < 0 || properties.getAsyncTimeoutSeconds() < 1) {
            throw new IllegalArgumentException("aircraft.pdf-export 时间配置不合法");
        }
        double threshold = properties.getMemoryUsageThreshold();
        if (threshold <= 0 || threshold > 1) {
            throw new IllegalArgumentException("aircraft.pdf-export.memory-usage-threshold 须在 (0, 1] 内");
        }
    }

    private static final class PdfExportThreadFactory implements ThreadFactory {
        private final AtomicInteger sequence = new AtomicInteger(1);

        @Override
        public Thread newThread(Runnable runnable) {
            Thread thread = new Thread(runnable, "pdf-export-" + sequence.getAndIncrement());
            thread.setDaemon(false);
            return thread;
        }
    }
}
