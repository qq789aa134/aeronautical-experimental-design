package com.aed.aircraft.dto;

/**
 * 功能项 PDF 导出准备结果：待渲染 HTML 与下载文件名。
 * PDF 由渲染器直接写入响应输出流，不把整份文件字节留在堆上。
 *
 * @param html             待渲染 HTML（含已内嵌的图片 data URI）
 * @param filename         下载文件名（中文展示名，如 {@code 苍穹-10_功能项文档（前机身承压功能验证）_SJDCR.pdf}）
 * @param fallbackFilename ASCII 兜底文件名（如 {@code fun-item-doc-SJDCR.pdf}），
 *                         用于 Content-Disposition 的 filename 参数，供不支持 RFC 5987 的客户端使用
 */
public record AircraftFunItemPdfExportResult(String html, String filename, String fallbackFilename) {
}
