package com.smartclinic.identity.dto;

public record LoginResponse(String token, MeResponse user) {
}
