package com.aiinterview.copilot.repository;

import com.aiinterview.copilot.entity.ResumeAnalysis;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.data.mongodb.repository.Update;
import com.aiinterview.copilot.dto.ResumeAnalysisResponse;

public interface ResumeAnalysisRepository extends MongoRepository<ResumeAnalysis,String> {
    Optional<ResumeAnalysis> findByUserId(String userId);
    void deleteByUserId(String userId);

    @Query("{ 'userId': ?0, 'sourceFingerprint': ?1 }")
    @Update("{ '$set': { 'confirmedProfile': ?2, 'targetRole': ?3 } }")
    long updateConfirmedProfile(String userId, String fingerprint, ResumeAnalysisResponse profile, String targetRole);
}
