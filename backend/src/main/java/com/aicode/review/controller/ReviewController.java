package com.aicode.review.controller;

import com.aicode.review.dto.ReviewFindingDto;
import com.aicode.review.dto.ReviewResponse;
import com.aicode.review.entity.Project;
import com.aicode.review.entity.Review;
import com.aicode.review.entity.ReviewFinding;
import com.aicode.review.exception.ApiException;
import com.aicode.review.repository.ProjectRepository;
import com.aicode.review.repository.ReviewFindingRepository;
import com.aicode.review.repository.ReviewRepository;
import com.aicode.review.security.UserPrincipal;
import com.aicode.review.service.PdfReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/reviews")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewRepository reviewRepository;
    private final ReviewFindingRepository reviewFindingRepository;
    private final ProjectRepository projectRepository;
    private final PdfReportService pdfReportService;

    /** All reviews belonging to the current user, newest first. Supports optional search/filter. */
    @GetMapping
    public ResponseEntity<List<ReviewResponse>> listReviews(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Integer minScore,
            @RequestParam(required = false) Integer maxScore) {

        List<Project> userProjects = projectRepository.findByUserIdOrderByCreatedAtDesc(principal.getId());

        List<ReviewResponse> responses = userProjects.stream()
                .flatMap(p -> reviewRepository.findByProjectIdOrderByCreatedAtDesc(p.getId()).stream()
                        .map(r -> toResponse(r, p, false)))
                .filter(r -> search == null || search.isBlank()
                        || r.getProjectName().toLowerCase().contains(search.toLowerCase())
                        || (r.getSummary() != null && r.getSummary().toLowerCase().contains(search.toLowerCase())))
                .filter(r -> minScore == null || r.getReviewScore() >= minScore)
                .filter(r -> maxScore == null || r.getReviewScore() <= maxScore)
                .sorted(Comparator.comparing(ReviewResponse::getCreatedAt).reversed())
                .toList();

        return ResponseEntity.ok(responses);
    }

    @GetMapping("/{reviewId}")
    public ResponseEntity<ReviewResponse> getReview(@AuthenticationPrincipal UserPrincipal principal,
                                                     @PathVariable Long reviewId) {
        Review review = getOwnedReview(principal.getId(), reviewId);
        Project project = projectRepository.findById(review.getProjectId())
                .orElseThrow(() -> new ApiException("Project not found", HttpStatus.NOT_FOUND));
        return ResponseEntity.ok(toResponse(review, project, true));
    }

    @DeleteMapping("/{reviewId}")
    public ResponseEntity<?> deleteReview(@AuthenticationPrincipal UserPrincipal principal,
                                           @PathVariable Long reviewId) {
        Review review = getOwnedReview(principal.getId(), reviewId);
        reviewFindingRepository.deleteByReviewId(review.getId());
        reviewRepository.delete(review);
        return ResponseEntity.ok().body("Review deleted");
    }

    @GetMapping("/{reviewId}/export/pdf")
    public ResponseEntity<FileSystemResource> exportPdf(@AuthenticationPrincipal UserPrincipal principal,
                                                          @PathVariable Long reviewId) throws Exception {
        Review review = getOwnedReview(principal.getId(), reviewId);
        Project project = projectRepository.findById(review.getProjectId())
                .orElseThrow(() -> new ApiException("Project not found", HttpStatus.NOT_FOUND));
        List<ReviewFinding> findings = reviewFindingRepository.findByReviewId(reviewId);

        String pdfPath = pdfReportService.generatePdf(project.getProjectName(), review, findings, principal.getUser().getName());
        File pdfFile = new File(pdfPath);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + pdfFile.getName())
                .body(new FileSystemResource(pdfFile));
    }

    private Review getOwnedReview(Long userId, Long reviewId) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ApiException("Review not found", HttpStatus.NOT_FOUND));
        Project project = projectRepository.findById(review.getProjectId())
                .orElseThrow(() -> new ApiException("Project not found", HttpStatus.NOT_FOUND));
        if (!project.getUserId().equals(userId)) {
            throw new ApiException("You do not have access to this review", HttpStatus.FORBIDDEN);
        }
        return review;
    }

    private ReviewResponse toResponse(Review review, Project project, boolean includeFindings) {
        List<ReviewFindingDto> findingDtos = includeFindings
                ? reviewFindingRepository.findByReviewId(review.getId()).stream()
                    .map(f -> new ReviewFindingDto(f.getSeverity(), f.getIssue(), f.getExplanation(),
                            f.getSuggestion(), f.getFileName(), f.getLineNumber(), f.getSource()))
                    .toList()
                : List.of();

        return new ReviewResponse(
                review.getId(),
                project.getId(),
                project.getProjectName(),
                review.getReviewScore(),
                review.getSummary(),
                review.getNumClasses(),
                review.getNumMethods(),
                review.getLinesOfCode(),
                review.getAverageMethodLength(),
                review.getCyclomaticComplexity(),
                review.getMaintainabilityIndex(),
                review.getCreatedAt(),
                findingDtos
        );
    }
}