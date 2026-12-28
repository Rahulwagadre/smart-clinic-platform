package com.smartclinic.scheduling.client;

import java.util.UUID;

public record PatientDetails(UUID id, String name, String phone) {
}
