package com.tomirapaccioni.botplatform.audit.infrastructure.export;

import com.tomirapaccioni.botplatform.audit.application.dto.AuditEventResponseDTO;
import com.tomirapaccioni.botplatform.audit.application.dto.ExportResultDTO;
import com.tomirapaccioni.botplatform.audit.application.port.AuditExportRenderer;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Implementación técnica de exportación (CSV, PDF, Excel).
 * Responsabilidad: infrastructure — uso de PDFBox, POI y formato de archivos.
 */
@Slf4j
@Component
public class AuditExportRendererAdapter implements AuditExportRenderer {

    private static final DateTimeFormatter FILENAME_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter CELL_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.of("UTC"));

    @Override
    public ExportResultDTO render(List<AuditEventResponseDTO> events, String format) {
        String normalized = format != null ? format.toLowerCase().trim() : "";
        return switch (normalized) {
            case "csv" -> new ExportResultDTO(
                    exportCsv(events),
                    "text/csv; charset=UTF-8",
                    "audit_export_" + LocalDate.now().format(FILENAME_DATE) + ".csv");
            case "pdf" -> new ExportResultDTO(
                    exportPdf(events),
                    "application/pdf",
                    "audit_export_" + LocalDate.now().format(FILENAME_DATE) + ".pdf");
            case "xlsx", "excel" -> new ExportResultDTO(
                    exportExcel(events),
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    "audit_export_" + LocalDate.now().format(FILENAME_DATE) + ".xlsx");
            default -> throw new IllegalArgumentException("Formato no válido. Use: csv, pdf o xlsx");
        };
    }

    private static String formatInstant(Instant i) {
        return i == null ? "" : CELL_DATE.format(i);
    }

    private static String escapeCsv(String s) {
        if (s == null) return "";
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    private byte[] exportCsv(List<AuditEventResponseDTO> events) {
        StringBuilder sb = new StringBuilder();
        sb.append("id,userId,action,resourceType,resourceId,metadata,ip,createdAt\r\n");
        for (AuditEventResponseDTO e : events) {
            sb.append(e.getId()).append(",")
                    .append(e.getUserId()).append(",")
                    .append(escapeCsv(e.getAction() != null ? e.getAction().name() : "")).append(",")
                    .append(escapeCsv(e.getResourceType())).append(",")
                    .append(escapeCsv(e.getResourceId())).append(",")
                    .append(escapeCsv(e.getMetadata())).append(",")
                    .append(escapeCsv(e.getIp())).append(",")
                    .append(formatInstant(e.getCreatedAt())).append("\r\n");
        }
        byte[] utf8 = sb.toString().getBytes(StandardCharsets.UTF_8);
        byte[] withBom = new byte[utf8.length + 3];
        withBom[0] = (byte) 0xEF;
        withBom[1] = (byte) 0xBB;
        withBom[2] = (byte) 0xBF;
        System.arraycopy(utf8, 0, withBom, 3, utf8.length);
        return withBom;
    }

    private byte[] exportPdf(List<AuditEventResponseDTO> events) {
        try (PDDocument doc = new PDDocument()) {
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDType1Font fontBold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            float fontSize = 8;
            float margin = 40;
            float pageHeight = 842;
            float y = pageHeight - margin;
            float rowHeight = 14;
            float[] colWidths = { 35, 45, 75, 70, 90, 120, 80, 115 };

            PDPage page = new PDPage();
            doc.addPage(page);
            PDPageContentStream cs = new PDPageContentStream(doc, page);
            cs.setFont(fontBold, fontSize);
            drawRow(cs, fontBold, fontSize, margin, y, colWidths,
                    "Id", "UserId", "Action", "ResourceType", "ResourceId", "Metadata", "IP", "CreatedAt");
            y -= rowHeight;
            cs.setFont(font, fontSize);
            for (AuditEventResponseDTO e : events) {
                if (y < margin + rowHeight) {
                    cs.close();
                    page = new PDPage();
                    doc.addPage(page);
                    cs = new PDPageContentStream(doc, page);
                    y = pageHeight - margin;
                    cs.setFont(fontBold, fontSize);
                    drawRow(cs, fontBold, fontSize, margin, y, colWidths,
                            "Id", "UserId", "Action", "ResourceType", "ResourceId", "Metadata", "IP", "CreatedAt");
                    y -= rowHeight;
                    cs.setFont(font, fontSize);
                }
                String meta = e.getMetadata();
                if (meta != null && meta.length() > 30) meta = meta.substring(0, 27) + "...";
                drawRow(cs, font, fontSize, margin, y, colWidths,
                        String.valueOf(e.getId()),
                        String.valueOf(e.getUserId()),
                        e.getAction() != null ? e.getAction().name() : "",
                        str(e.getResourceType()),
                        str(e.getResourceId()),
                        str(meta),
                        str(e.getIp()),
                        formatInstant(e.getCreatedAt()));
                y -= rowHeight;
            }
            cs.close();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        } catch (Exception e) {
            log.error("Error generating audit PDF", e);
            throw new RuntimeException("Error generating PDF", e);
        }
    }

    private void drawRow(PDPageContentStream cs, PDType1Font font, float fontSize, float margin, float y, float[] colWidths,
                         String c1, String c2, String c3, String c4, String c5, String c6, String c7, String c8) throws Exception {
        float x = margin;
        String[] cells = { c1, c2, c3, c4, c5, c6, c7, c8 };
        for (int i = 0; i < cells.length; i++) {
            String cell = cells[i];
            if (cell != null && cell.length() > 25) cell = cell.substring(0, 22) + "...";
            cs.beginText();
            cs.setFont(font, fontSize);
            cs.newLineAtOffset(x, y);
            cs.showText(cell != null ? cell : "");
            cs.endText();
            x += colWidths[i];
        }
    }

    private static String str(String s) {
        return s != null ? s : "";
    }

    private byte[] exportExcel(List<AuditEventResponseDTO> events) {
        try (Workbook wb = new XSSFWorkbook()) {
            Sheet sheet = wb.createSheet("Auditoría");
            CellStyle headerStyle = wb.createCellStyle();
            Font headerFont = wb.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);

            String[] headers = { "Id", "UserId", "Action", "ResourceType", "ResourceId", "Metadata", "IP", "CreatedAt" };
            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                Cell c = headerRow.createCell(i);
                c.setCellValue(headers[i]);
                c.setCellStyle(headerStyle);
            }
            int rowNum = 1;
            for (AuditEventResponseDTO e : events) {
                Row row = sheet.createRow(rowNum++);
                row.createCell(0).setCellValue(e.getId() != null ? e.getId() : 0);
                row.createCell(1).setCellValue(e.getUserId() != null ? e.getUserId() : 0);
                row.createCell(2).setCellValue(e.getAction() != null ? e.getAction().name() : "");
                row.createCell(3).setCellValue(e.getResourceType() != null ? e.getResourceType() : "");
                row.createCell(4).setCellValue(e.getResourceId() != null ? e.getResourceId() : "");
                row.createCell(5).setCellValue(e.getMetadata() != null ? e.getMetadata() : "");
                row.createCell(6).setCellValue(e.getIp() != null ? e.getIp() : "");
                row.createCell(7).setCellValue(formatInstant(e.getCreatedAt()));
            }
            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            wb.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            log.error("Error generating audit Excel", e);
            throw new RuntimeException("Error generating Excel", e);
        }
    }
}
