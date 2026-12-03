package com.hireready.service;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.hireready.ai.AiProvider;
import com.hireready.ai.AiProviderFactory;
import com.hireready.db.SessionStore;
import com.hireready.model.AnalyzeRequest;
import com.hireready.model.EvaluateAnswerRequest;
import com.hireready.model.FinalReportRequest;
import com.hireready.model.GenerateQuestionsRequest;
import com.hireready.model.Session;
import com.hireready.rag.RagService;
import com.hireready.resume.ResumeParser;
import com.hireready.web.ApiException;

/**
 * Orchestrates the whole flow. Session state is persisted in a SQL database (see
 * {@link SessionStore}) keyed by a session_id the frontend holds on to, so sessions
 * survive server restarts.
 */
@Service
public class InterviewService {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final SessionStore store;
    private final ResumeParser resumeParser;
    private final RagService rag;
    private final AiProviderFactory providers;

    public InterviewService(SessionStore store, ResumeParser resumeParser, RagService rag,
                            AiProviderFactory providers) {
        this.store = store;
        this.resumeParser = resumeParser;
        this.rag = rag;
        this.providers = providers;
    }

    // ------------------------------------------------------------------ helpers

    private Session getSession(String sessionId) {
        return store.load(sessionId).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "Session not found. Please upload your resume again."));
    }

    /** AI is asked for pure JSON, but defensively strip markdown fences in case it wraps its output. */
    private static JsonNode extractJson(String raw) {
        String cleaned = raw.strip();
        cleaned = cleaned.replaceFirst("^```(json)?", "").strip();
        cleaned = cleaned.replaceFirst("```$", "").strip();
        try {
            return MAPPER.readTree(cleaned);
        } catch (JsonProcessingException e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY,
                    "AI response could not be parsed as JSON: " + e.getOriginalMessage());
        }
    }

    private static ObjectNode extractJsonObject(String raw) {
        JsonNode node = extractJson(raw);
        if (!(node instanceof ObjectNode obj)) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "AI response was not a JSON object.");
        }
        return obj;
    }

    private static String toJson(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            return String.valueOf(value);
        }
    }

    // ------------------------------------------------------------------ 1. upload

    public Map<String, Object> uploadResume(MultipartFile file) {
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Could not read the uploaded file.");
        }

        String resumeText = resumeParser.extractResumeText(file.getOriginalFilename(), bytes);
        List<String> chunks = rag.chunkResume(resumeText);
        float[][] embeddings = rag.embedChunks(chunks);

        String sessionId = UUID.randomUUID().toString();
        store.create(sessionId, file.getOriginalFilename(), resumeText, chunks, embeddings);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("session_id", sessionId);
        result.put("filename", file.getOriginalFilename());
        result.put("characters_extracted", resumeText.length());
        result.put("preview", resumeText.substring(0, Math.min(400, resumeText.length())));
        return result;
    }

    // ------------------------------------------------------------------ 2. analyze

    public JsonNode analyzeResume(AnalyzeRequest payload) {
        Session session = getSession(payload.sessionId());
        session.targetRole = payload.targetRole();
        store.saveTargetRole(payload.sessionId(), payload.targetRole());
        AiProvider provider = providers.get();

        String query = "skills, experience, and projects relevant to " + payload.targetRole();
        List<String> relevant = rag.retrieveRelevantChunks(query, session.chunks, session.embeddings, 8);
        String context = relevant.isEmpty() ? session.resumeText : String.join("\n---\n", relevant);

        String systemPrompt = "You are an experienced technical recruiter and interview coach. "
                + "You analyze resumes precisely and honestly, without flattery. "
                + "Always respond with strict JSON only, no markdown, no commentary.";
        String userPrompt = """

                Target role the candidate is preparing for: %s

                Resume content:
                \"\"\"
                %s
                \"\"\"

                Analyze this resume for the target role above and return JSON with exactly this shape:
                {
                  "candidate_summary": "2-3 sentence overview of the candidate's profile",
                  "estimated_experience_level": "fresher | junior | mid | senior",
                  "key_skills": ["skill1", "skill2", "..."],
                  "strengths": ["specific strength tied to resume evidence", "..."],
                  "gaps": ["specific gap or missing evidence for the target role", "..."],
                  "suggested_focus_areas": ["technical", "project", "behavioral"],
                  "resume_improvement_tips": ["actionable tip 1", "actionable tip 2"]
                }
                """.formatted(payload.targetRole(), context);

        JsonNode analysis = extractJson(provider.chat(systemPrompt, userPrompt, true));
        session.analysis = analysis;
        store.saveAnalysis(payload.sessionId(), payload.targetRole(), analysis);
        return analysis;
    }

    // ------------------------------------------------------------------ 3. questions

    public Map<String, Object> generateQuestions(GenerateQuestionsRequest payload) {
        Session session = getSession(payload.sessionId());
        AiProvider provider = providers.get();

        String query = "skills, projects, and experience relevant to " + payload.targetRole()
                + " covering " + String.join(", ", payload.focusAreas());
        List<String> relevant = rag.retrieveRelevantChunks(query, session.chunks, session.embeddings, 10);
        String context = relevant.isEmpty() ? session.resumeText : String.join("\n---\n", relevant);

        String systemPrompt = "You are a senior technical interviewer conducting a campus placement "
                + "interview. Questions must be grounded in the candidate's actual resume "
                + "content where possible (reference specific projects/skills by name), "
                + "and calibrated to the stated experience level. "
                + "Always respond with strict JSON only, no markdown, no commentary.";
        String userPrompt = """

                Target role: %s
                Experience level: %s
                Number of questions to generate: %d
                Focus areas to cover (distribute roughly evenly): %s

                Resume content to ground questions in:
                \"\"\"
                %s
                \"\"\"

                Return JSON with exactly this shape:
                {
                  "questions": [
                    {
                      "category": "technical | project | behavioral",
                      "question": "the interview question text",
                      "why_asked": "one sentence on what this question is testing",
                      "ideal_answer_points": ["key point 1", "key point 2", "key point 3"]
                    }
                  ]
                }
                """.formatted(payload.targetRole(), payload.experienceLevel(), payload.numQuestions(),
                toJson(payload.focusAreas()), context);

        ObjectNode parsed = extractJsonObject(provider.chat(systemPrompt, userPrompt, true));
        ArrayNode questions = parsed.has("questions") && parsed.get("questions").isArray()
                ? (ArrayNode) parsed.get("questions")
                : MAPPER.createArrayNode();

        List<ObjectNode> stored = new java.util.ArrayList<>();
        for (JsonNode q : questions) {
            if (q instanceof ObjectNode obj) {
                obj.put("id", UUID.randomUUID().toString());
                stored.add(obj);
            }
        }
        session.questions = stored;
        store.replaceQuestions(payload.sessionId(), stored);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("questions", questions);
        return result;
    }

    // ------------------------------------------------------------------ 4. evaluate

    public ObjectNode evaluateAnswer(EvaluateAnswerRequest payload) {
        Session session = getSession(payload.sessionId());
        AiProvider provider = providers.get();

        JsonNode idealPoints = session.questions.stream()
                .filter(q -> payload.questionId().equals(q.path("id").asText()))
                .findFirst()
                .map(q -> q.path("ideal_answer_points"))
                .filter(JsonNode::isArray)
                .orElseGet(MAPPER::createArrayNode);

        List<String> relevant = rag.retrieveRelevantChunks(
                payload.question(), session.chunks, session.embeddings, 4);
        String context = String.join("\n---\n", relevant);

        String targetRole = session.targetRole != null ? session.targetRole : "the target role";

        String systemPrompt = "You are a strict but fair technical interviewer scoring a candidate's "
                + "spoken/written interview answer. Be specific and constructive — point to "
                + "exactly what was missing or strong. Do not be generically encouraging. "
                + "Always respond with strict JSON only, no markdown, no commentary.";
        String userPrompt = """

                Target role: %s
                Interview question: %s
                Expected strong-answer points (for reference, candidate doesn't need to hit all): %s

                Relevant resume context:
                \"\"\"
                %s
                \"\"\"

                Candidate's answer:
                \"\"\"
                %s
                \"\"\"

                Score and return JSON with exactly this shape:
                {
                  "score": 0-10 integer,
                  "verdict": "short label e.g. 'Strong answer', 'Needs more depth', 'Off-target'",
                  "what_worked": ["specific positive 1", "..."],
                  "what_to_improve": ["specific actionable improvement 1", "..."],
                  "model_answer_snippet": "1-3 sentence example of how a strong answer could open"
                }
                """.formatted(targetRole, payload.question(), idealPoints, context, payload.answer());

        ObjectNode evaluation = extractJsonObject(provider.chat(systemPrompt, userPrompt, true));
        evaluation.put("question", payload.question());

        session.evaluations.put(payload.questionId(), evaluation);
        store.saveEvaluation(payload.sessionId(), payload.questionId(), evaluation);
        return evaluation;
    }

    // ------------------------------------------------------------------ 5. final report

    public Map<String, Object> finalReport(FinalReportRequest payload) {
        Session session = getSession(payload.sessionId());
        List<ObjectNode> evaluations;
        synchronized (session.evaluations) {
            evaluations = List.copyOf(session.evaluations.values());
        }

        if (evaluations.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "No answers have been evaluated yet for this session.");
        }

        double total = 0;
        for (ObjectNode e : evaluations) total += e.path("score").asDouble(0);
        double averageScore = Math.round(total / evaluations.size() * 10.0) / 10.0;

        AiProvider provider = providers.get();
        String systemPrompt = "You are an interview coach writing a final readiness summary for a "
                + "candidate, based on their per-question performance. Be honest, "
                + "specific, and motivating without empty praise. "
                + "Always respond with strict JSON only, no markdown, no commentary.";
        String userPrompt = """

                Target role: %s
                Resume analysis: %s
                Per-question evaluations: %s
                Average score (out of 10): %s

                Return JSON with exactly this shape:
                {
                  "overall_readiness_score": 0-100 integer,
                  "headline": "one short motivating but honest headline",
                  "top_strengths": ["strength 1", "strength 2"],
                  "priority_improvements": ["improvement 1", "improvement 2", "improvement 3"],
                  "next_steps": ["concrete next step 1", "concrete next step 2"]
                }
                """.formatted(session.targetRole, toJson(session.analysis), toJson(evaluations), averageScore);

        JsonNode summary = extractJson(provider.chat(systemPrompt, userPrompt, true));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("average_question_score", averageScore);
        result.put("questions_attempted", evaluations.size());
        result.put("evaluations", evaluations);
        result.put("summary", summary);
        return result;
    }
}
