package com.aiinterview.copilot.repository;

import com.aiinterview.copilot.entity.User;
import org.springframework.data.mongodb.repository.MongoRepository;

import org.springframework.data.mongodb.repository.Query;

public interface UserRepository extends MongoRepository<User,String> {

    @Query(value = "{ 'email': ?0 }", collation = "{ 'locale': 'en', 'strength': 2 }")
    User findByGoogleSubject(String subject);

    User findByEmail(String email);

}