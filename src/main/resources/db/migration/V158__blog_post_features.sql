-- The product features a blog post is about (BlogFeatureService's catalog: the installable modules plus the
-- core features), as comma separated keys, e.g. "payroll,fees". A post can be about several; the marketing site
-- lists and filters posts by them and shows related posts on each feature's page.
ALTER TABLE marketing_blog_posts ADD COLUMN features character varying(1000);
