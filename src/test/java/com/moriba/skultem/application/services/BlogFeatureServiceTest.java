package com.moriba.skultem.application.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class BlogFeatureServiceTest {

    @Test
    void wordsInTheTitleExcerptOrTagsAreEnough() {
        assertEquals(List.of("fees", "payroll"), BlogFeatureService.suggest(
                "How to run payroll without stress", "Paying salaries on time.", "fee", null));
    }

    @Test
    void aPassingMentionInTheBodyDoesNotCount() {
        var once = BlogFeatureService.suggest("Welcome", null, null, "<p>We also do <b>timetables</b>.</p>");
        assertTrue(once.isEmpty());

        var twice = BlogFeatureService.suggest("Welcome", null, null,
                "<p>Build a timetable in minutes.</p><p>Every timetable is shared with teachers.</p>");
        assertEquals(List.of("timetable"), twice);
    }

    @Test
    void theExistingWelcomePostGetsItsTaggedFeatures() {
        // The post on the dev database: tags fee, assessment, attendance; the body lists many features once each.
        var keys = BlogFeatureService.suggest("Hello! Thank you for reaching out to Skultem!",
                "Skultem is a school management platform designed to help schools simplify their daily operations.",
                "fee,assessment,attendance",
                "<p>With Skultem, schools can manage student records, attendance, assessments, report cards, school fees, "
                        + "timetables, and communication with parents—all in one place.</p>");
        assertEquals(List.of("attendance", "fees", "grading"), keys);
    }

    @Test
    void lookalikeWordsDoNotMatch() {
        // "world-class" is not "classes", "feedback" is not "fees", "graduate" is not grading.
        assertTrue(BlogFeatureService.suggest("A world-class school", "Your feedback helps every graduate.", null, null)
                .isEmpty());
    }

    @Test
    void suggestionsAreCappedAtTheMaximum() {
        String everything = "fees attendance timetable payroll library whatsapp report cards curriculum behaviour "
                + "bece expenses id cards uniforms sick bay analytics subjects dashboard";
        assertEquals(BlogFeatureService.MAX_PER_POST, BlogFeatureService.suggest(everything, null, null, null).size());
    }
}
