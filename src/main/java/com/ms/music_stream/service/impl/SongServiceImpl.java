package com.ms.music_stream.service.impl;

import com.ms.music_stream.dto.SongResponse;
import com.ms.music_stream.dto.SongUploadRequest;
import com.ms.music_stream.exception.InvalidFileException;
import com.ms.music_stream.exception.ResourceNotFoundException;
import com.ms.music_stream.mapper.EntityMapper;
import com.ms.music_stream.model.Song;
import com.ms.music_stream.repository.SongRepository;
import com.ms.music_stream.service.AudioMetadataService;
import com.ms.music_stream.service.SongService;
import com.ms.music_stream.service.StorageService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class SongServiceImpl implements SongService {

    private final SongRepository songRepository;
    private final StorageService storageService;
    private final AudioMetadataService audioMetadataService;
    private final EntityMapper entityMapper;

    public SongServiceImpl(SongRepository songRepository,
                           StorageService storageService,
                           AudioMetadataService audioMetadataService,
                           EntityMapper entityMapper) {
        this.songRepository = songRepository;
        this.storageService = storageService;
        this.audioMetadataService = audioMetadataService;
        this.entityMapper = entityMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SongResponse> getAllSongs(String query) {
        List<Song> songs;
        if (StringUtils.hasText(query)) {
            String trimmed = query.trim();
            songs = songRepository.findByTitleContainingIgnoreCaseOrArtistContainingIgnoreCase(trimmed, trimmed);
        } else {
            songs = songRepository.findAllByOrderByUploadedAtDesc();
        }
        return songs.stream()
                .map(this::mapWithPresignedUrls)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public SongResponse uploadSong(SongUploadRequest request, MultipartFile audioFile, MultipartFile coverFile) {
        MultipartFile effectiveAudioFile = audioFile != null ? audioFile : request.getAudioFile();
        MultipartFile effectiveCoverFile = coverFile != null ? coverFile : request.getCoverFile();

        if (effectiveAudioFile == null || effectiveAudioFile.isEmpty()) {
            throw new InvalidFileException("Tệp âm thanh không được để trống");
        }

        String originalFilename = effectiveAudioFile.getOriginalFilename();
        if (originalFilename != null) {
            String lower = originalFilename.toLowerCase();
            if (!lower.endsWith(".mp3") && !lower.endsWith(".wav") && !lower.endsWith(".ogg") && !lower.endsWith(".m4a")) {
                throw new InvalidFileException("Định dạng tệp âm thanh không hợp lệ (hỗ trợ .mp3, .wav, .ogg, .m4a)");
            }
        }

        try {
            AudioMetadataService.AudioMetadataInfo metadata = audioMetadataService.extractMetadata(effectiveAudioFile);

            String audioObjectName = storageService.saveAudioFile(effectiveAudioFile);
            String coverObjectName = null;
            if (effectiveCoverFile != null && !effectiveCoverFile.isEmpty()) {
                coverObjectName = storageService.saveCoverFile(effectiveCoverFile);
            } else if (metadata.getCoverBytes() != null && metadata.getCoverBytes().length > 0) {
                coverObjectName = storageService.saveCoverFromBytes(metadata.getCoverBytes(), metadata.getCoverMimeType());
            }

            String title = resolveField(request.getTitle(), metadata.getTitle(), extractBaseFileName(originalFilename));
            String artist = resolveField(request.getArtist(), metadata.getArtist(), "Unknown Artist");
            String album = resolveField(request.getAlbum(), metadata.getAlbum(), null);
            String genre = resolveField(request.getGenre(), metadata.getGenre(), null);

            Song song = new Song();
            song.setTitle(title);
            song.setArtist(artist);
            song.setAlbum(album);
            song.setGenre(genre);
            song.setAudioPath(audioObjectName);
            song.setCoverPath(coverObjectName);
            song.setDuration(metadata.getDuration() != null ? metadata.getDuration() : 0);
            song.setPlayCount(0L);

            Song savedSong = songRepository.save(song);
            return mapWithPresignedUrls(savedSong);
        } catch (IOException e) {
            throw new InvalidFileException("Lỗi lưu trữ tệp tin: " + e.getMessage(), e);
        }
    }

    @Override
    @Transactional
    public String getPresignedStreamUrl(Long songId) {
        Song song = songRepository.findById(songId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bài hát với id: " + songId));

        song.setPlayCount(song.getPlayCount() == null ? 1L : song.getPlayCount() + 1L);
        songRepository.save(song);

        return storageService.generatePresignedAudioUrl(song.getAudioPath());
    }

    private SongResponse mapWithPresignedUrls(Song song) {
        SongResponse response = entityMapper.toSongResponse(song);
        if (StringUtils.hasText(song.getAudioPath())) {
            response.setAudioUrl(storageService.generatePresignedAudioUrl(song.getAudioPath()));
        }
        if (StringUtils.hasText(song.getCoverPath())) {
            response.setCoverUrl(storageService.getCoverUrl(song.getCoverPath()));
        }
        return response;
    }

    private String resolveField(String requestVal, String metadataVal, String fallback) {
        if (StringUtils.hasText(requestVal)) {
            return requestVal.trim();
        }
        if (StringUtils.hasText(metadataVal)) {
            return metadataVal.trim();
        }
        return fallback;
    }

    private String extractBaseFileName(String filename) {
        if (!StringUtils.hasText(filename)) {
            return "Untitled Song";
        }
        int dotIndex = filename.lastIndexOf('.');
        return dotIndex > 0 ? filename.substring(0, dotIndex) : filename;
    }
}
