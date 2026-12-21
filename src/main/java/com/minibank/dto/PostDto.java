package com.minibank.dto;

public record PostDto(
        Long id,
        Long userId,
        String category,
        String title,
        String content,
        String status,
        String publishedAt,
        String updatedAt
) {
}
