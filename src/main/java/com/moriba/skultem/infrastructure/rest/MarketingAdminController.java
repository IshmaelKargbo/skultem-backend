package com.moriba.skultem.infrastructure.rest;

import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.moriba.skultem.application.dto.BlogPostDTO;
import com.moriba.skultem.application.dto.ContactMessageDTO;
import com.moriba.skultem.application.dto.TestimonialDTO;
import com.moriba.skultem.application.services.BlogPostService;
import com.moriba.skultem.application.services.ContactMessageService;
import com.moriba.skultem.application.services.TestimonialService;
import com.moriba.skultem.infrastructure.rest.dto.ApiResponse;
import com.moriba.skultem.infrastructure.rest.dto.SaveBlogPostDTO;
import com.moriba.skultem.infrastructure.rest.dto.SaveTestimonialDTO;
import com.moriba.skultem.infrastructure.rest.dto.UpdateContactStatusDTO;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

// The system admin's side of the marketing site's content. The site itself reads it through
// PublicMarketingController.
@RestController
@RequestMapping("/api/v1/marketing")
@PreAuthorize("@permissionService.hasPlatformPermission('MARKETING')")
@RequiredArgsConstructor
public class MarketingAdminController {

    private final TestimonialService testimonialService;
    private final com.moriba.skultem.application.services.MarketingVideoService videoService;
    private final BlogPostService blogPostService;
    private final com.moriba.skultem.application.services.BlogCategoryService blogCategoryService;
    private final com.moriba.skultem.application.services.BlogFeatureService blogFeatureService;
    private final ContactMessageService contactMessageService;

    private static Map<String, Object> meta(Page<?> res) {
        return Map.of(
                "page", res.getNumber() + 1,
                "size", res.getSize(),
                "count", res.getTotalElements(),
                "pages", res.getTotalPages());
    }

    // ---- Testimonials ----

    @GetMapping("/testimonials")
    public ApiResponse<List<TestimonialDTO>> listTestimonials(
            @RequestParam(defaultValue = "10") Integer size, @RequestParam(defaultValue = "1") Integer page) {
        var res = testimonialService.list(page, size);
        return new ApiResponse<>("success", 200, "Testimonials fetched successfully", res.getContent(), meta(res));
    }

    @PostMapping("/testimonials")
    public ApiResponse<TestimonialDTO> createTestimonial(@Valid @RequestBody SaveTestimonialDTO param) {
        return new ApiResponse<>("success", 200, "Testimonial created successfully", testimonialService.create(param));
    }

    // The author's photo (multipart "photo"); returns its URL for the testimonial's photoUrl.
    @PostMapping(value = "/testimonials/photo", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<Map<String, String>> uploadTestimonialPhoto(
            @org.springframework.web.bind.annotation.RequestPart("photo") org.springframework.web.multipart.MultipartFile photo) {
        return new ApiResponse<>("success", 200, "Photo uploaded successfully",
                Map.of("url", testimonialService.uploadPhoto(photo)));
    }

    @PutMapping("/testimonials/{id}")
    public ApiResponse<TestimonialDTO> updateTestimonial(@PathVariable String id,
            @Valid @RequestBody SaveTestimonialDTO param) {
        return new ApiResponse<>("success", 200, "Testimonial updated successfully",
                testimonialService.update(id, param));
    }

    @DeleteMapping("/testimonials/{id}")
    public ApiResponse<Object> deleteTestimonial(@PathVariable String id) {
        testimonialService.delete(id);
        return new ApiResponse<>("success", 200, "Testimonial deleted successfully", null);
    }

    // ---- Videos (YouTube) ----

    @GetMapping("/videos")
    public ApiResponse<List<com.moriba.skultem.application.dto.MarketingVideoDTO>> listVideos(
            @RequestParam(defaultValue = "10") Integer size, @RequestParam(defaultValue = "1") Integer page) {
        var res = videoService.list(page, size);
        return new ApiResponse<>("success", 200, "Videos fetched successfully", res.getContent(), meta(res));
    }

    @PostMapping("/videos")
    public ApiResponse<com.moriba.skultem.application.dto.MarketingVideoDTO> createVideo(
            @Valid @RequestBody com.moriba.skultem.infrastructure.rest.dto.SaveMarketingVideoDTO param) {
        return new ApiResponse<>("success", 200, "Video added successfully", videoService.create(param));
    }

    @PutMapping("/videos/{id}")
    public ApiResponse<com.moriba.skultem.application.dto.MarketingVideoDTO> updateVideo(@PathVariable String id,
            @Valid @RequestBody com.moriba.skultem.infrastructure.rest.dto.SaveMarketingVideoDTO param) {
        return new ApiResponse<>("success", 200, "Video updated successfully", videoService.update(id, param));
    }

    @DeleteMapping("/videos/{id}")
    public ApiResponse<Object> deleteVideo(@PathVariable String id) {
        videoService.delete(id);
        return new ApiResponse<>("success", 200, "Video deleted successfully", null);
    }

    // ---- Blog ----

    // ---- Blog categories ----

    @GetMapping("/blog/categories")
    public ApiResponse<List<com.moriba.skultem.application.dto.BlogCategoryDTO>> listCategories() {
        return new ApiResponse<>("success", 200, "Blog categories fetched successfully", blogCategoryService.list());
    }

    @PostMapping("/blog/categories")
    public ApiResponse<com.moriba.skultem.application.dto.BlogCategoryDTO> createCategory(
            @Valid @RequestBody com.moriba.skultem.infrastructure.rest.dto.SaveBlogCategoryDTO param) {
        return new ApiResponse<>("success", 200, "Category created successfully", blogCategoryService.create(param));
    }

    @PutMapping("/blog/categories/{id}")
    public ApiResponse<com.moriba.skultem.application.dto.BlogCategoryDTO> updateCategory(@PathVariable String id,
            @Valid @RequestBody com.moriba.skultem.infrastructure.rest.dto.SaveBlogCategoryDTO param) {
        return new ApiResponse<>("success", 200, "Category updated successfully", blogCategoryService.update(id, param));
    }

    // Its posts stay, uncategorised.
    @DeleteMapping("/blog/categories/{id}")
    public ApiResponse<Object> deleteCategory(@PathVariable String id) {
        blogCategoryService.delete(id);
        return new ApiResponse<>("success", 200, "Category deleted successfully", null);
    }

    // ---- Blog features (a fixed list: the core features and the installable modules) ----

    @GetMapping("/blog/features")
    public ApiResponse<List<com.moriba.skultem.application.dto.BlogFeatureDTO>> listFeatures() {
        return new ApiResponse<>("success", 200, "Blog features fetched successfully", blogFeatureService.list());
    }

    // The features a post seems to be about, from its words - for the editor's Suggest button. Nothing is saved.
    @PostMapping("/blog/features/suggest")
    public ApiResponse<List<String>> suggestFeatures(@RequestBody SaveBlogPostDTO param) {
        return new ApiResponse<>("success", 200, "Features suggested",
                com.moriba.skultem.application.services.BlogFeatureService.suggest(param.title(), param.excerpt(),
                        param.tags() == null ? null : String.join(",", param.tags()), param.content()));
    }

    // ---- Blog posts ----

    // category: a category id, "none" for uncategorised posts, or left out for all. feature: a feature key, or
    // "none" for posts about no feature.
    @GetMapping("/blog")
    public ApiResponse<List<BlogPostDTO>> listPosts(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String feature,
            @RequestParam(defaultValue = "10") Integer size, @RequestParam(defaultValue = "1") Integer page) {
        var res = blogPostService.list(page, size, category, feature);
        return new ApiResponse<>("success", 200, "Blog posts fetched successfully", res.getContent(), meta(res));
    }

    @GetMapping("/blog/slug-available")
    public ApiResponse<Boolean> slugAvailable(@RequestParam String slug,
            @RequestParam(required = false) String excludeId) {
        return new ApiResponse<>("success", 200, "Slug checked", blogPostService.slugAvailable(slug, excludeId));
    }

    @GetMapping("/blog/{id}")
    public ApiResponse<BlogPostDTO> getPost(@PathVariable String id) {
        return new ApiResponse<>("success", 200, "Blog post fetched successfully", blogPostService.get(id));
    }

    @PostMapping("/blog")
    public ApiResponse<BlogPostDTO> createPost(@Valid @RequestBody SaveBlogPostDTO param) {
        return new ApiResponse<>("success", 200, "Blog post created successfully", blogPostService.create(param));
    }

    // One photo per call (multipart "image"); returns its URL for the post's photos.
    @PostMapping(value = "/blog/images", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<Map<String, String>> uploadPostImage(
            @org.springframework.web.bind.annotation.RequestPart("image") org.springframework.web.multipart.MultipartFile image) {
        return new ApiResponse<>("success", 200, "Photo uploaded successfully",
                Map.of("url", blogPostService.uploadImage(image)));
    }

    @PutMapping("/blog/{id}")
    public ApiResponse<BlogPostDTO> updatePost(@PathVariable String id, @Valid @RequestBody SaveBlogPostDTO param) {
        return new ApiResponse<>("success", 200, "Blog post updated successfully", blogPostService.update(id, param));
    }

    @DeleteMapping("/blog/{id}")
    public ApiResponse<Object> deletePost(@PathVariable String id) {
        blogPostService.delete(id);
        return new ApiResponse<>("success", 200, "Blog post deleted successfully", null);
    }

    // ---- Contact messages ----

    @GetMapping("/contact")
    public ApiResponse<List<ContactMessageDTO>> listMessages(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "10") Integer size, @RequestParam(defaultValue = "1") Integer page) {
        var res = contactMessageService.list(page, size, status);
        return new ApiResponse<>("success", 200, "Messages fetched successfully", res.getContent(), meta(res));
    }

    @GetMapping("/contact/unread")
    public ApiResponse<Long> unreadMessages() {
        return new ApiResponse<>("success", 200, "Unread messages counted", contactMessageService.countNew());
    }

    @PatchMapping("/contact/{id}/status")
    public ApiResponse<ContactMessageDTO> updateMessageStatus(@PathVariable String id,
            @Valid @RequestBody UpdateContactStatusDTO param) {
        return new ApiResponse<>("success", 200, "Message updated successfully",
                contactMessageService.updateStatus(id, param.status()));
    }

    @DeleteMapping("/contact/{id}")
    public ApiResponse<Object> deleteMessage(@PathVariable String id) {
        contactMessageService.delete(id);
        return new ApiResponse<>("success", 200, "Message deleted successfully", null);
    }
}
