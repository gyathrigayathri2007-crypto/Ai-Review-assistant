package com.aicode.review.service;

import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipFile;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Handles storing uploaded files/ZIPs on disk and extracting the set of
 * Java source files that should be analyzed. Ignores build folders,
 * dependency folders, images and other binaries.
 */
@Service
public class FileStorageService {

    @Value("${app.upload-dir}")
    private String uploadDir;

    private static final Set<String> IGNORED_DIRS = Set.of(
            "target", "build", "node_modules", ".git", ".idea", ".gradle", "dist", "out", "bin"
    );

    public String storeUpload(MultipartFile file, Long userId) throws IOException {
        Path userDir = Paths.get(uploadDir, String.valueOf(userId));
        Files.createDirectories(userDir);

        String safeName = UUID.randomUUID() + "_" + file.getOriginalFilename();
        Path target = userDir.resolve(safeName);
        Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
        return target.toString();
    }

    public String storeSnippet(String code, String fileName, Long userId) throws IOException {
        Path userDir = Paths.get(uploadDir, String.valueOf(userId), "snippets");
        Files.createDirectories(userDir);
        String safeName = UUID.randomUUID() + "_" + (fileName == null ? "Snippet.java" : fileName);
        Path target = userDir.resolve(safeName);
        Files.writeString(target, code);
        return target.toString();
    }

    /**
     * Given a stored path (single .java file, or a .zip project), returns
     * the list of .java files to run through static analysis and the AI.
     */
    public List<File> collectJavaFiles(String storagePath) throws IOException {
        List<File> javaFiles = new ArrayList<>();
        File stored = new File(storagePath);

        if (storagePath.toLowerCase().endsWith(".zip")) {
            Path extractDir = Paths.get(stored.getParent(), stored.getName() + "_extracted");
            Files.createDirectories(extractDir);
            extractZip(stored, extractDir);
            collectFromDirectory(extractDir.toFile(), javaFiles);
        } else if (storagePath.toLowerCase().endsWith(".java")) {
            javaFiles.add(stored);
        } else {
            // treat as plain-text snippet regardless of extension
            javaFiles.add(stored);
        }
        return javaFiles;
    }

    private void extractZip(File zipFile, Path targetDir) throws IOException {
        try (ZipFile zf = new ZipFile(zipFile)) {
            Enumeration<ZipArchiveEntry> entries = zf.getEntries();
            while (entries.hasMoreElements()) {
                ZipArchiveEntry entry = entries.nextElement();
                Path entryPath = targetDir.resolve(entry.getName()).normalize();

                if (!entryPath.startsWith(targetDir)) {
                    continue; // zip-slip protection
                }
                if (entry.isDirectory()) {
                    Files.createDirectories(entryPath);
                    continue;
                }
                Files.createDirectories(entryPath.getParent());
                try (InputStream in = zf.getInputStream(entry)) {
                    Files.copy(in, entryPath, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    private void collectFromDirectory(File dir, List<File> javaFiles) {
        File[] files = dir.listFiles();
        if (files == null) return;

        for (File f : files) {
            if (f.isDirectory()) {
                if (!IGNORED_DIRS.contains(f.getName().toLowerCase())) {
                    collectFromDirectory(f, javaFiles);
                }
            } else if (f.getName().toLowerCase().endsWith(".java")) {
                javaFiles.add(f);
            }
        }
    }
}
