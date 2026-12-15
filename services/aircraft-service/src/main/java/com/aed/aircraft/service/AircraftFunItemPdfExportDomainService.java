package com.aed.aircraft.service;

import com.aed.aircraft.client.FileCleanupClient;
import com.aed.aircraft.dto.AircraftConstraintFileItem;
import com.aed.aircraft.dto.AircraftFunItemConstraintDetail;
import com.aed.aircraft.dto.AircraftFunItemPdfExportResult;
import com.aed.aircraft.entity.AircraftFunTestItemEntity;
import com.aed.aircraft.entity.AircraftFunTestPointEntity;
import com.aed.aircraft.entity.AircraftModelEntity;
import com.aed.aircraft.mapper.AircraftMapper;
import com.openhtmltopdf.extend.FSSupplier;
import com.openhtmltopdf.outputdevice.helper.BaseRendererBuilder.FontStyle;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 功能项 PDF 导出域服务：装配功能项/功能点/约束条件数据，渲染为 PDF 文档。
 * PDF 经 openhtmltopdf 由 HTML+CSS 渲染（内嵌阿里巴巴普惠体子集字体，输出字体按用到的字形子集化），
 * 渲染结果直接写入输出流，不落地为整份字节数组。
 * 约束条件图片经 base-service 文件预览接口取字节后以 data URI 内嵌；附件仅列清单不内嵌。
 */
@Service
public class AircraftFunItemPdfExportDomainService {

    private static final Logger log = LoggerFactory.getLogger(AircraftFunItemPdfExportDomainService.class);

    /** 页面内文字字体族（CSS 中引用）。 */
    private static final String FONT_FAMILY = "PuHuiTi";
    /** 随机编码字符集：字母数字，去除易混淆的 I/O/0/1。 */
    private static final String RANDOM_CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    /** 文件名非法字符（Windows 保留）。 */
    private static final Pattern ILLEGAL_FILENAME_CHARS = Pattern.compile("[\\\\/:*?\"<>|\\r\\n\\t]");
    /** 页面内容区可用宽度（px，96dpi，A4 减左右页边距后留白）。 */
    private static final int IMAGE_MAX_WIDTH_PX = 680;
    /** 图片最大显示高度（px），防止竖长图撑爆页面。 */
    private static final int IMAGE_MAX_HEIGHT_PX = 420;
    /** 文件名中机型型号/功能项名称的截断长度（字符），防止超出文件系统文件名上限。 */
    private static final int FILENAME_NAME_MAX_CHARS = 50;
    private static final DateTimeFormatter DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final AircraftFunTestItemDomainService funTestItemDomainService;
    private final AircraftFunTestPointDomainService funTestPointDomainService;
    private final AircraftTestItemDomainService testItemDomainService;
    private final AircraftFunItemConstraintDomainService constraintDomainService;
    private final AircraftMapper aircraftMapper;
    private final FileCleanupClient fileCleanupClient;
    private final SecureRandom secureRandom = new SecureRandom();

    public AircraftFunItemPdfExportDomainService(AircraftFunTestItemDomainService funTestItemDomainService,
                                                 AircraftFunTestPointDomainService funTestPointDomainService,
                                                 AircraftTestItemDomainService testItemDomainService,
                                                 AircraftFunItemConstraintDomainService constraintDomainService,
                                                 AircraftMapper aircraftMapper,
                                                 FileCleanupClient fileCleanupClient) {
        this.funTestItemDomainService = funTestItemDomainService;
        this.funTestPointDomainService = funTestPointDomainService;
        this.testItemDomainService = testItemDomainService;
        this.constraintDomainService = constraintDomainService;
        this.aircraftMapper = aircraftMapper;
        this.fileCleanupClient = fileCleanupClient;
    }

    /**
     * 导出单个功能项 PDF 文档：功能项表单属性、功能项约束条件（含图片/附件清单）、
     * 其下功能点表单属性与各功能点约束条件（含图片/附件清单）。
     *
     * @param funItemId 功能项 ID
     * @return 待渲染 HTML 与下载文件名；PDF 字节由 {@link #writePdf} 直接写入输出流
     * @throws IllegalArgumentException 功能项不存在时抛出
     */
    public AircraftFunItemPdfExportResult prepareFunItemPdf(String funItemId) {
        return prepareFunItemsPdf(List.of(funItemId));
    }

    /**
     * 准备批量导出：按传入顺序装配功能项（每个功能项从新页开始），重复 ID 去重，
     * 任一功能项不存在时整批失败。不在内存中生成 PDF 字节数组。
     *
     * @param funItemIds 功能项 ID 列表（一个或多个）
     * @return 待渲染 HTML 与下载文件名
     * @throws IllegalArgumentException ID 列表为空或存在不存在的功能项时抛出
     */
    public AircraftFunItemPdfExportResult prepareFunItemsPdf(List<String> funItemIds) {
        if (funItemIds == null || funItemIds.isEmpty()) {
            throw new IllegalArgumentException("请至少选择一个功能项");
        }
        List<FunItemExportData> items = new ArrayList<>();
        for (String funItemId : new LinkedHashSet<>(funItemIds)) {
            items.add(loadFunItemExportData(funItemId));
        }
        String docCode = randomCode(5);
        return new AircraftFunItemPdfExportResult(buildHtml(items, docCode), buildFilename(items, docCode),
                "fun-item-doc-" + docCode + ".pdf");
    }

    /**
     * 把已准备的 HTML 渲染为 PDF，直接写入调用方输出流（通常是 HTTP 响应流）。
     * 不关闭 {@code outputStream}，只刷出 16KB 缓冲。
     */
    public void writePdf(AircraftFunItemPdfExportResult prepared, OutputStream outputStream) {
        if (prepared == null || prepared.html() == null) {
            throw new IllegalArgumentException("PDF 导出内容为空");
        }
        renderPdf(prepared.html(), outputStream);
    }

    /**
     * 装载单个功能项的导出数据：功能项、机型/试验项名称、功能点、约束条件（含功能点约束条件）。
     */
    private FunItemExportData loadFunItemExportData(String funItemId) {
        AircraftFunTestItemEntity funItem;
        try {
            funItem = funTestItemDomainService.getFunTestItem(funItemId);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("功能项不存在: " + funItemId);
        }
        List<AircraftFunTestPointEntity> points =
                funTestPointDomainService.listFunTestPoints(funItemId, null, null, null);
        Map<String, List<AircraftFunItemConstraintDetail>> pointConstraints = new LinkedHashMap<>();
        for (AircraftFunTestPointEntity point : points) {
            pointConstraints.put(point.getId(),
                    constraintDomainService.listConstraints(point.getId(), "fun_point"));
        }
        return new FunItemExportData(
                funItem,
                resolveModelName(funItem.getModelId()),
                resolveTestItemName(funItem.getTestItemId()),
                points,
                constraintDomainService.listConstraints(funItemId, "fun_item"),
                pointConstraints);
    }

    /**
     * 组装下载文件名（统一约定，各段以 _ 分隔）：
     * 单功能项：{机型}_{功能项文档（功能项名称）}_{5位随机编码}.pdf
     * 多功能项：{机型}_{功能项文档（N项）}_{5位随机编码}.pdf（跨机型时各机型名以 _ 连接）
     * 机型型号/功能项名称含文件名非法字符时剔除，功能项名称超长截断；机型缺失以「未知机型」兜底。
     */
    private String buildFilename(List<FunItemExportData> items, String docCode) {
        String modelPart = distinctModels(items);
        String subject;
        if (items.size() > 1) {
            subject = "功能项文档（" + items.size() + "项）";
        } else {
            String name = sanitizeFilenamePart(items.get(0).funItem().getName(), FILENAME_NAME_MAX_CHARS);
            subject = "功能项文档（" + (name.isEmpty() ? "未命名" : name) + "）";
        }
        return modelPart + "_" + subject + "_" + docCode + ".pdf";
    }

    /**
     * 机型型号段：按出现顺序去重后以 _ 连接，全部缺失时兜底「未知机型」。
     */
    private String distinctModels(List<FunItemExportData> items) {
        LinkedHashSet<String> models = new LinkedHashSet<>();
        for (FunItemExportData item : items) {
            String model = sanitizeFilenamePart(item.modelName(), FILENAME_NAME_MAX_CHARS);
            if (!model.isEmpty()) {
                models.add(model);
            }
        }
        return models.isEmpty() ? "未知机型" : String.join("_", models);
    }

    /**
     * 文件名片段清洗：剔除非法字符、按字符数截断（超长追加省略号），空值返回空串。
     */
    private String sanitizeFilenamePart(String raw, int maxChars) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String cleaned = ILLEGAL_FILENAME_CHARS.matcher(raw).replaceAll("").trim();
        if (cleaned.isEmpty()) {
            return "";
        }
        if (cleaned.codePointCount(0, cleaned.length()) > maxChars) {
            int end = cleaned.offsetByCodePoints(0, maxChars);
            return cleaned.substring(0, end) + "…";
        }
        return cleaned;
    }

    /**
     * 生成 5 位随机编码。
     */
    private String randomCode(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(RANDOM_CODE_CHARS.charAt(secureRandom.nextInt(RANDOM_CODE_CHARS.length())));
        }
        return sb.toString();
    }

    /**
     * 按 modelId 解析机型型号，机型缺失时返回 null。
     */
    private String resolveModelName(String modelId) {
        if (modelId == null || modelId.isBlank()) {
            return null;
        }
        AircraftModelEntity model = aircraftMapper.selectById(modelId);
        return model == null ? null : model.getName();
    }

    /**
     * 按 testItemId 解析试验项名称，缺失时返回 null（导出不因此中断）。
     */
    private String resolveTestItemName(String testItemId) {
        if (testItemId == null || testItemId.isBlank()) {
            return null;
        }
        try {
            return testItemDomainService.getTestItem(testItemId).getName();
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    /**
     * 渲染 HTML 为 PDF 并写入输出流。缓冲只保留 16KB，避免再复制整份文件。
     * 客户端断开导致的 IO 异常原样抛出，其余失败包装为生成失败。
     */
    private void renderPdf(String html, OutputStream outputStream) {
        BufferedOutputStream buffered = new BufferedOutputStream(outputStream, 16 * 1024);
        try {
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.useFont(fontSupplier("fonts/PuHuiTi-Regular.ttf"), FONT_FAMILY, 400, FontStyle.NORMAL, true);
            builder.useFont(fontSupplier("fonts/PuHuiTi-Bold.ttf"), FONT_FAMILY, 700, FontStyle.NORMAL, true);
            builder.withHtmlContent(html, null);
            builder.toStream(buffered);
            builder.run();
            buffered.flush();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        } catch (RuntimeException ex) {
            throw new IllegalStateException("PDF 生成失败: " + ex.getMessage(), ex);
        }
    }

    /**
     * 从 classpath 读取字体资源的供应器（每次调用打开新流）。
     */
    private static FSSupplier<InputStream> fontSupplier(String resourcePath) {
        return () -> {
            InputStream in = AircraftFunItemPdfExportDomainService.class.getClassLoader()
                    .getResourceAsStream(resourcePath);
            if (in == null) {
                throw new IllegalStateException("字体资源缺失: " + resourcePath);
            }
            return in;
        };
    }

    /**
     * 组装导出 HTML：多个功能项顺序排列，每个功能项为独立区块（第 2 个起从新页开始）。
     */
    private String buildHtml(List<FunItemExportData> items, String docCode) {
        StringBuilder html = new StringBuilder(16 * 1024);
        html.append("<!DOCTYPE html><html><head><meta charset=\"utf-8\"/><style>").append(css()).append("</style></head><body>");
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) {
                html.append("<div class=\"item-split\"></div>");
            }
            appendItem(html, items.get(i), i + 1, items.size(), docCode);
        }
        html.append("</body></html>");
        return html.toString();
    }

    /**
     * 单个功能项区块：封面信息 + 功能项信息 + 功能项约束条件 + 各功能点信息与约束条件。
     */
    private void appendItem(StringBuilder html, FunItemExportData data, int index, int total, String docCode) {
        AircraftFunTestItemEntity funItem = data.funItem();
        appendCover(html, data.modelName(), funItem, data.testItemName(), docCode, index, total);
        // 1. 功能项信息
        appendSectionTitle(html, "1. 功能项信息");
        html.append("<table class=\"info\">");
        appendInfoRow(html, "功能项编号", funItem.getCode(), "功能项名称", funItem.getName());
        appendInfoRow(html, "试验类型", funItem.getTestType(), "试验模式", funItem.getTestModel());
        appendInfoRow(html, "实施单位", funItem.getDistributionUnit(), "试验环境", funItem.getTestEnvironment());
        appendInfoRow(html, "试验时长", funItem.getTestDuration(), "试验资源", funItem.getExperimentalResources());
        appendInfoRow(html, "人员要求", funItem.getPersonnelRequirements(), "前置条件", funItem.getPreconditions());
        appendInfoRow(html, "有效性", funItem.getValidity(), "密级", funItem.getSecretLevel());
        appendInfoRow(html, "版本", funItem.getVersion(), "发布状态", releaseStateText(funItem.getReleaseState()));
        appendInfoRow(html, "创建时间", formatTime(funItem.getCreatedAt()), "发布时间", formatTime(funItem.getReleasedAt()));
        appendInfoRowWide(html, "安全注意事项", funItem.getSafetyPrecautions());
        appendInfoRowWide(html, "功能项描述", funItem.getDescription());
        html.append("</table>");
        // 2. 功能项约束条件
        appendSectionTitle(html, "2. 功能项约束条件");
        appendConstraints(html, data.itemConstraints());
        // 3. 功能点信息与约束条件
        appendSectionTitle(html, "3. 功能点信息");
        if (data.points().isEmpty()) {
            html.append("<p class=\"empty-hint\">该功能项下暂无功能点</p>");
        } else {
            int pointIndex = 1;
            for (AircraftFunTestPointEntity point : data.points()) {
                appendPointBlock(html, pointIndex++, point,
                        data.pointConstraints().getOrDefault(point.getId(), List.of()));
            }
        }
    }

    /**
     * 封面：文档标题、功能项名称与文档元信息；批量导出时追加导出序号。
     */
    private void appendCover(StringBuilder html, String modelName, AircraftFunTestItemEntity funItem,
                             String testItemName, String docCode, int index, int total) {
        html.append("<div class=\"cover\">")
                .append("<div class=\"cover-kicker\">功能项文档</div>")
                .append("<h1>").append(escape(funItem.getName())).append("</h1>")
                .append("<div class=\"cover-meta\">");
        if (total > 1) {
            appendMetaItem(html, "导出序号", index + " / " + total);
        }
        appendMetaItem(html, "机型型号", modelName);
        appendMetaItem(html, "所属试验项", testItemName);
        appendMetaItem(html, "文档编号", docCode);
        appendMetaItem(html, "导出时间", LocalDateTime.now().format(DATE_TIME_FORMAT));
        html.append("</div></div>");
    }

    private void appendMetaItem(StringBuilder html, String label, String value) {
        html.append("<span class=\"meta-item\">").append(label).append("：")
                .append(escape(blankToDash(value))).append("</span>");
    }

    /**
     * 单个功能点块：功能点表单属性 + 其约束条件。
     */
    private void appendPointBlock(StringBuilder html, int index, AircraftFunTestPointEntity point,
                                  List<AircraftFunItemConstraintDetail> constraints) {
        html.append("<div class=\"point-block\">")
                .append("<div class=\"point-title\">功能点 ").append(index).append("：")
                .append(escape(point.getName())).append("</div>");
        html.append("<table class=\"info\">");
        appendInfoRow(html, "功能点编号", point.getCode(), "功能点名称", point.getName());
        appendInfoRowWide(html, "试验目标", point.getTarget());
        appendInfoRowWide(html, "试验内容", point.getContent());
        appendInfoRow(html, "备注", point.getNote(), "绑定有效性", point.getBindValid());
        appendInfoRow(html, "顺序", point.getSequences(), "有效性", point.getValidity());
        appendInfoRow(html, "密级", point.getSecretLevel(), "发布状态", releaseStateText(point.getReleaseState()));
        appendInfoRow(html, "版本", point.getVersion(), "创建时间", formatTime(point.getCreatedAt()));
        appendInfoRowWide(html, "描述", point.getDescription());
        html.append("</table>");
        appendConstraints(html, constraints);
        html.append("</div>");
    }

    /**
     * 约束条件列表：无数据时输出占位提示，否则逐条输出约束条件块。
     */
    private void appendConstraints(StringBuilder html, List<AircraftFunItemConstraintDetail> constraints) {
        if (constraints.isEmpty()) {
            html.append("<p class=\"empty-hint\">暂无约束条件</p>");
            return;
        }
        for (AircraftFunItemConstraintDetail constraint : constraints) {
            html.append("<div class=\"constraint\">")
                    .append("<div class=\"constraint-title\">约束条件 ")
                    .append(constraint.getSortNo() == null ? "-" : constraint.getSortNo())
                    .append("</div>");
            html.append("<table class=\"info\">");
            appendInfoRow(html, "图名", constraint.getPictureName(), "编号", constraint.getPictureCode());
            appendInfoRowWide(html, "重要程度", constraint.getImportantDegree());
            appendInfoRowWide(html, "试验要求描述", constraint.getDeclaration());
            appendInfoRowWide(html, "约束条件", constraint.getConditionText());
            html.append("</table>");
            appendConstraintImages(html, constraint);
            appendConstraintAttachments(html, constraint);
            html.append("</div>");
        }
    }

    /**
     * 约束条件图片：经 base-service 取字节内嵌；单张失败仅告警并输出占位。
     */
    private void appendConstraintImages(StringBuilder html, AircraftFunItemConstraintDetail constraint) {
        List<AircraftConstraintFileItem> images = constraint.getImages();
        if (images == null || images.isEmpty()) {
            return;
        }
        for (AircraftConstraintFileItem image : images) {
            html.append("<div class=\"img-box\">");
            // webp 无法被 PDFBox 解码，跳过内嵌避免整份文档渲染失败
            if ("image/webp".equals(imageMimeType(image.getOriginalName()))) {
                html.append("<div class=\"img-failed\">图片格式 webp 暂不支持内嵌，请在系统中查看原图：")
                        .append(escape(blankToDash(image.getOriginalName()))).append("</div>");
                html.append("</div>");
                continue;
            }
            try {
                byte[] bytes = fileCleanupClient.fetchFileBytes(image.getFileId());
                int[] size = imageSize(bytes);
                html.append("<img src=\"data:").append(imageMimeType(image.getOriginalName()))
                        .append(";base64,").append(Base64.getEncoder().encodeToString(bytes)).append("\"");
                if (size != null && size[0] > 0 && size[1] > 0) {
                    double scale = Math.min(1.0,
                            Math.min((double) IMAGE_MAX_WIDTH_PX / size[0], (double) IMAGE_MAX_HEIGHT_PX / size[1]));
                    html.append(" width=\"").append(Math.max(1, (int) Math.round(size[0] * scale)))
                            .append("\" height=\"").append(Math.max(1, (int) Math.round(size[1] * scale))).append("\"");
                } else {
                    html.append(" width=\"100%\"");
                }
                html.append("/>");
            } catch (Exception ex) {
                log.warn("导出图片加载失败, fileId={}, name={}, cause={}",
                        image.getFileId(), image.getOriginalName(), ex.getMessage());
                html.append("<div class=\"img-failed\">图片加载失败：")
                        .append(escape(blankToDash(image.getOriginalName()))).append("</div>");
            }
            html.append("</div>");
        }
    }

    /**
     * 约束条件附件清单（仅列文件名，不内嵌文件内容）。
     */
    private void appendConstraintAttachments(StringBuilder html, AircraftFunItemConstraintDetail constraint) {
        List<AircraftConstraintFileItem> attachments = constraint.getAttachments();
        if (attachments == null || attachments.isEmpty()) {
            return;
        }
        html.append("<table class=\"attach\"><tr><th style=\"width:50px\">序号</th><th>附件名称</th></tr>");
        int index = 1;
        for (AircraftConstraintFileItem attachment : attachments) {
            html.append("<tr><td>").append(index++).append("</td><td>")
                    .append(escape(blankToDash(attachment.getOriginalName()))).append("</td></tr>");
        }
        html.append("</table>");
    }

    /**
     * 信息表行（两列布局：标签-值-标签-值）。
     */
    private void appendInfoRow(StringBuilder html, String label1, String value1, String label2, String value2) {
        html.append("<tr><td class=\"label\">").append(label1).append("</td><td class=\"value\">")
                .append(value(value1)).append("</td><td class=\"label\">").append(label2)
                .append("</td><td class=\"value\">").append(value(value2)).append("</td></tr>");
    }

    /**
     * 信息表行（整行：标签 + 值横跨三列，用于长文本字段）。
     */
    private void appendInfoRowWide(StringBuilder html, String label, String value) {
        html.append("<tr><td class=\"label\">").append(label).append("</td><td class=\"value\" colspan=\"3\">")
                .append(value(value)).append("</td></tr>");
    }

    /**
     * 段落标题（蓝色色条）。
     */
    private void appendSectionTitle(StringBuilder html, String title) {
        html.append("<div class=\"section-title\">").append(title).append("</div>");
    }

    /**
     * 单元格取值：空值显示灰色占位符。
     */
    private String value(String raw) {
        if (raw == null || raw.isBlank()) {
            return "<span class=\"empty\">—</span>";
        }
        return escape(raw);
    }

    private String blankToDash(String raw) {
        return raw == null || raw.isBlank() ? "—" : raw;
    }

    /**
     * 发布状态展示文案。
     */
    private String releaseStateText(String releaseState) {
        if (releaseState == null || releaseState.isBlank()) {
            return null;
        }
        return switch (releaseState) {
            case "draft" -> "草稿";
            case "released" -> "已发布";
            default -> releaseState;
        };
    }

    private String formatTime(LocalDateTime time) {
        return time == null ? null : time.format(DATE_TIME_FORMAT);
    }

    /**
     * 读取图片像素尺寸（仅解析头部，不整体解码）。
     */
    private int[] imageSize(byte[] bytes) {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (readers.hasNext()) {
                ImageReader reader = readers.next();
                try {
                    reader.setInput(input, true, true);
                    return new int[]{reader.getWidth(0), reader.getHeight(0)};
                } finally {
                    reader.dispose();
                }
            }
        } catch (IOException ignored) {
            // 尺寸解析失败由调用方按未知尺寸兜底
        }
        return null;
    }

    /**
     * 按扩展名推断图片 MIME，未知时兜底 png。
     */
    private String imageMimeType(String fileName) {
        String ext = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        if (ext.endsWith(".jpg") || ext.endsWith(".jpeg")) {
            return "image/jpeg";
        }
        if (ext.endsWith(".gif")) {
            return "image/gif";
        }
        if (ext.endsWith(".bmp")) {
            return "image/bmp";
        }
        if (ext.endsWith(".webp")) {
            return "image/webp";
        }
        return "image/png";
    }

    /**
     * HTML 转义，防止数据内容破坏文档结构；换行转为 br 保留多行文本排版（\r\n 与 \n 归一）。
     */
    private String escape(String raw) {
        if (raw == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(raw.length() + 16);
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            switch (c) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                case '\'' -> sb.append("&#39;");
                case '\r' -> {
                    // 忽略，随后的 \n 统一转为 br
                }
                case '\n' -> sb.append("<br/>");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }

    /**
     * 导出文档样式：A4 页面、页脚页码、封面与各信息块样式。
     */
    private String css() {
        return """
                @page {
                  size: A4;
                  margin: 46px 44px 54px 44px;
                  @bottom-left {
                    content: "航空试验设计平台";
                    font-family: 'PuHuiTi';
                    font-size: 8pt;
                    color: #9AA7B6;
                  }
                  @bottom-center {
                    content: "第 " counter(page) " 页 / 共 " counter(pages) " 页";
                    font-family: 'PuHuiTi';
                    font-size: 8pt;
                    color: #9AA7B6;
                  }
                  @bottom-right {
                    content: "功能项文档";
                    font-family: 'PuHuiTi';
                    font-size: 8pt;
                    color: #9AA7B6;
                  }
                }
                body {
                  font-family: 'PuHuiTi';
                  font-size: 9.5pt;
                  color: #24303E;
                  line-height: 1.55;
                }
                .cover {
                  text-align: center;
                  padding: 10px 0 14px 0;
                  border-bottom: 2px solid #1E4E8C;
                  margin-bottom: 10px;
                }
                .cover-kicker {
                  font-size: 10pt;
                  letter-spacing: 6px;
                  color: #7C8BA0;
                  margin-bottom: 6px;
                }
                h1 {
                  font-size: 21pt;
                  font-weight: bold;
                  color: #16395F;
                  margin: 0 0 10px 0;
                  letter-spacing: 1px;
                }
                .cover-meta {
                  font-size: 9pt;
                  color: #51617A;
                }
                .meta-item {
                  margin: 0 10px;
                }
                .section-title {
                  background-color: #1E4E8C;
                  color: #FFFFFF;
                  font-size: 11.5pt;
                  font-weight: bold;
                  padding: 5px 12px;
                  margin: 16px 0 8px 0;
                  page-break-after: avoid;
                }
                table.info {
                  width: 100%;
                  border-collapse: collapse;
                  table-layout: fixed;
                }
                td.label {
                  width: 86px;
                  background-color: #EAF1F9;
                  color: #33506E;
                  font-weight: bold;
                  font-size: 9pt;
                  border: 0.6pt solid #C9D8EA;
                  padding: 4px 8px;
                  vertical-align: top;
                }
                td.value {
                  border: 0.6pt solid #D8E2EE;
                  padding: 4px 8px;
                  vertical-align: top;
                  word-wrap: break-word;
                }
                .empty {
                  color: #AEB9C7;
                }
                .empty-hint {
                  color: #8A97A8;
                  font-size: 9pt;
                  padding: 6px 4px;
                }
                .constraint {
                  border: 0.8pt solid #C9D8EA;
                  border-left: 2.5pt solid #2F6DB5;
                  padding: 6px 10px 8px 10px;
                  margin: 10px 0;
                  page-break-inside: avoid;
                }
                .constraint-title {
                  font-weight: bold;
                  font-size: 10pt;
                  color: #1E4E8C;
                  margin: 2px 0 6px 0;
                }
                .img-box {
                  text-align: center;
                  margin: 8px 0;
                  page-break-inside: avoid;
                }
                .img-box img {
                  border: 0.6pt solid #D8E2EE;
                  padding: 3px;
                  background-color: #FBFCFE;
                }
                .img-failed {
                  display: inline-block;
                  color: #B0473E;
                  font-size: 9pt;
                  border: 0.6pt dashed #D9A6A0;
                  background-color: #FBF1F0;
                  padding: 10px 18px;
                }
                table.attach {
                  border-collapse: collapse;
                  margin: 8px 0 2px 0;
                  width: 100%;
                }
                table.attach th, table.attach td {
                  border: 0.6pt solid #D8E2EE;
                  padding: 3px 8px;
                  font-size: 9pt;
                }
                table.attach th {
                  background-color: #EAF1F9;
                  color: #33506E;
                  font-weight: bold;
                }
                .point-block {
                  margin: 12px 0;
                  page-break-inside: avoid;
                }
                .point-title {
                  font-weight: bold;
                  font-size: 10.5pt;
                  color: #16395F;
                  border-left: 3pt solid #2F6DB5;
                  padding-left: 8px;
                  margin: 0 0 6px 0;
                  page-break-after: avoid;
                }
                .item-split {
                  page-break-before: always;
                }
                """;
    }

    /**
     * 单个功能项的导出装配数据。
     */
    private record FunItemExportData(AircraftFunTestItemEntity funItem, String modelName, String testItemName,
                                     List<AircraftFunTestPointEntity> points,
                                     List<AircraftFunItemConstraintDetail> itemConstraints,
                                     Map<String, List<AircraftFunItemConstraintDetail>> pointConstraints) {
    }
}
