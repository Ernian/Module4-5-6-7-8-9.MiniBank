package com.minibank.dto;

public record UserDto(
        Long id,
        String firstname,
        String lastname,
        String birthDate,
        String email,
        String phone
) {
}
