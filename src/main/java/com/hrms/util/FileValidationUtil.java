package com.hrms.util;

import java.util.Locale;

/**
 * Magic-byte file header inspector and human-readable file size formatter.
 */
public final class FileValidationUtil {

    private FileValidationUtil() {
    }

    public static boolean matchesMagicBytes(String extension, byte[] header) {
        if (extension == null || header == null || header.length < 4) return false;
        String ext = extension.toLowerCase(Locale.ROOT);
        return switch (ext) {
            case "pdf" -> header[0] == '%' && header[1] == 'P' && header[2] == 'D' && header[3] == 'F';
            case "png" -> (header[0] & 0xFF) == 0x89 && header[1] == 'P' && header[2] == 'N' && header[3] == 'G';
            case "jpg", "jpeg" -> (header[0] & 0xFF) == 0xFF && (header[1] & 0xFF) == 0xD8 && (header[2] & 0xFF) == 0xFF;
            case "zip", "docx", "xlsx" -> header[0] == 'P' && header[1] == 'K' && header[2] == 0x03 && header[3] == 0x04;
            case "doc", "xls" -> (header[0] & 0xFF) == 0xD0 && (header[1] & 0xFF) == 0xCF && (header[2] & 0xFF) == 0x11 && (header[3] & 0xFF) == 0xE0;
            case "txt", "csv" -> true;
            default -> false;
        };
    }

    public static String humanReadableSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format("%.1f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format("%.2f MB", mb);
        return String.format("%.2f GB", mb / 1024.0);
    }
}
