package com.moriba.skultem.application.services;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.moriba.skultem.application.dto.BlogFeatureDTO;
import com.moriba.skultem.application.error.RuleException;
import com.moriba.skultem.domain.vo.FeatureModule;
import com.moriba.skultem.infrastructure.persistence.jpa.BlogPostJpaRepository;

import lombok.RequiredArgsConstructor;

// The product features a blog post can be about: the core features every school has (see FeatureModule's javadoc)
// followed by every installable module. A fixed list, so there is nothing to manage; a new FeatureModule shows up
// here on its own. Posts store the keys (BlogPostEntity.features).
@Service
@RequiredArgsConstructor
public class BlogFeatureService {

    public static final int MAX_PER_POST = 10;

    private static final String CORE = "Core";

    private record Feature(String key, String label, String group, String description, boolean module) {
    }

    // Keys must stay stable once posts use them, and must not clash with a module's key.
    private static final List<Feature> CORE_FEATURES = List.of(
            new Feature("students", "Students & Enrollment", CORE,
                    "Student records, admissions and enrollment into classes.", false),
            new Feature("promotions", "Student Promotions", CORE,
                    "Move students up to their next class at the end of the year.", false),
            new Feature("attendance", "Student Attendance", CORE,
                    "Take daily attendance and follow up on absent students.", false),
            new Feature("fees", "Fees & Payments", CORE,
                    "Fee structures, payments, receipts and outstanding balances.", false),
            new Feature("transactions", "Transactions & Student Ledger", CORE,
                    "Every charge, payment and discount on each student's account, term by term.", false),
            new Feature("classes", "Classes, Sections & Streams", CORE,
                    "Organise the school into classes, sections and streams.", false),
            new Feature("teachers-and-parents", "Teachers & Parents", CORE,
                    "Teacher and parent accounts, linked to their classes and children.", false),
            new Feature("parent-portal", "Parent Portal", CORE,
                    "Parents follow their children's attendance, grades, report cards and fees.", false),
            new Feature("subjects", "Subjects", CORE,
                    "The subjects taught and who teaches them.", false),
            new Feature("academic-years", "Academic Year & Terms", CORE,
                    "Set up the academic year and its terms.", false),
            new Feature("calendar", "Events & Calendar", CORE,
                    "School events, holidays and the academic calendar in one place.", false),
            new Feature("exam-office", "Exam Office", CORE,
                    "Collect teachers' marks, approve grades and keep the grade book.", false),
            new Feature("leader-board", "Leader Board", CORE,
                    "Rank each class by performance and see which students are rising or slipping.", false),
            new Feature("users-and-roles", "Users & Roles", CORE,
                    "Staff accounts and what each role can see and do.", false),
            new Feature("security", "Security & Audit Logs", CORE,
                    "Who did what and when, and which devices are signed in.", false),
            new Feature("dashboard", "Dashboard & Notifications", CORE,
                    "The school at a glance, and notifications for what needs attention.", false),
            new Feature("school-settings", "School Settings", CORE,
                    "The school's profile, branding and preferences.", false),
            new Feature("modules", "Modules", CORE,
                    "Add the modules a school needs, when it needs them.", false),
            new Feature("mobile-app", "Mobile App", CORE,
                    "Skultem on parents' and teachers' phones, even offline.", false));

    private static final Map<String, Feature> CATALOG = new LinkedHashMap<>();

    static {
        CORE_FEATURES.forEach(f -> CATALOG.put(f.key(), f));
        Arrays.stream(FeatureModule.values()).forEach(m -> CATALOG.put(m.key(),
                new Feature(m.key(), m.label(), m.category().label(), m.description(), true)));
    }

    private final BlogPostJpaRepository posts;

    // Admin: every feature, with how many posts (and published posts) are about it.
    public List<BlogFeatureDTO> list() {
        Map<String, long[]> counts = new HashMap<>();
        for (Object[] row : posts.featureRows()) {
            boolean published = Boolean.TRUE.equals(row[1]);
            for (String key : split((String) row[0])) {
                long[] n = counts.computeIfAbsent(key, k -> new long[2]);
                n[0]++;
                if (published) n[1]++;
            }
        }
        return CATALOG.values().stream().map(f -> {
            long[] n = counts.getOrDefault(f.key(), new long[2]);
            return new BlogFeatureDTO(f.key(), f.label(), f.group(), f.description(), f.module(), n[0], n[1]);
        }).toList();
    }

    // Public: every feature the platform has, for the marketing site's feature dropdown, each with its published
    // post count (0 = nothing to read yet). Drafts are never counted here: postCount is the published count too.
    public List<BlogFeatureDTO> listPublic() {
        return list().stream().map(f -> new BlogFeatureDTO(f.key(), f.label(), f.group(), f.description(),
                f.module(), f.publishedCount(), f.publishedCount())).toList();
    }

    // Only features with at least one published post.
    public List<BlogFeatureDTO> listPublished() {
        return listPublic().stream().filter(f -> f.publishedCount() > 0).toList();
    }

    // The keys a post is being saved with, cleaned and checked: an unknown key is refused. Null for none.
    public String normalize(List<String> keys) {
        if (keys == null) return null;
        var clean = keys.stream().filter(k -> k != null && !k.isBlank())
                .map(k -> k.trim().toLowerCase(Locale.ROOT)).distinct().toList();
        if (clean.size() > MAX_PER_POST) {
            throw new RuleException("A post can be about at most " + MAX_PER_POST + " features");
        }
        var unknown = clean.stream().filter(k -> !CATALOG.containsKey(k)).toList();
        if (!unknown.isEmpty()) {
            throw new RuleException("Unknown feature: " + String.join(", ", unknown));
        }
        return clean.isEmpty() ? null : String.join(",", clean);
    }

    // ---- Suggestions: which features a post is about, from the words it uses ----

    // Words that point to each feature, as regular expressions matched on whole words, case ignored. Kept
    // specific on purpose ("classes", not "class", which is also "world-class"): a wrong guess is worse than none.
    private static final Map<String, java.util.regex.Pattern> KEYWORDS = new LinkedHashMap<>();

    private static void words(String key, String regex) {
        KEYWORDS.put(key, java.util.regex.Pattern.compile("\\b(?:" + regex + ")\\b",
                java.util.regex.Pattern.CASE_INSENSITIVE | java.util.regex.Pattern.UNICODE_CASE));
    }

    static {
        words("students", "students? records?|enrol(?:l)?(?:ment|ments|ing|led)?|admissions?|new intake");
        words("attendance", "attendance|absent(?:ees?|eeism)?|roll call|late(?:ness)? (?:students?|pupils?)");
        words("fees", "fees?|school fees|tuition|payments?|receipts?|arrears|outstanding balances?|bursar");
        words("classes", "classes|class lists?|sections|streams|class teachers?");
        words("promotions", "promot(?:e|ed|ing|ion|ions) (?:students?|pupils?)|student promotions?|class promotions?|repeaters?");
        words("transactions", "transactions?|student ledgers?|ledgers?|statements? of account|account statements?");
        words("teachers-and-parents", "parent accounts?|teacher accounts?|teachers and parents|parents and teachers");
        words("parent-portal", "parent portal|parents? app|parents can (?:see|view|check|follow|track)");
        words("calendar", "school events?|holidays?|school calendar|events calendar");
        words("exam-office", "exam office|exams? officers?|grade approval|grade ?book|mark sheets?|marks submissions?");
        words("leader-board", "leader ?boards?|top (?:students?|performers?)|class rankings?|best performing students?");
        words("security", "audit (?:logs?|trails?)|login sessions?|security|two-factor|2fa|data protection");
        words("modules", "modules|add-ons?");
        words("mobile-app", "mobile app|android|iphone|ios app|offline");
        words("subjects", "subjects|subject teachers?");
        words("academic-years", "academic years?|academic calendar|school terms?|new term|term dates");
        words("users-and-roles", "user roles?|roles and permissions|permissions|user accounts?|access control");
        words("dashboard", "dashboards?|notifications?");
        words("school-settings", "school settings|school profile|school branding|school logo");
        words("grading", "grad(?:es|ing)|assessments?|marks|scores|continuous assessment|test results|exam results|grade scale");
        words("report-cards", "report cards?|report sheets?|terminal reports?|end of term reports?|result sheets?");
        words("curriculum", "curriculum|curricula|schemes? of work|lesson plans?|syllabus");
        words("behaviour", "behaviou?rs?|discipline|misconduct");
        words("external-exams", "npse|bece|wassce|waec|external exams?|national exams?|public exams?");
        words("timetable", "time-?tables?|time tables?|class schedules?");
        words("expenses", "expenses?|expenditures?|spending|budgets?");
        words("payroll", "payroll|salar(?:y|ies)|payslips?|pay slips?|wages?");
        words("staff-hr", "staff attendance|clock(?:-| )?in|clock(?:-| )?out|leave requests?|human resources?|hr|staff records?");
        words("communication", "announcements?|notice ?board|broadcasts?|sms|bulk messages?|communicat(?:e|ion|ing) with parents");
        words("whatsapp-assistant", "whatsapp|skully");
        words("id-cards", "id cards?|identity cards?|student cards?|staff cards?");
        words("athletic-houses", "athletic houses?|sports? houses?|inter-?house|house points|sports day");
        words("materials-and-supplies", "uniforms?|school supplies|materials and supplies|inventory|stock|textbook sales");
        words("library", "librar(?:y|ies|ian)|borrow(?:ed|ing)? books|book loans?|overdue books");
        words("health-care", "sick bay|school nurse|health care|healthcare|clinic|medical records?|first aid");
        words("analytics", "analytics|school data|data-driven|performance trends");
    }

    // The feature keys a post seems to be about, in catalog order, at most MAX_PER_POST. A word in the title,
    // excerpt or tags is enough; in the body it must come up at least twice, so a passing mention doesn't count.
    // The body may be HTML.
    public static List<String> suggest(String title, String excerpt, String tags, String content) {
        String head = String.join(" \n ", nz(title), nz(excerpt), nz(tags).replace(',', ' ').replace('-', ' '));
        String body = nz(content).replaceAll("<[^>]*>", " ").replace("&amp;", "&").replace("&nbsp;", " ");
        Map<String, Integer> score = new LinkedHashMap<>();
        KEYWORDS.forEach((key, pattern) -> {
            int inHead = count(pattern, head);
            int inBody = count(pattern, body);
            if (inHead > 0 || inBody >= 2) score.put(key, inHead * 3 + inBody);
        });
        var top = score.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(MAX_PER_POST).map(Map.Entry::getKey).toList();
        return CATALOG.keySet().stream().filter(top::contains).toList();
    }

    private static int count(java.util.regex.Pattern p, String text) {
        var m = p.matcher(text);
        int n = 0;
        while (m.find()) n++;
        return n;
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    // A ?feature=<key> filter, ready for the repository's whole-item match: "" for no filter, "none" (admin) for
    // posts about no feature.
    public static String filter(String key) {
        return key == null ? "" : key.trim().toLowerCase(Locale.ROOT);
    }

    // A post's stored keys as key + label, in catalog order. Keys no longer in the catalog are left out.
    public List<BlogFeatureDTO.Ref> refs(String stored) {
        var keys = split(stored);
        List<BlogFeatureDTO.Ref> refs = new ArrayList<>();
        CATALOG.values().stream().filter(f -> keys.contains(f.key()))
                .forEach(f -> refs.add(new BlogFeatureDTO.Ref(f.key(), f.label())));
        return refs;
    }

    private static List<String> split(String stored) {
        return stored == null || stored.isBlank() ? List.of() : Arrays.asList(stored.split(","));
    }
}
