package com.ms.music_stream.service;

import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.http.Method;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class MinioStorageService implements StorageService {

    private final MinioClient minioClient;

    @Value("${minio.bucket.audio}")
    private String audioBucket;

    @Value("${minio.bucket.covers}")
    private String coversBucket;

    @Value("${minio.presigned-url-expiry-hours:24}")
    private int expiryHours;

    public MinioStorageService(MinioClient minioClient) {
        this.minioClient = minioClient;
    }

    @Override
    public String saveAudioFile(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            return null;
        }
        String extension = extractExtension(file.getOriginalFilename(), ".mp3");
        String filename = UUID.randomUUID() + extension;
        String contentType = StringUtils.hasText(file.getContentType()) ? file.getContentType() : "audio/mpeg";

        try (InputStream inputStream = file.getInputStream()) {
            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(audioBucket)
                            .object(filename)
                            .stream(inputStream, file.getSize(), -1)
                            .contentType(contentType)
                            .build()
            );
        } catch (Exception e) {
            throw new IOException("Lỗi tải tệp âm thanh lên MinIO: " + e.getMessage(), e);
        }
        return filename;
    }

    @Override
    public String saveCoverFile(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            return null;
        }
        String extension = extractExtension(file.getOriginalFilename(), ".jpg");
        String filename = UUID.randomUUID() + extension;
        String contentType = StringUtils.hasText(file.getContentType()) ? file.getContentType() : "image/jpeg";

        try (InputStream inputStream = file.getInputStream()) {
            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(coversBucket)
                            .object(filename)
                            .stream(inputStream, file.getSize(), -1)
                            .contentType(contentType)
                            .build()
            );
        } catch (Exception e) {
            throw new IOException("Lỗi tải ảnh bìa lên MinIO: " + e.getMessage(), e);
        }
        return filename;
    }

    @Override
    public String saveCoverFromBytes(byte[] imageBytes, String mimeType) throws IOException {
        if (imageBytes == null || imageBytes.length == 0) {
            return null;
        }

        String extension = ".jpg";
        String contentType = StringUtils.hasText(mimeType) ? mimeType : "image/jpeg";
        String lower = contentType.toLowerCase();
        if (lower.contains("png")) {
            extension = ".png";
        } else if (lower.contains("webp")) {
            extension = ".webp";
        } else if (lower.contains("gif")) {
            extension = ".gif";
        }

        String filename = UUID.randomUUID() + "_cover" + extension;

        try (ByteArrayInputStream bais = new ByteArrayInputStream(imageBytes)) {
            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(coversBucket)
                            .object(filename)
                            .stream(bais, imageBytes.length, -1)
                            .contentType(contentType)
                            .build()
            );
        } catch (Exception e) {
            throw new IOException("Lỗi tải ảnh bìa trích xuất lên MinIO: " + e.getMessage(), e);
        }
        return filename;
    }

    @Override
    public String generatePresignedAudioUrl(String filename) {
        if (!StringUtils.hasText(filename)) {
            return null;
        }
        try {
            return minioClient.getPresignedObjectUrl(
                    GetPresignedObjectUrlArgs.builder()
                            .method(Method.GET)
                            .bucket(audioBucket)
                            .object(filename)
                            .expiry(expiryHours, TimeUnit.HOURS)
                            .build()
            );
        } catch (Exception e) {
            throw new RuntimeException("Không thể tạo Presigned URL cho tệp âm thanh: " + filename, e);
        }
    }

    @Override
    public String getCoverUrl(String filename) {
        if (!StringUtils.hasText(filename)) {
            return null;
        }
        try {
            return minioClient.getPresignedObjectUrl(
                    GetPresignedObjectUrlArgs.builder()
                            .method(Method.GET)
                            .bucket(coversBucket)
                            .object(filename)
                            .expiry(expiryHours, TimeUnit.HOURS)
                            .build()
            );
        } catch (Exception e) {
            return null;
        }
    }

    private String extractExtension(String originalFilename, String defaultExt) {
        if (!StringUtils.hasText(originalFilename)) {
            return defaultExt;
        }
        int dotIndex = originalFilename.lastIndexOf('.');
        return dotIndex >= 0 ? originalFilename.substring(dotIndex) : defaultExt;
    }
}
