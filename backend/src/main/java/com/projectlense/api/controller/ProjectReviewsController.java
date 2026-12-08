package com.projectlense.api.controller;

import com.projectlense.api.dto.ProjectWorkflowDtos;
import com.projectlense.api.entity.UserEntity;
import com.projectlense.api.service.ProjectReviewService;
import com.projectlense.api.service.ProjectReviewPdfService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/projects/{projectId}/reviews")
public class ProjectReviewsController {
    private final ProjectReviewService reviews;
    private final ProjectReviewPdfService pdf;
    public ProjectReviewsController(ProjectReviewService reviews, ProjectReviewPdfService pdf) { this.reviews = reviews; this.pdf = pdf; }

    @GetMapping public List<Map<String, Object>> list(@PathVariable String projectId, Authentication authentication) {
        return reviews.list(projectId, currentUser(authentication));
    }

    @GetMapping("/summary") public Map<String, Object> summary(@PathVariable String projectId, Authentication authentication) {
        return reviews.summary(projectId, currentUser(authentication));
    }

    @GetMapping("/{recordId}/history") public List<Map<String, Object>> history(@PathVariable String projectId,
            @PathVariable Integer recordId, Authentication authentication) {
        return reviews.history(projectId, recordId, currentUser(authentication));
    }

    @GetMapping("/{recordId}/sheet") public ResponseEntity<byte[]> sheet(@PathVariable String projectId,
            @PathVariable Integer recordId, Authentication authentication) {
        byte[] content = pdf.render(projectId, recordId, currentUser(authentication));
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=project-review-" + recordId + ".pdf")
                .body(content);
    }

    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> create(@PathVariable String projectId,
                                      @Valid @RequestBody ProjectWorkflowDtos.ReviewMarkRequest request,
                                      Authentication authentication) {
        return reviews.create(projectId, request, currentUser(authentication));
    }

    @PutMapping("/{reviewId}")
    public Map<String, Object> update(@PathVariable String projectId, @PathVariable Integer reviewId,
                                      @Valid @RequestBody ProjectWorkflowDtos.ReviewMarkRequest request,
                                      Authentication authentication) {
        return reviews.update(projectId, reviewId, request, currentUser(authentication));
    }

    private static UserEntity currentUser(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserEntity user) return user;
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
    }
}
