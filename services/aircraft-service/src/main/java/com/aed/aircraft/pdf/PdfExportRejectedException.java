package com.aed.aircraft.pdf;

/**
 * PDF 导出因线程池或内存水位被拒绝。消息可直接返回给调用方。
 * 高并发下拒绝是预期路径，不填充堆栈，避免额外分配。
 */
public class PdfExportRejectedException extends RuntimeException {

    public PdfExportRejectedException(String message) {
        super(message);
    }

    @Override
    public synchronized Throwable fillInStackTrace() {
        return this;
    }
}
