package com.hireready.db;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "interview_session")
public class SessionEntity {
    @Id
    @Column(length = 36)
    public String id;

    @Column(length = 255)
    public String filename;

    @Column(name = "resume_text", length = 1_000_000, nullable = false)
    public String resumeText;

    @Column(name = "target_role", length = 255)
    public String targetRole;

    @Column(name = "analysis_json", length = 1_000_000)
    public String analysisJson;

    @Column(name = "created_at", nullable = false)
    public Instant createdAt = Instant.now();
}
