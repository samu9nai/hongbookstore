package com.hongik.books.domain.user.dto;

public record PublicUserResponseDTO(
        Long id,
        String username,
        boolean studentVerified,
        String profileImageUrl
) {
}
