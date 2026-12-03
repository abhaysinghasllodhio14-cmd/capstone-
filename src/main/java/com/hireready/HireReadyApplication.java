package com.hireready;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * HireReady - AI Interview Preparation Platform.
 *
 * Flow:
 *   1. POST /api/upload-resume      -> parse resume, chunk + embed it (RAG index)
 *   2. POST /api/analyze-resume     -> AI summary of skills/strengths/gaps
 *   3. POST /api/generate-questions -> AI-generated, resume-grounded interview questions
 *   4. POST /api/evaluate-answer    -> AI scores + gives feedback on a single answer
 *   5. POST /api/final-report       -> aggregates the session into a readiness report
 */
@SpringBootApplication
public class HireReadyApplication {
    public static void main(String[] args) {
        SpringApplication.run(HireReadyApplication.class, args);
    }
}
