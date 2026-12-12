package com.aiinterview.copilot.repository;

import com.aiinterview.copilot.entity.Interview;
import org.springframework.data.mongodb.repository.MongoRepository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;

public interface InterviewRepository extends MongoRepository<Interview, String> {

    Slice<Interview> findAllByUserId(String userId, Pageable pageable);
    void deleteByUserId(String userId);
}
