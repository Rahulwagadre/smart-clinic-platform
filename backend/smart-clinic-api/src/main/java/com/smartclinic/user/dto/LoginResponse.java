package com.smartclinic.user.dto;

public record LoginResponse(String token, MeResponse user) {
}
