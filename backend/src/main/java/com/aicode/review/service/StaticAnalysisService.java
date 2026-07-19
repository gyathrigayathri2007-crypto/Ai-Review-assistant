package com.aicode.review.service;

import com.aicode.review.entity.ReviewFinding;
import com.puppycrawl.tools.checkstyle.Checker;
import com.puppycrawl.tools.checkstyle.ConfigurationLoader;
import com.puppycrawl.tools.checkstyle.PropertiesExpander;
import com.puppycrawl.tools.checkstyle.api.AuditEvent;
import com.puppycrawl.tools.checkstyle.api.AuditListener;
import com.puppycrawl.tools.checkstyle.api.Configuration;
import com.puppycrawl.tools.checkstyle.api.SeverityLevel;
import net.sourceforge.pmd.PMDConfiguration;
import net.sourceforge.pmd.PmdAnalysis;
import net.sourceforge.pmd.lang.LanguageRegistry;
import net.sourceforge.pmd.lang.rule.RulePriority;
import net.sourceforge.pmd.reporting.Report;
import net.sourceforge.pmd.reporting.RuleViolation;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Runs Checkstyle and PMD against the uploaded Java files and converts
 * their raw output into ReviewFinding records the rest of the app understands.
 *
 * Both tools are wrapped in try/catch: if a given engine fails (e.g. due to a
 * version mismatch or unparsable file) the other engine's findings are still
 * returned rather than failing the whole review.
 */
@Service
public class StaticAnalysisService {

    public List<ReviewFinding> runCheckstyle(List<File> javaFiles) {
        List<ReviewFinding> findings = new ArrayList<>();
        try {
            ClassPathResource rules = new ClassPathResource("checkstyle/rules.xml");
            Configuration config = ConfigurationLoader.loadConfiguration(
                    rules.getURL().toString(),
                    new PropertiesExpander(new Properties()));

            Checker checker = new Checker();
            checker.setModuleClassLoader(Thread.currentThread().getContextClassLoader());
            checker.configure(config);

            checker.addListener(new AuditListener() {
                @Override public void auditStarted(AuditEvent event) {}
                @Override public void auditFinished(AuditEvent event) {}
                @Override public void fileStarted(AuditEvent event) {}
                @Override public void fileFinished(AuditEvent event) {}

                @Override
                public void addError(AuditEvent event) {
                    findings.add(ReviewFinding.builder()
                            .severity(mapSeverity(event.getSeverityLevel()))
                            .issue(event.getMessage())
                            .explanation("Checkstyle rule: " + event.getModuleId())
                            .suggestion("Follow standard Java coding conventions for this rule.")
                            .fileName(new File(event.getFileName()).getName())
                            .lineNumber(event.getLine())
                            .source("STATIC_ANALYSIS")
                            .build());
                }

                @Override
                public void addException(AuditEvent event, Throwable throwable) {
                    // Skip unparsable files rather than failing the whole run
                }
            });

            checker.process(javaFiles);
            checker.destroy();
        } catch (Exception e) {
            // Log and continue - static analysis is best-effort
            System.err.println("Checkstyle analysis failed: " + e.getMessage());
        }
        return findings;
    }

    public List<ReviewFinding> runPmd(List<File> javaFiles) {
        List<ReviewFinding> findings = new ArrayList<>();
        try {
            PMDConfiguration config = new PMDConfiguration();
            config.setDefaultLanguageVersion(
                    LanguageRegistry.PMD.getLanguageVersionById("java", null));
            config.prependAuxClasspath(".");
            config.setMinimumPriority(RulePriority.LOW);

            for (File f : javaFiles) {
                config.addInputPath(f.toPath());
            }
            // Standard, widely-used PMD rulesets
            config.addRuleSet("category/java/bestpractices.xml");
            config.addRuleSet("category/java/errorprone.xml");
            config.addRuleSet("category/java/codestyle.xml");
            config.addRuleSet("category/java/design.xml");
            config.addRuleSet("category/java/performance.xml");
            config.addRuleSet("category/java/security.xml");

            try (PmdAnalysis pmd = PmdAnalysis.create(config)) {
                Report report = pmd.performAnalysisAndCollectReport();
                for (RuleViolation v : report.getViolations()) {
                    findings.add(ReviewFinding.builder()
                            .severity(mapPmdPriority(v.getRule().getPriority()))
                            .issue(v.getDescription())
                            .explanation("PMD rule: " + v.getRule().getName())
                            .suggestion("See PMD rule documentation: " + v.getRule().getName())
                            .fileName(new File(v.getFileId().getFileName()).getName())
                            .lineNumber(v.getBeginLine())
                            .source("STATIC_ANALYSIS")
                            .build());
                }
            }
        } catch (Exception e) {
            System.err.println("PMD analysis failed: " + e.getMessage());
        }
        return findings;
    }

    private String mapSeverity(SeverityLevel level) {
        return switch (level) {
            case ERROR -> "HIGH";
            case WARNING -> "MEDIUM";
            case INFO -> "LOW";
            default -> "INFO";
        };
    }

    private String mapPmdPriority(RulePriority priority) {
        return switch (priority) {
            case HIGH -> "CRITICAL";
            case MEDIUM_HIGH -> "HIGH";
            case MEDIUM -> "MEDIUM";
            case MEDIUM_LOW -> "LOW";
            case LOW -> "INFO";
        };
    }
}
