package com.moriba.skultem.application.dto;

// A product feature blog posts can be about. key: stable, URL-friendly (a module's key, e.g. "report-cards", or a
// core feature's, e.g. "fees"). group: what the feature sits under ("Core", "Academics", "Finance", ...).
// module: true for an installable module, false for a core feature every school has.
// postCount: every post about it, drafts included (admin); publishedCount: the ones the marketing site shows.
public record BlogFeatureDTO(String key, String label, String group, String description, boolean module,
        long postCount, long publishedCount) {

    // The short form carried on each post.
    public record Ref(String key, String label) {
    }
}
