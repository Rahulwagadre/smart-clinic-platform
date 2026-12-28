package com.smartclinic.common.tenant;

import java.util.UUID;

/** Names the clinic for work that has no signed-in user, such as handling a Kafka event. */
public final class TenantContext {

    private static final ThreadLocal<UUID> CLINIC = new ThreadLocal<>();

    private TenantContext() {
    }

    /** Must be called before the transaction starts, because Hibernate asks for the clinic at that moment. */
    public static void runAs(UUID clinicId, Runnable work) {
        CLINIC.set(clinicId);
        try {
            work.run();
        } finally {
            CLINIC.remove();
        }
    }

    static UUID get() {
        return CLINIC.get();
    }
}
