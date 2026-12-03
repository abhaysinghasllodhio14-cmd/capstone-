package com.hireready.db;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ChunkRepository extends JpaRepository<ChunkEntity, Long> {
    List<ChunkEntity> findBySessionIdOrderByChunkIndexAsc(String sessionId);
}
