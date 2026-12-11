package com.moriba.skultem.application.usecase;

import java.util.List;

import org.springframework.stereotype.Service;

import com.moriba.skultem.application.dto.PlatformFeeSettingDTO;
import com.moriba.skultem.domain.repository.PlatformFeeSettingRepository;

import lombok.RequiredArgsConstructor;

/**
 * Every school's platform fee setting in one call - backs the system-admin schools list, which
 * would otherwise need one GetPlatformFeeSettingUseCase call per school on screen. A school
 * missing from the result simply has no amount configured yet (see PlatformFeeSettingRepository).
 */
@Service
@RequiredArgsConstructor
public class ListPlatformFeeSettingsUseCase {
    private final PlatformFeeSettingRepository repo;
    private final com.moriba.skultem.domain.repository.AcademicYearRepository academicYearRepo;

    public List<PlatformFeeSettingDTO> execute() {
        // The active year is only looked up for the few schools with a first-term waiver on record.
        return repo.findAll().stream()
                .map(s -> PlatformFeeSettingDTO.of(s.getId(), s, s.getFirstTermExemptYearId() == null ? null
                        : academicYearRepo.findActiveBySchool(s.getId()).map(y -> y.getId()).orElse(null)))
                .toList();
    }
}
