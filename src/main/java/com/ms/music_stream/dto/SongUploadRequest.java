package com.ms.music_stream.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.web.multipart.MultipartFile;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SongUploadRequest {

    private String title;

    private String artist;

    private String album;

    private String genre;

    private MultipartFile audioFile;

    private MultipartFile coverFile;
}
