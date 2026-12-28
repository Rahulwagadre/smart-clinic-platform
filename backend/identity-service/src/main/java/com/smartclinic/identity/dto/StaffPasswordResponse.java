package com.smartclinic.identity.dto;

/** The temporary password is shown to the admin once and never stored in readable form. */
public record StaffPasswordResponse(StaffResponse staff, String temporaryPassword) {
}
