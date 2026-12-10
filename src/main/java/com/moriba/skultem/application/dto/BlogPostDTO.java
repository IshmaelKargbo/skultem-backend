package com.moriba.skultem.application.dto;

import java.time.Instant;
import java.util.List;

// content is null in list views (BlogPostService.summary) - only the single-post read carries the body.
public record BlogPostDTO(String id, String title, String slug, String excerpt, String content,
        String coverImageUrl, List<String> images, String authorName, List<String> tags, boolean published, Instant publishedAt,
        Instant createdAt, Instant updatedAt,
        // The post's category, or all null when it has none.
        String categoryId, String categoryName, String categorySlug,
        // The product features it is about (BlogFeatureService), in catalog order; empty for none.
        List<BlogFeatureDTO.Ref> features) {
}
