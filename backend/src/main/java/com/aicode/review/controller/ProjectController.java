package com.aicode.review.controller;

import com.aicode.review.entity.Project;
import com.aicode.review.entity.Review;
import com.aicode.review.repository.ProjectRepository;
import com.aicode.review.security.UserPrincipal;
import com.aicode.review.service.ReviewOrchestrationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/projects")
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectRepository projectRepository;
    private final com.aicode.review.service.FileStorageService fileStorageService;
    private final ReviewOrchestrationService reviewOrchestrationService;

    /** Upload a single Java file or a ZIP of a project, then run the full review pipeline. */
    @PostMapping(value = "/upload", consumes = "multipart/form-data")
    public ResponseEntity<Review> uploadAndReview(@AuthenticationPrincipal UserPrincipal principal,
                                                   @RequestParam("file") MultipartFile file,
                                                   @RequestParam(value = "projectName", required = false) String projectName) throws Exception {

        String storagePath = fileStorageService.storeUpload(file, principal.getId());
        String uploadType = file.getOriginalFilename() != null && file.getOriginalFilename().toLowerCase().endsWith(".zip")
                ? "ZIP" : "SINGLE_FILE";

        Project project = Project.builder()
                .userId(principal.getId())
                .projectName(projectName != null && !projectName.isBlank() ? projectName : file.getOriginalFilename())
                .uploadType(uploadType)
                .storagePath(storagePath)
                .build();
        project = projectRepository.save(project);

        Review review = reviewOrchestrationService.runFullReview(project);
        return ResponseEntity.ok(review);
    }

    /** Paste a code snippet directly (from the online editor) and run the full review pipeline. */
    @PostMapping("/snippet")
    public ResponseEntity<Review> submitSnippet(@AuthenticationPrincipal UserPrincipal principal,
                                                 @RequestBody Map<String, String> body) throws Exception {
        String code = body.getOrDefault("code", "");
        String fileName = body.getOrDefault("fileName", "Snippet.java");
        String projectName = body.getOrDefault("projectName", "Untitled Snippet");

        String storagePath = fileStorageService.storeSnippet(code, fileName, principal.getId());

        Project project = Project.builder()
                .userId(principal.getId())
                .projectName(projectName)
                .uploadType("SNIPPET")
                .storagePath(storagePath)
                .build();
        project = projectRepository.save(project);

        Review review = reviewOrchestrationService.runFullReview(project);
        return ResponseEntity.ok(review);
    }

    @GetMapping
    public ResponseEntity<List<Project>> listProjects(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(projectRepository.findByUserIdOrderByCreatedAtDesc(principal.getId()));
    }
}
