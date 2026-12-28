package com.smartclinic.clinic.service;

import com.smartclinic.clinic.dto.ClinicSettingsResponse;
import com.smartclinic.clinic.dto.CreateClinicConfigurationRequest;
import com.smartclinic.clinic.entity.ClinicConfiguration;
import com.smartclinic.clinic.repository.ClinicConfigurationRepository;
import com.smartclinic.common.exception.ApiException;
import com.smartclinic.common.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ClinicConfigurationService {

    private final ClinicConfigurationRepository configRepository;

    public ClinicConfigurationService(ClinicConfigurationRepository configRepository) {
        this.configRepository = configRepository;
    }

    @Transactional
    public ClinicSettingsResponse save(CreateClinicConfigurationRequest request) {
        if (!request.getStartTime().isBefore(request.getEndTime())) {
            throw ApiException.badRequest("INVALID_HOURS", "Closing time must be after opening time");
        }

        ClinicConfiguration config = configRepository.findByClinicId(CurrentUser.get().clinicId())
                .orElseGet(ClinicConfiguration::new);
        config.setSlotDurationMinutes(request.getSlotDurationMinutes());
        config.setBufferTimeMinutes(request.getBufferTimeMinutes());
        config.setMaxPatientsPerDay(request.getMaxPatientsPerDay());
        config.setStartTime(request.getStartTime());
        config.setEndTime(request.getEndTime());
        config.setWorkingDays(request.getWorkingDays());
        return ClinicSettingsResponse.from(configRepository.save(config));
    }

    @Transactional(readOnly = true)
    public ClinicSettingsResponse get() {
        return ClinicSettingsResponse.from(getConfiguration());
    }

    @Transactional(readOnly = true)
    public ClinicConfiguration getConfiguration() {
        return configRepository.findByClinicId(CurrentUser.get().clinicId())
                .orElseThrow(() -> ApiException.notFound("Clinic settings have not been saved yet"));
    }
}
