package com.moriba.skultem.application.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.moriba.skultem.application.dto.BlogFeatureDTO;
import com.moriba.skultem.domain.vo.FeatureModule;
import com.moriba.skultem.infrastructure.persistence.jpa.BlogPostJpaRepository;

class BlogFeatureServicePublicListTest {

    private final BlogPostJpaRepository posts = mock(BlogPostJpaRepository.class);
    private final BlogFeatureService service = new BlogFeatureService(posts);

    @Test
    void thePublicListHasEveryFeatureAndNeverCountsDrafts() {
        // One published post about fees, one draft about fees and payroll.
        when(posts.featureRows()).thenReturn(List.of(new Object[] { "fees", true },
                new Object[] { "fees,payroll", false }));

        var all = service.listPublic();

        assertThat(all).hasSize(19 + FeatureModule.values().length);
        assertThat(all).extracting(BlogFeatureDTO::key).contains("promotions", "transactions", "parent-portal",
                "calendar", "exam-office", "security", "modules", "mobile-app", "leader-board");
        assertThat(all).extracting(BlogFeatureDTO::key).doesNotContain("hostel");
        var fees = all.stream().filter(f -> f.key().equals("fees")).findFirst().orElseThrow();
        assertThat(fees.postCount()).isEqualTo(1);
        assertThat(fees.publishedCount()).isEqualTo(1);
        var payroll = all.stream().filter(f -> f.key().equals("payroll")).findFirst().orElseThrow();
        assertThat(payroll.postCount()).isZero();

        assertThat(service.listPublished()).extracting(BlogFeatureDTO::key).containsExactly("fees");
    }
}
