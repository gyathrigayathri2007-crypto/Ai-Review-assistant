package com.aicode.review.service;

import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lightweight, dependency-free complexity metrics calculator.
 * It uses pattern-based heuristics (not a full AST) to stay fast and simple:
 * good enough for a quality dashboard, not a replacement for a real
 * static-analysis-grade complexity tool.
 *
 * For a more precise implementation, swap this out for JavaParser's
 * symbol-resolved AST as noted in the project's optional bonus features.
 */
@Service
public class ComplexityAnalysisService {

    private static final Pattern CLASS_PATTERN =
            Pattern.compile("\\b(class|interface|enum|record)\\s+\\w+");
    private static final Pattern METHOD_PATTERN =
            Pattern.compile("(public|private|protected)\\s+[\\w<>\\[\\],\\s]+\\s+\\w+\\s*\\([^;]*?\\)\\s*\\{");
    private static final Pattern DECISION_POINT_PATTERN =
            Pattern.compile("\\b(if|for|while|case|catch|&&|\\|\\|)\\b");

    public record Metrics(
            int numClasses,
            int numMethods,
            int linesOfCode,
            double averageMethodLength,
            double cyclomaticComplexity,
            double maintainabilityIndex
    ) {}

    public Metrics analyze(List<File> javaFiles) {
        int totalClasses = 0;
        int totalMethods = 0;
        int totalLoc = 0;
        int totalDecisionPoints = 0;

        for (File file : javaFiles) {
            try {
                String content = Files.readString(file.toPath());
                String stripped = stripComments(content);

                totalClasses += countMatches(CLASS_PATTERN, stripped);

                Matcher methodMatcher = METHOD_PATTERN.matcher(stripped);
                int methodsInFile = 0;
                while (methodMatcher.find()) {
                    methodsInFile++;
                }
                totalMethods += methodsInFile;

                totalLoc += (int) stripped.lines().filter(l -> !l.isBlank()).count();
                totalDecisionPoints += countMatches(DECISION_POINT_PATTERN, stripped);
            } catch (IOException e) {
                // skip unreadable file
            }
        }

        double avgMethodLength = totalMethods > 0 ? (double) totalLoc / totalMethods : 0;
        // Cyclomatic complexity approximation: 1 + decision points, averaged per method
        double cyclomatic = totalMethods > 0
                ? 1.0 + ((double) totalDecisionPoints / totalMethods)
                : 1.0 + totalDecisionPoints;

        double maintainability = computeMaintainabilityIndex(totalLoc, cyclomatic);

        return new Metrics(
                totalClasses,
                totalMethods,
                totalLoc,
                round(avgMethodLength),
                round(cyclomatic),
                round(maintainability)
        );
    }

    /**
     * Simplified maintainability index (0-100 scale), loosely inspired by the
     * classic SEI formula but simplified to avoid needing Halstead volume:
     * MI = 100 - (0.23 * cyclomaticComplexity) - (LOC-based penalty)
     */
    private double computeMaintainabilityIndex(int loc, double cyclomatic) {
        double locPenalty = loc > 0 ? Math.log(loc) * 5 : 0;
        double mi = 100 - (cyclomatic * 2) - locPenalty;
        return Math.max(0, Math.min(100, mi));
    }

    private String stripComments(String content) {
        String noBlockComments = content.replaceAll("/\\*(?s).*?\\*/", "");
        return noBlockComments.replaceAll("//.*", "");
    }

    private int countMatches(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        int count = 0;
        while (matcher.find()) {
            count++;
        }
        return count;
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
