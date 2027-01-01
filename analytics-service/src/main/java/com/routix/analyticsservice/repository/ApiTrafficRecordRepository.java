package com.routix.analyticsservice.repository;

import com.routix.analyticsservice.document.ApiTrafficRecord;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ApiTrafficRecordRepository
        extends MongoRepository<ApiTrafficRecord, String> {
}