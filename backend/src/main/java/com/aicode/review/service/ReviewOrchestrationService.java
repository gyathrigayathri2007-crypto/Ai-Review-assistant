package com.aicode.review.service;

import com.aicode.review.entity.Project;
import com.aicode.review.entity.Review;
import com.aicode.review.entity.ReviewFinding;
import com.aicode.review.repository.ProjectRepository;
import com.aicode.review.repository.ReviewFindingRepository;
import com.aicode.review.repository.ReviewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Orchestrates the full analysis pipeline for a project:
 *  1. Collect the java files (handles single files, snippets, or extracted ZIPs)
 *  2. Run Checkstyle + PMD static analysis
 *  3. Compute complexity metrics
 *  4. Run the AI review
 *  5. Merge everything into a Review + ReviewFinding records and persist
 */
@Service
@RequiredArgsConstructor
public class ReviewOrchestrationService {

    private final FileStorageService fileStorageService;
    private final StaticAnalysisService staticAnalysisService;
    private final ComplexityAnalysisService complexityAnalysisService;
    private final AiReviewService aiReviewService;
    private final ProjectRepository projectRepository;
    private final ReviewRepository reviewRepository;
    private final ReviewFindingRepository reviewFindingRepository;

    @Transactional
    public Review runFullReview(Project project) throws Exception {
        List<File> javaFiles = fileStorageService.collectJavaFiles(project.getStoragePath());

        List<ReviewFinding> allFindings = new ArrayList<>();
        allFindings.addAll(staticAnalysisService.runCheckstyle(javaFiles));
        allFindings.addAll(staticAnalysisService.runPmd(javaFiles));

        ComplexityAnalysisService.Metrics metrics = complexityAnalysisService.analyze(javaFiles);

        AiReviewService.AiReviewResult aiResult = aiReviewService.reviewCode(javaFiles);
        allFindings.addAll(aiResult.findings());

        int overallScore = computeOverallScore(aiResult.qualityScore(), allFindings, metrics);

        Review review = Review.builder()
                .projectId(project.getId())
                .reviewScore(overallScore)
                .summary(aiResult.summary())
                .numClasses(metrics.numClasses())
                .numMethods(metrics.numMethods())
                .linesOfCode(metrics.linesOfCode())
                .averageMethodLength(metrics.averageMethodLength())
                .cyclomaticComplexity(metrics.cyclomaticComplexity())
                .maintainabilityIndex(metrics.maintainabilityIndex())
                .aiRawResponse(aiResult.rawResponse())
                .build();

        review = reviewRepository.save(review);

        Long reviewId = review.getId();
        for (ReviewFinding f : allFindings) {
            f.setReviewId(reviewId);
        }
        reviewFindingRepository.saveAll(allFindings);

        return review;
    }

    private int computeOverallScore(int aiScore, List<ReviewFinding> findings, ComplexityAnalysisService.Metrics metrics) {
        if (aiScore > 0) {
            return aiScore;
        }
        // Fallback scoring if AI is not configured: start at 100, deduct per finding severity
        int score = 100;
        for (ReviewFinding f : findings) {
            score -= switch (f.getSeverity()) {
                case "CRITICAL" -> 8;
                case "HIGH" -> 5;
                case "MEDIUM" -> 3;
                case "LOW" -> 1;
                default -> 0;
            };
        }
        return Math.max(0, Math.min(100, score));
    }
}
