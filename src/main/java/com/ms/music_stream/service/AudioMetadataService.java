package com.ms.music_stream.service;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.jaudiotagger.audio.AudioFile;
import org.jaudiotagger.audio.AudioFileIO;
import org.jaudiotagger.audio.AudioHeader;
import org.jaudiotagger.tag.FieldKey;
import org.jaudiotagger.tag.Tag;
import org.jaudiotagger.tag.images.Artwork;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

@Service
public class AudioMetadataService {

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class AudioMetadataInfo {
        private String title;
        private String artist;
        private String album;
        private String genre;
        private Integer duration;
        private byte[] coverBytes;
        private String coverMimeType;
    }

    public AudioMetadataInfo extractMetadata(MultipartFile audioFile) {
        AudioMetadataInfo info = AudioMetadataInfo.builder()
                .duration(0)
                .build();

        if (audioFile == null || audioFile.isEmpty()) {
            return info;
        }

        String originalFilename = audioFile.getOriginalFilename();
        String suffix = ".mp3";
        if (StringUtils.hasText(originalFilename)) {
            int dotIndex = originalFilename.lastIndexOf('.');
            if (dotIndex >= 0) {
                suffix = originalFilename.substring(dotIndex);
            }
        }

        Path tempFile = null;
        try {
            tempFile = Files.createTempFile("audio_meta_", suffix);
            Files.copy(audioFile.getInputStream(), tempFile, StandardCopyOption.REPLACE_EXISTING);

            AudioFile parsedFile = AudioFileIO.read(tempFile.toFile());
            AudioHeader header = parsedFile.getAudioHeader();
            if (header != null) {
                info.setDuration(header.getTrackLength());
            }

            Tag tag = parsedFile.getTag();
            if (tag != null) {
                info.setTitle(safeGetTag(tag, FieldKey.TITLE));
                info.setArtist(safeGetTag(tag, FieldKey.ARTIST));
                info.setAlbum(safeGetTag(tag, FieldKey.ALBUM));
                info.setGenre(safeGetTag(tag, FieldKey.GENRE));

                Artwork artwork = tag.getFirstArtwork();
                if (artwork != null && artwork.getBinaryData() != null && artwork.getBinaryData().length > 0) {
                    info.setCoverBytes(artwork.getBinaryData());
                    info.setCoverMimeType(artwork.getMimeType());
                }
            }
        } catch (Exception e) {
            // Fallback an toàn: không ném lỗi ngắt luồng upload nếu file thiếu hoặc lỗi ID3 tag
        } finally {
            if (tempFile != null) {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (IOException ignored) {
                }
            }
        }

        return info;
    }

    private String safeGetTag(Tag tag, FieldKey key) {
        try {
            String value = tag.getFirst(key);
            return StringUtils.hasText(value) ? value.trim() : null;
        } catch (Exception e) {
            return null;
        }
    }
}
