package com.ms.music_stream.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

@Service
public class FileStorageService {

    private final Path uploadRoot;

    public FileStorageService(@Value("${app.upload.dir:uploads}") String uploadDir) {
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    public String saveFile(MultipartFile file, String subDir) throws IOException {
        if (file == null || file.isEmpty()) {
            return null;
        }

        Path targetDir = uploadRoot.resolve(subDir).normalize();
        if (!Files.exists(targetDir)) {
            Files.createDirectories(targetDir);
        }

        String originalFilename = StringUtils.cleanPath(file.getOriginalFilename() != null ? file.getOriginalFilename() : "file");
        String extension = "";
        int dotIndex = originalFilename.lastIndexOf('.');
        if (dotIndex >= 0) {
            extension = originalFilename.substring(dotIndex);
        }

        String uniqueFileName = UUID.randomUUID() + "_" + originalFilename.replaceAll("\\s+", "_");
        Path destination = targetDir.resolve(uniqueFileName).normalize();

        try (InputStream inputStream = file.getInputStream()) {
            Files.copy(inputStream, destination, StandardCopyOption.REPLACE_EXISTING);
        }

        return "/uploads/" + subDir + "/" + uniqueFileName;
    }

    public Path getFilePathFromRelativeWebPath(String relativeWebPath) {
        if (relativeWebPath.startsWith("/uploads/")) {
            relativeWebPath = relativeWebPath.substring("/uploads/".length());
        }
        return uploadRoot.resolve(relativeWebPath).normalize();
    }

    public String saveCoverFromBytes(byte[] imageBytes, String mimeType) throws IOException {
        if (imageBytes == null || imageBytes.length == 0) {
            return null;
        }

        Path targetDir = uploadRoot.resolve("covers").normalize();
        if (!Files.exists(targetDir)) {
            Files.createDirectories(targetDir);
        }

        String extension = ".jpg";
        if (mimeType != null) {
            String lower = mimeType.toLowerCase();
            if (lower.contains("png")) {
                extension = ".png";
            } else if (lower.contains("webp")) {
                extension = ".webp";
            } else if (lower.contains("gif")) {
                extension = ".gif";
            }
        }

        String uniqueFileName = UUID.randomUUID() + "_cover" + extension;
        Path destination = targetDir.resolve(uniqueFileName).normalize();
        Files.write(destination, imageBytes);

        return "/uploads/covers/" + uniqueFileName;
    }
}
