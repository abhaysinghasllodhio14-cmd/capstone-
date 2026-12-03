package com.hireready.db;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.hireready.model.Session;

/** SQL-backed replacement for the old in-memory session map. */
@Component
public class SessionStore {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final SessionRepository sessions;
    private final ChunkRepository chunks;
    private final QuestionRepository questions;
    private final EvaluationRepository evaluations;

    public SessionStore(SessionRepository sessions, ChunkRepository chunks,
                        QuestionRepository questions, EvaluationRepository evaluations) {
        this.sessions = sessions;
        this.chunks = chunks;
        this.questions = questions;
        this.evaluations = evaluations;
    }

    @Transactional
    public void create(String id, String filename, String resumeText, List<String> chunkTexts, float[][] embeddings) {
        SessionEntity s = new SessionEntity();
        s.id = id;
        s.filename = filename;
        s.resumeText = resumeText;
        sessions.save(s);

        List<ChunkEntity> rows = new ArrayList<>();
        for (int i = 0; i < chunkTexts.size(); i++) {
            ChunkEntity c = new ChunkEntity();
            c.sessionId = id;
            c.chunkIndex = i;
            c.text = chunkTexts.get(i);
            c.embeddingJson = write(embeddings[i]);
            rows.add(c);
        }
        chunks.saveAll(rows);
    }

    /** Loads the full session, or empty if the id is unknown. */
    @Transactional(readOnly = true)
    public Optional<Session> load(String id) {
        return sessions.findById(id).map(s -> {
            List<ChunkEntity> chunkRows = chunks.findBySessionIdOrderByChunkIndexAsc(id);
            List<String> texts = new ArrayList<>(chunkRows.size());
            float[][] vectors = new float[chunkRows.size()][];
            for (int i = 0; i < chunkRows.size(); i++) {
                texts.add(chunkRows.get(i).text);
                vectors[i] = readVector(chunkRows.get(i).embeddingJson);
            }

            Session session = new Session(s.resumeText, texts, vectors);
            session.targetRole = s.targetRole;
            session.analysis = s.analysisJson == null ? null : readTree(s.analysisJson);

            List<ObjectNode> qs = new ArrayList<>();
            for (QuestionEntity q : questions.findBySessionIdOrderByPositionAsc(id)) {
                if (readTree(q.questionJson) instanceof ObjectNode obj) qs.add(obj);
            }
            session.questions = qs;

            for (EvaluationEntity e : evaluations.findBySessionIdOrderByIdAsc(id)) {
                if (readTree(e.evaluationJson) instanceof ObjectNode obj) {
                    session.evaluations.put(e.questionId, obj);
                }
            }
            return session;
        });
    }

    @Transactional
    public void saveTargetRole(String id, String targetRole) {
        sessions.findById(id).ifPresent(s -> s.targetRole = targetRole);
    }

    @Transactional
    public void saveAnalysis(String id, String targetRole, JsonNode analysis) {
        sessions.findById(id).ifPresent(s -> {
            s.targetRole = targetRole;
            s.analysisJson = analysis.toString();
        });
    }

    /** Replaces the session's question set (and clears answers to the old questions). */
    @Transactional
    public void replaceQuestions(String id, List<ObjectNode> newQuestions) {
        evaluations.deleteBySessionId(id);
        questions.deleteBySessionId(id);
        questions.flush();

        List<QuestionEntity> rows = new ArrayList<>();
        for (int i = 0; i < newQuestions.size(); i++) {
            ObjectNode q = newQuestions.get(i);
            QuestionEntity row = new QuestionEntity();
            row.id = q.path("id").asText();
            row.sessionId = id;
            row.position = i;
            row.questionJson = q.toString();
            rows.add(row);
        }
        questions.saveAll(rows);
    }

    @Transactional
    public void saveEvaluation(String sessionId, String questionId, ObjectNode evaluation) {
        EvaluationEntity row = evaluations.findBySessionIdAndQuestionId(sessionId, questionId)
                .orElseGet(() -> {
                    EvaluationEntity e = new EvaluationEntity();
                    e.sessionId = sessionId;
                    e.questionId = questionId;
                    return e;
                });
        row.evaluationJson = evaluation.toString();
        evaluations.save(row);
    }

    // ---- JSON helpers

    private static String write(float[] vector) {
        try {
            return MAPPER.writeValueAsString(vector);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialize embedding", e);
        }
    }

    private static float[] readVector(String json) {
        try {
            return MAPPER.readValue(json, float[].class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Corrupt embedding in database", e);
        }
    }

    private static JsonNode readTree(String json) {
        try {
            return MAPPER.readTree(json);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Corrupt JSON in database", e);
        }
    }
}
