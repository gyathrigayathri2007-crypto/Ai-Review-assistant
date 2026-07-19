package com.aicode.review.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "review_findings")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReviewFinding {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long reviewId;

    /** CRITICAL, HIGH, MEDIUM, LOW, INFO */
    @Column(nullable = false)
    private String severity;

    @Column(nullable = false, length = 500)
    private String issue;

    @Column(length = 2000)
    private String explanation;

    @Column(length = 2000)
    private String suggestion;

    private String fileName;

    private Integer lineNumber;

    /** STATIC_ANALYSIS or AI */
    @Builder.Default
    private String source = "STATIC_ANALYSIS";
}
