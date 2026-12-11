package com.aiinterview.copilot.repository;

import com.aiinterview.copilot.entity.Interview;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface InterviewRepository extends MongoRepository<Interview, String> {

    List<Interview> findByUserId(String userId);
    void deleteByUserId(String userId);
}
