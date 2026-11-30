package com.example.managementplatform.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.managementplatform.config.AppProperties;
import com.example.managementplatform.dto.BillModels.AttachmentView;
import com.example.managementplatform.entity.BillAttachment;
import com.example.managementplatform.exception.BusinessException;
import com.example.managementplatform.mapper.BillAttachmentMapper;
import com.example.managementplatform.support.AppTimes;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/** 把发票和收据保存到本地目录。 */
@Service
public class AttachmentService {

    private static final long MAX_SIZE = 10 * 1024 * 1024;
    private static final Pattern PDF_HEADER = Pattern.compile("%PDF-(1\\.[0-7]|2\\.0)[ \\t]*[\\r\\n]");
    private static final Pattern PDF_TRAILER = Pattern.compile("startxref\\s+([0-9]+)\\s+%%EOF\\s*\\z");

    private final BillAttachmentMapper attachmentMapper;
    private final AppProperties appProperties;

    public AttachmentService(BillAttachmentMapper attachmentMapper, AppProperties appProperties) {
        this.attachmentMapper = attachmentMapper;
        this.appProperties = appProperties;
    }

    public List<BillAttachment> listByBillIds(List<Long> billIds) {
        if (billIds.isEmpty()) {
            return List.of();
        }
        return attachmentMapper.selectList(new LambdaQueryWrapper<BillAttachment>()
                .in(BillAttachment::getBillId, billIds)
                .orderByAsc(BillAttachment::getId));
    }

    public Map<Long, List<BillAttachment>> groupByBill(List<Long> billIds) {
        return listByBillIds(billIds).stream().collect(Collectors.groupingBy(BillAttachment::getBillId));
    }

    @Transactional
    public AttachmentView store(Long billId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请选择文件");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BusinessException("文件不能超过 10MB");
        }
        String originalName = sanitizeName(file.getOriginalFilename());
        String extension = extensionOf(originalName);
        String contentType = canonicalType(extension);
        String sent = file.getContentType();
        if ("image/jpg".equalsIgnoreCase(sent)) {
            sent = "image/jpeg";
        }
        if (sent != null && !sent.isBlank() && !"application/octet-stream".equalsIgnoreCase(sent)
                && !sent.equalsIgnoreCase(contentType)) {
            throw new BusinessException("文件类型和扩展名不一致");
        }
        try {
            byte[] bytes = file.getBytes();
            if (!magicMatches(extension, bytes)) {
                throw new BusinessException("文件内容和类型不一致");
            }
            String storedName = AppTimes.today().toString().replace("-", "").substring(0, 6)
                    + "/" + UUID.randomUUID() + "." + ("jpeg".equals(extension) ? "jpg" : extension);
            Path target = resolveStored(storedName);
            Files.createDirectories(target.getParent());
            try {
                Files.write(target, bytes);
            } catch (IOException ex) {
                Files.deleteIfExists(target);
                throw ex;
            }
            return saveRecord(billId, originalName, storedName, contentType, bytes.length, target);
        } catch (IOException ex) {
            throw new BusinessException("文件保存失败");
        }
    }

    private AttachmentView saveRecord(Long billId, String originalName, String storedName, String contentType,
            long size, Path target) {
        BillAttachment attachment = new BillAttachment();
        attachment.setBillId(billId);
        attachment.setOriginalName(originalName);
        attachment.setStoredName(storedName);
        attachment.setContentType(contentType);
        attachment.setSizeBytes(size);
        attachment.setCreatedAt(AppTimes.now());
        try {
            attachmentMapper.insert(attachment);
        } catch (RuntimeException ex) {
            try {
                Files.deleteIfExists(target);
            } catch (IOException ignored) {
                // 数据库写入失败时尽量清掉已落盘的文件。
            }
            throw ex;
        }
        return toView(attachment);
    }

    private boolean magicMatches(String extension, byte[] header) {
        return switch (extension) {
            case "pdf" -> pdfMatches(header);
            case "jpg", "jpeg" -> startsWith(header, new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF});
            case "png" -> header.length >= 33 && startsWith(header, new byte[] {
                (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 13, 0x49, 0x48, 0x44, 0x52
            });
            case "webp" -> startsWith(header, new byte[] {0x52, 0x49, 0x46, 0x46}) && header.length >= 20
                    && header[8] == 0x57 && header[9] == 0x45 && header[10] == 0x42 && header[11] == 0x50
                    && header[12] == 'V' && header[13] == 'P' && header[14] == '8'
                    && (header[15] == ' ' || header[15] == 'L' || header[15] == 'X');
            default -> false;
        };
    }

    /** 检查 PDF 版本行、文件结尾和交叉引用指针，兼容交叉引用表和流。 */
    private boolean pdfMatches(byte[] bytes) {
        String header = new String(bytes, 0, Math.min(32, bytes.length), StandardCharsets.ISO_8859_1);
        if (!PDF_HEADER.matcher(header).lookingAt()) {
            return false;
        }
        int tailStart = Math.max(0, bytes.length - 4096);
        String tail = new String(bytes, tailStart, bytes.length - tailStart, StandardCharsets.ISO_8859_1);
        var trailer = PDF_TRAILER.matcher(tail);
        if (!trailer.find()) {
            return false;
        }
        try {
            int offset = Integer.parseInt(trailer.group(1));
            if (offset < 9 || offset >= tailStart + trailer.start()) {
                return false;
            }
            String xref = new String(bytes, offset, Math.min(64, bytes.length - offset), StandardCharsets.ISO_8859_1);
            return xref.startsWith("xref") || xref.matches("(?s)^[0-9]+\\s+[0-9]+\\s+obj\\b.*");
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    private boolean startsWith(byte[] header, byte[] prefix) {
        if (header.length < prefix.length) {
            return false;
        }
        for (int index = 0; index < prefix.length; index++) {
            if (header[index] != prefix[index]) {
                return false;
            }
        }
        return true;
    }

    public BillAttachment requireOwned(Long billId, Long attachmentId) {
        BillAttachment attachment = attachmentMapper.selectById(attachmentId);
        if (attachment == null || !billId.equals(attachment.getBillId())) {
            throw new BusinessException("附件不存在");
        }
        return attachment;
    }

    public Path resolve(BillAttachment attachment) {
        Path path = resolveStored(attachment.getStoredName());
        if (!Files.isRegularFile(path)) {
            throw new BusinessException("附件文件不存在");
        }
        return path;
    }

    @Transactional
    public void delete(Long billId, Long attachmentId) {
        BillAttachment attachment = requireOwned(billId, attachmentId);
        attachmentMapper.deleteById(attachmentId);
        deleteQuietly(attachment);
    }

    @Transactional
    public void deleteAll(Long billId) {
        List<BillAttachment> files = attachmentMapper.selectList(
                new LambdaQueryWrapper<BillAttachment>().eq(BillAttachment::getBillId, billId));
        attachmentMapper.delete(new LambdaQueryWrapper<BillAttachment>().eq(BillAttachment::getBillId, billId));
        for (BillAttachment file : files) {
            deleteQuietly(file);
        }
    }

    public AttachmentView setInvoice(Long billId, Long attachmentId, String invoiceNo) {
        BillAttachment attachment = requireOwned(billId, attachmentId);
        String text = invoiceNo == null ? "" : invoiceNo.trim();
        if (text.length() > 40) {
            throw new BusinessException("发票号码不能超过 40 个字");
        }
        attachment.setInvoiceNo(text.isEmpty() ? null : text);
        attachmentMapper.updateById(attachment);
        return toView(attachment);
    }

    public AttachmentView toView(BillAttachment attachment) {
        return new AttachmentView(attachment.getId(), attachment.getOriginalName(),
                attachment.getSizeBytes() == null ? 0 : attachment.getSizeBytes(), attachment.getInvoiceNo());
    }

    private void deleteQuietly(BillAttachment attachment) {
        try {
            Files.deleteIfExists(resolveStored(attachment.getStoredName()));
        } catch (IOException | BusinessException ignored) {
            // 记录已经删除时，磁盘残留不影响后续操作。
        }
    }

    private Path resolveStored(String storedName) {
        if (storedName == null || storedName.contains("..") || storedName.startsWith("/")) {
            throw new BusinessException("附件路径不正确");
        }
        Path root = Paths.get(appProperties.getUploadDir()).toAbsolutePath().normalize();
        Path file = root.resolve(storedName).normalize();
        if (!file.startsWith(root)) {
            throw new BusinessException("附件路径不正确");
        }
        return file;
    }

    private String sanitizeName(String original) {
        String normalized = original == null ? "" : original.replace('\\', '/');
        String name = normalized.substring(normalized.lastIndexOf('/') + 1).trim();
        if (name.isEmpty() || ".".equals(name) || "..".equals(name)) {
            throw new BusinessException("请选择文件");
        }
        if (name.length() > 180) {
            name = name.substring(name.length() - 180);
        }
        return name;
    }

    private String extensionOf(String name) {
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) {
            throw new BusinessException("只支持 PDF、JPG、PNG 和 WEBP");
        }
        return name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private String canonicalType(String extension) {
        return switch (extension) {
            case "pdf" -> "application/pdf";
            case "jpg", "jpeg" -> "image/jpeg";
            case "png" -> "image/png";
            case "webp" -> "image/webp";
            default -> throw new BusinessException("只支持 PDF、JPG、PNG 和 WEBP");
        };
    }
}
