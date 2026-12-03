package com.hireready.db;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

@Entity
@Table(name = "interview_question", indexes = @Index(columnList = "session_id"))
public class QuestionEntity {
    @Id
    @Column(length = 36)
    public String id;

    @Column(name = "session_id", length = 36, nullable = false)
    public String sessionId;

    @Column(nullable = false)
    public int position;

    /** Full question object as JSON (category, question, why_asked, ideal_answer_points, id). */
    @Column(name = "question_json", length = 100_000, nullable = false)
    public String questionJson;
}
