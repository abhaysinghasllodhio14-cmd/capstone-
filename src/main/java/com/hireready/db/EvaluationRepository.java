package com.hireready.db;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EvaluationRepository extends JpaRepository<EvaluationEntity, Long> {
    List<EvaluationEntity> findBySessionIdOrderByIdAsc(String sessionId);

    Optional<EvaluationEntity> findBySessionIdAndQuestionId(String sessionId, String questionId);

    void deleteBySessionId(String sessionId);
}
