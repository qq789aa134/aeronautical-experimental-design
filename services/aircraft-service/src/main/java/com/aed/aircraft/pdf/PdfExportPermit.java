package com.aed.aircraft.pdf;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 一次 PDF 导出占用的并发许可。
 * 未交给线程池时由请求线程释放；交给线程池后由工作线程在渲染结束时释放。
 */
public class PdfExportPermit {

    private final PdfExportConcurrencyLimiter limiter;
    private final AtomicBoolean released = new AtomicBoolean(false);
    private final AtomicBoolean handedToPool = new AtomicBoolean(false);

    PdfExportPermit(PdfExportConcurrencyLimiter limiter) {
        this.limiter = limiter;
    }

    /**
     * 标记许可已由线程池任务负责释放。
     */
    void markHandedToPool() {
        handedToPool.set(true);
    }

    /**
     * 提交线程池失败时收回标记，改由请求线程释放。
     */
    void clearHandedToPool() {
        handedToPool.set(false);
    }

    /**
     * 请求结束时的兜底释放：任务已进线程池则不释放，避免工作线程仍在渲染时把槽位让出去。
     */
    public void releaseIfNotHandedToPool() {
        if (!handedToPool.get()) {
            release();
        }
    }

    /**
     * 释放许可。重复调用只生效一次。
     */
    public void release() {
        if (released.compareAndSet(false, true)) {
            limiter.releasePermit();
        }
    }
}
