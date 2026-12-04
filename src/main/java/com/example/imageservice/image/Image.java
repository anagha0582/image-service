package com.example.imageservice.image;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "images")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Image {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long ownerId;

    private String originalFilename;

    private String storageKey;

    private String contentType;

    private Integer width;

    private Integer height;

    private Long sizeBytes;

    private Long parentId;

    private String transformHash;

    private LocalDateTime createdAt;
}