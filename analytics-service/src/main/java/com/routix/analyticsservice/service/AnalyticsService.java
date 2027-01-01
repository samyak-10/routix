
package com.routix.analyticsservice.service;

import com.routix.analyticsservice.document.ApiTrafficRecord;
import com.routix.analyticsservice.dto.TrafficStatistics;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationOperation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.data.mongodb.core.aggregation.BooleanOperators;
import org.springframework.data.mongodb.core.aggregation.ComparisonOperators;
import org.springframework.data.mongodb.core.aggregation.ConditionalOperators;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class AnalyticsService {

    private final MongoTemplate mongoTemplate;

    public AnalyticsService(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    public List<ApiTrafficRecord> getTrafficRecords(
            String organizationId,
            String routeId,
            Integer statusCode,
            LocalDateTime startTime,
            LocalDateTime endTime
    ) {
        if (startTime != null && endTime != null
                && startTime.isAfter(endTime)) {
            throw new IllegalArgumentException(
                    "Start time must not be after end time"
            );
        }

        Query query = new Query();

        if (organizationId != null && !organizationId.isBlank()) {
            query.addCriteria(
                    Criteria.where("organizationId").is(organizationId)
            );
        }

        if (routeId != null && !routeId.isBlank()) {
            query.addCriteria(
                    Criteria.where("routeId").is(routeId)
            );
        }

        if (statusCode != null) {

            if (statusCode < 100 || statusCode > 599) {
                throw new IllegalArgumentException(
                        "Status code must be between 100 and 599"
                );
            }

            query.addCriteria(
                    Criteria.where("statusCode").is(statusCode)
            );
        }

        if (startTime != null || endTime != null) {
            Criteria timeCriteria = Criteria.where("timestamp");

            if (startTime != null) {
                timeCriteria = timeCriteria.gte(startTime);
            }

            if (endTime != null) {
                timeCriteria = timeCriteria.lte(endTime);
            }

            query.addCriteria(timeCriteria);
        }

        return mongoTemplate.find(query, ApiTrafficRecord.class);
    }

    public TrafficStatistics getTrafficStatistics(
            String organizationId,
            String routeId,
            LocalDateTime startTime,
            LocalDateTime endTime
    ) {

        if (startTime != null && endTime != null
                && startTime.isAfter(endTime)) {
            throw new IllegalArgumentException(
                    "Start time must not be after end time"
            );
        }

        List<Criteria> filters = new ArrayList<>();

        if (organizationId != null && !organizationId.isBlank()) {
            filters.add(
                    Criteria.where("organizationId").is(organizationId)
            );
        }

        if (routeId != null && !routeId.isBlank()) {
            filters.add(
                    Criteria.where("routeId").is(routeId)
            );
        }

        if (startTime != null || endTime != null) {
            Criteria timeCriteria = Criteria.where("timestamp");

            if (startTime != null) {
                timeCriteria = timeCriteria.gte(startTime);
            }

            if (endTime != null) {
                timeCriteria = timeCriteria.lte(endTime);
            }

            filters.add(timeCriteria);
        }

        // Successful HTTP requests: 200-299
        var successfulCondition = BooleanOperators.And.and(
                ComparisonOperators.valueOf("statusCode")
                        .greaterThanEqualToValue(200),
                ComparisonOperators.valueOf("statusCode")
                        .lessThanValue(300)
        );

        // Failed HTTP requests: 400-599
        var failedCondition = BooleanOperators.And.and(
                ComparisonOperators.valueOf("statusCode")
                        .greaterThanEqualToValue(400),
                ComparisonOperators.valueOf("statusCode")
                        .lessThanValue(600)
        );

        AggregationOperation groupOperation =
                Aggregation.group()
                        .count().as("totalRequests")
                        .sum(
                                ConditionalOperators.when(successfulCondition)
                                        .then(1)
                                        .otherwise(0)
                        ).as("successfulRequests")
                        .sum(
                                ConditionalOperators.when(failedCondition)
                                        .then(1)
                                        .otherwise(0)
                        ).as("failedRequests")
                        .avg("responseTimeMs")
                        .as("averageResponseTimeMs");

        List<AggregationOperation> operations = new ArrayList<>();

        if (!filters.isEmpty()) {
            Criteria combinedCriteria = new Criteria().andOperator(
                    filters.toArray(new Criteria[0])
            );

            operations.add(Aggregation.match(combinedCriteria));
        }

        operations.add(groupOperation);

        Aggregation aggregation = Aggregation.newAggregation(operations);

        AggregationResults<TrafficStatistics> results =
                mongoTemplate.aggregate(
                        aggregation,
                        ApiTrafficRecord.class,
                        TrafficStatistics.class
                );

        TrafficStatistics statistics = results.getUniqueMappedResult();

        return statistics != null
                ? statistics
                : new TrafficStatistics();
    }
}
