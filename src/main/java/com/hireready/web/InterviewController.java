package com.hireready.web;

import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.hireready.model.AnalyzeRequest;
import com.hireready.model.EvaluateAnswerRequest;
import com.hireready.model.FinalReportRequest;
import com.hireready.model.GenerateQuestionsRequest;
import com.hireready.service.InterviewService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class InterviewController {
    private final InterviewService service;

    public InterviewController(InterviewService service) {
        this.service = service;
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "ok");
    }

    @PostMapping(value = "/upload-resume", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadResume(@RequestParam("file") MultipartFile file) {
        return service.uploadResume(file);
    }

    @PostMapping("/analyze-resume")
    public JsonNode analyzeResume(@Valid @RequestBody AnalyzeRequest payload) {
        return service.analyzeResume(payload);
    }

    @PostMapping("/generate-questions")
    public Map<String, Object> generateQuestions(@Valid @RequestBody GenerateQuestionsRequest payload) {
        return service.generateQuestions(payload);
    }

    @PostMapping("/evaluate-answer")
    public ObjectNode evaluateAnswer(@Valid @RequestBody EvaluateAnswerRequest payload) {
        return service.evaluateAnswer(payload);
    }

    @PostMapping("/final-report")
    public Map<String, Object> finalReport(@Valid @RequestBody FinalReportRequest payload) {
        return service.finalReport(payload);
    }
}
