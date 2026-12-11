-- Skultem can waive a school's platform fee for the first term of one academic year (e.g. a school that joined
-- mid-way, or as an onboarding deal). Holds the academic year the waiver is for; null = no waiver. Scoped to one
-- year so it never silently carries into the next: the next year's platform fee is seeded in full.
ALTER TABLE public.platform_settings
    ADD COLUMN first_term_exempt_year_id character varying(255);
