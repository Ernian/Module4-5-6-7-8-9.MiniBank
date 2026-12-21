package com.minibank.dto;

public record CommentDto(
        Long id,
        Long postId,
        Long userId,
        String comment
) {
}
