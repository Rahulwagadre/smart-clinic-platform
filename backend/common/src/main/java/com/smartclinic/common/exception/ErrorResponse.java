package com.smartclinic.common.exception;

import java.util.Map;

public record ErrorResponse(int status, String code, String message, Map<String, String> fieldErrors) {
}
