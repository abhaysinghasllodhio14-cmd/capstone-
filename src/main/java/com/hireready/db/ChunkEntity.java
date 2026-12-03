package com.hireready.db;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

/** One resume chunk + its embedding (stored as a JSON array of floats, portable across SQL engines). */
@Entity
@Table(name = "resume_chunk", indexes = @Index(columnList = "session_id"))
public class ChunkEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "session_id", length = 36, nullable = false)
    public String sessionId;

    @Column(name = "chunk_index", nullable = false)
    public int chunkIndex;

    @Column(length = 10_000, nullable = false)
    public String text;

    @Column(name = "embedding_json", length = 1_000_000, nullable = false)
    public String embeddingJson;
}
