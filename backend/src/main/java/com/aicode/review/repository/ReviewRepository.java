package com.aicode.review.repository;

import com.aicode.review.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReviewRepository extends JpaRepository<Review, Long> {
    List<Review> findByProjectIdOrderByCreatedAtDesc(Long projectId);
}
