package com.moriba.skultem.application.usecase;

import org.springframework.stereotype.Service;

import com.moriba.skultem.application.dto.PlatformFeeSettingDTO;
import com.moriba.skultem.domain.repository.PlatformFeeSettingRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GetPlatformFeeSettingUseCase {
    private final PlatformFeeSettingRepository repo;
    private final com.moriba.skultem.domain.repository.AcademicYearRepository academicYearRepo;

    public PlatformFeeSettingDTO execute(String schoolId) {
        return repo.findBySchool(schoolId)
                .map(s -> PlatformFeeSettingDTO.of(schoolId, s, s.getFirstTermExemptYearId() == null ? null
                        : academicYearRepo.findActiveBySchool(schoolId).map(y -> y.getId()).orElse(null)))
                .orElse(PlatformFeeSettingDTO.of(schoolId, null));
    }
}
