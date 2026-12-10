package com.moriba.skultem.infrastructure.persistence.jpa;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.moriba.skultem.infrastructure.persistence.entity.BlogPostEntity;

public interface BlogPostJpaRepository extends JpaRepository<BlogPostEntity, UUID> {
    boolean existsBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, UUID id);

    Optional<BlogPostEntity> findBySlugAndPublishedTrue(String slug);

    // tag is matched as a whole comma separated item, not a substring ("fee" must not match "fees").
    // categoryId: null = any category. feature: a feature key, matched as a whole item like tag; '' = any.
    @Query("""
            select p from BlogPostEntity p
            where p.published = true
              and (:tag = '' or concat(',', lower(coalesce(p.tags, '')), ',') like concat('%,', lower(:tag), ',%'))
              and (:categoryId is null or p.categoryId = :categoryId)
              and (:feature = '' or concat(',', coalesce(p.features, ''), ',') like concat('%,', :feature, ',%'))
            order by p.publishedAt desc
            """)
    Page<BlogPostEntity> findPublished(@Param("tag") String tag, @Param("categoryId") UUID categoryId,
            @Param("feature") String feature, Pageable pageable);

    // Admin list, drafts included. uncategorised: only posts with no category; else categoryId null = any.
    // feature: a feature key, 'none' for posts about no feature, or '' for any.
    @Query("""
            select p from BlogPostEntity p
            where (:uncategorised = false or p.categoryId is null)
              and (:categoryId is null or p.categoryId = :categoryId)
              and (:feature = ''
                   or (:feature = 'none' and (p.features is null or p.features = ''))
                   or concat(',', coalesce(p.features, ''), ',') like concat('%,', :feature, ',%'))
            """)
    Page<BlogPostEntity> findForAdmin(@Param("categoryId") UUID categoryId,
            @Param("uncategorised") boolean uncategorised, @Param("feature") String feature, Pageable pageable);

    // [features, published] of every post about at least one feature, for counting posts per feature.
    @Query("select p.features, p.published from BlogPostEntity p where p.features is not null and p.features <> ''")
    java.util.List<Object[]> featureRows();
}
