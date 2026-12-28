package com.smartclinic.common.tenant;

import com.smartclinic.common.security.CurrentUser;
import org.hibernate.cfg.MultiTenancySettings;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.stereotype.Component;
import java.util.Map;
import java.util.UUID;

/**
 * Tells Hibernate which clinic the current request belongs to. Hibernate then adds that clinic
 * to every query and insert on entities that have a {@code @TenantId} field.
 */
@Component
public class TenantResolver implements CurrentTenantIdentifierResolver<UUID>, HibernatePropertiesCustomizer {

    /** Matches no clinic, so a request without a login sees no tenant data. */
    static final UUID NO_TENANT = new UUID(0, 0);

    @Override
    public UUID resolveCurrentTenantIdentifier() {
        if (TenantContext.get() != null) {
            return TenantContext.get();
        }
        return CurrentUser.find().map(CurrentUser::clinicId).orElse(NO_TENANT);
    }

    @Override
    public boolean validateExistingCurrentSessions() {
        return true;
    }

    @Override
    public void customize(Map<String, Object> hibernateProperties) {
        hibernateProperties.put(MultiTenancySettings.MULTI_TENANT_IDENTIFIER_RESOLVER, this);
    }
}
