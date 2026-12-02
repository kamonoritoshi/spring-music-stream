package com.ms.music_stream.service;

import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

public interface StorageService {
    String saveAudioFile(MultipartFile file) throws IOException;
    String saveCoverFile(MultipartFile file) throws IOException;
    String saveCoverFromBytes(byte[] imageBytes, String mimeType) throws IOException;
    String generatePresignedAudioUrl(String filename);
    String getCoverUrl(String filename);
}
