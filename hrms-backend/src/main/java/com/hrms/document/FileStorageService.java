package com.hrms.document;

import com.hrms.common.BusinessException;
import com.hrms.common.ResourceNotFoundException;
import com.hrms.security.SecurityEventLogger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(FileStorageService.class);

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "pdf", "png", "jpg", "jpeg", "doc", "docx", "xls", "xlsx", "csv", "txt", "zip");
    private static final Set<String> BLOCKED_EXTENSIONS = Set.of(
            "exe", "sh", "bat", "cmd", "js", "jsp", "php", "py", "jar", "war", "html", "htm", "svg");
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "application/pdf", "image/png", "image/jpeg", "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.ms-excel", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "text/csv", "text/plain", "application/zip");

    private final Path root;
    private final long maxBytes;
    private final StoredFileRepository storedFileRepository;
    private final SecurityEventLogger securityEventLogger;

    public FileStorageService(@Value("${app.storage.path}") String path,
                              @Value("${app.storage.max-file-size-mb}") long maxMb,
                              StoredFileRepository storedFileRepository,
                              SecurityEventLogger securityEventLogger) {
        this.root = Paths.get(path).toAbsolutePath().normalize();
        this.maxBytes = maxMb * 1024 * 1024;
        this.storedFileRepository = storedFileRepository;
        this.securityEventLogger = securityEventLogger;
        try {
            Files.createDirectories(this.root);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not initialize private file storage", ex);
        }
    }

    @Transactional
    public StoredFile store(MultipartFile file, String category, Long ownerEmployeeId) {
        if (file == null || file.isEmpty()) throw new BusinessException("File is empty");
        if (file.getSize() > maxBytes) {
            securityEventLogger.logFileValidationFailure(file.getOriginalFilename(), "Exceeds max bytes");
            throw new BusinessException("File exceeds the maximum allowed size");
        }
        String rawName = file.getOriginalFilename() == null ? "document" : file.getOriginalFilename();
        String original = Paths.get(rawName).getFileName().toString()
                .replaceAll("[\\r\\n\"\\\\/]+", "_");
        if (containsBlockedDoubleExtension(original)) {
            securityEventLogger.logFileValidationFailure(original, "Blocked dangerous double extension");
            throw new BusinessException("Potentially unsafe file name detected.");
        }
        String ext = extensionOf(original);
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        if (!ALLOWED_EXTENSIONS.contains(ext) || !ALLOWED_CONTENT_TYPES.contains(contentType)) {
            securityEventLogger.logFileValidationFailure(original, "Disallowed ext=" + ext + " mime=" + contentType);
            throw new BusinessException("Unsupported file type. Allowed: PDF, images, Word, Excel, CSV, TXT, ZIP");
        }
        String storedName = UUID.randomUUID() + "." + ext;
        Path target = root.resolve(storedName).normalize();
        if (!target.startsWith(root)) {
            securityEventLogger.logFileValidationFailure(original, "Path traversal attempt");
            throw new BusinessException("Invalid file path");
        }
        String sha256;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream in = new DigestInputStream(file.getInputStream(), digest)) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
            sha256 = HexFormat.of().formatHex(digest.digest());
        } catch (IOException | NoSuchAlgorithmException ex) {
            throw new BusinessException("Could not store file");
        }
        StoredFile meta = new StoredFile();
        meta.setOriginalName(original);
        meta.setStoredName(storedName);
        meta.setContentType(contentType);
        meta.setSize(file.getSize());
        meta.setCategory(category == null ? "GENERAL" : category.toUpperCase(Locale.ROOT));
        meta.setOwnerEmployeeId(ownerEmployeeId);
        StoredFile saved = storedFileRepository.save(meta);
        log.info("Stored file id={} ext={} size={} sha256={}", saved.getId(), ext, saved.getSize(), sha256);
        return saved;
    }

    public Resource load(StoredFile meta) {
        Path file = root.resolve(meta.getStoredName()).normalize();
        if (!file.startsWith(root)) throw new BusinessException("Invalid file path");
        try {
            Resource resource = new UrlResource(file.toUri());
            if (!resource.exists()) throw new ResourceNotFoundException("Stored file not found on disk");
            return resource;
        } catch (IOException ex) {
            throw new BusinessException("Could not read file");
        }
    }

    private boolean containsBlockedDoubleExtension(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        String[] parts = lower.split("\\.");
        if (parts.length <= 2) return false;
        for (int i = 1; i < parts.length - 1; i++) {
            if (BLOCKED_EXTENSIONS.contains(parts[i])) return true;
        }
        return false;
    }

    private String extensionOf(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
