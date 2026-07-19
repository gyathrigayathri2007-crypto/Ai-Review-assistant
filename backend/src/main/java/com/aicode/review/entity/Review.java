package com.aicode.review.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "reviews")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long projectId;

    /** 0-100 overall quality score */
    private Integer reviewScore;

    @Column(length = 4000)
    private String summary;

    // ---- complexity metrics ----
    private Integer numClasses;
    private Integer numMethods;
    private Integer linesOfCode;
    private Double averageMethodLength;
    private Double cyclomaticComplexity;
    private Double maintainabilityIndex;

    @Column(length = 2000)
    private String aiRawResponse;

    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
