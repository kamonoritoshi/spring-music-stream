package com.ms.music_stream.service;

import com.ms.music_stream.dto.SongResponse;
import com.ms.music_stream.dto.SongUploadRequest;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface SongService {
    List<SongResponse> getAllSongs(String query);
    SongResponse uploadSong(SongUploadRequest request, MultipartFile audioFile, MultipartFile coverFile);
    String getPresignedStreamUrl(Long songId);
}
