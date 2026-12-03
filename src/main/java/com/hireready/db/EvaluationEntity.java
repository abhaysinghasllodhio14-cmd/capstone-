package com.hireready.db;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/** One evaluated answer per (session, question). Re-answering overwrites in place. */
@Entity
@Table(name = "answer_evaluation",
        uniqueConstraints = @UniqueConstraint(columnNames = {"session_id", "question_id"}))
public class EvaluationEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "session_id", length = 36, nullable = false)
    public String sessionId;

    @Column(name = "question_id", length = 36, nullable = false)
    public String questionId;

    @Column(name = "evaluation_json", length = 100_000, nullable = false)
    public String evaluationJson;
}
