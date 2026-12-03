package com.hireready.db;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface QuestionRepository extends JpaRepository<QuestionEntity, String> {
    List<QuestionEntity> findBySessionIdOrderByPositionAsc(String sessionId);

    void deleteBySessionId(String sessionId);
}
