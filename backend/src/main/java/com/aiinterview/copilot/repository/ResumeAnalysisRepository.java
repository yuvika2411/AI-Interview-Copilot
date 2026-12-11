package com.aiinterview.copilot.repository;

import com.aiinterview.copilot.entity.ResumeAnalysis;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface ResumeAnalysisRepository extends MongoRepository<ResumeAnalysis,String> {
    Optional<ResumeAnalysis> findByUserId(String userId);
    void deleteByUserId(String userId);
}
