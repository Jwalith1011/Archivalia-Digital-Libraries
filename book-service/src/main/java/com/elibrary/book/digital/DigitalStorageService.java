package com.elibrary.book.digital;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

@Service
public class DigitalStorageService {

    private static final byte[] PDF_MAGIC = "%PDF-".getBytes(StandardCharsets.US_ASCII);
    private final Path storageRoot;

    public DigitalStorageService(@Value("${digital.storage-dir:./digital-storage}") String storageDir) {
        this.storageRoot = Paths.get(storageDir).toAbsolutePath().normalize();
    }

    public String storePdf(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("A non-empty PDF file is required");
        }

        String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename().trim() : "";
        if (!originalName.toLowerCase().endsWith(".pdf")) {
            throw new IllegalArgumentException("Only PDF files (.pdf) are allowed");
        }

        try (InputStream in = file.getInputStream()) {
            byte[] header = in.readNBytes(PDF_MAGIC.length);
            if (header.length < PDF_MAGIC.length) {
                throw new IllegalArgumentException("Uploaded file is not a valid PDF document");
            }
            for (int i = 0; i < PDF_MAGIC.length; i++) {
                if (header[i] != PDF_MAGIC[i]) {
                    throw new IllegalArgumentException("Uploaded file is not a valid PDF document (invalid PDF header)");
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read uploaded PDF file", e);
        }

        String storedKey = UUID.randomUUID() + ".pdf";
        try {
            Files.createDirectories(storageRoot);
            Path target = resolveSafePath(storedKey);
            try (InputStream copyIn = file.getInputStream()) {
                Files.copy(copyIn, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return storedKey;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to store uploaded PDF file", e);
        }
    }

    public Resource loadPdfAsResource(String storedKey) {
        if (storedKey == null || storedKey.isBlank()) {
            throw new IllegalArgumentException("PDF file is not available for this resource");
        }
        try {
            Path path = resolveSafePath(storedKey);
            Resource resource = new UrlResource(path.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new IllegalArgumentException("PDF file not found on storage");
            }
            return resource;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load PDF file", e);
        }
    }

    public void deletePdfIfExists(String storedKey) {
        if (storedKey == null || storedKey.isBlank()) {
            return;
        }
        try {
            Path path = resolveSafePath(storedKey);
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
        }
    }

    private Path resolveSafePath(String storedKey) {
        Path resolved = storageRoot.resolve(storedKey).normalize();
        if (!resolved.startsWith(storageRoot)) {
            throw new SecurityException("Invalid file path");
        }
        return resolved;
    }
}
