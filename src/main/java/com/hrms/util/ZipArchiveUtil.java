package com.hrms.util;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Bundles multiple generated files (PDF payslips, letters, reports) into a safe,
 * path-traversal-proof in-memory ZIP archive.
 */
public final class ZipArchiveUtil {

    private ZipArchiveUtil() {
    }

    public static byte[] createZip(Map<String, byte[]> files) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Set<String> usedNames = new HashSet<>();
        try (ZipOutputStream zos = new ZipOutputStream(out)) {
            for (Map.Entry<String, byte[]> entry : files.entrySet()) {
                if (entry.getValue() == null) continue;
                String safeName = StringFormatUtil.sanitizeFilename(entry.getKey(), "file.bin");
                safeName = uniqueName(safeName, usedNames);
                ZipEntry ze = new ZipEntry(safeName);
                zos.putNextEntry(ze);
                zos.write(entry.getValue());
                zos.closeEntry();
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to build ZIP archive", ex);
        }
        return out.toByteArray();
    }

    private static String uniqueName(String name, Set<String> used) {
        if (used.add(name)) return name;
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        String ext = dot > 0 ? name.substring(dot) : "";
        int i = 1;
        String candidate;
        do {
            candidate = base + "_" + (i++) + ext;
        } while (!used.add(candidate));
        return candidate;
    }
}
