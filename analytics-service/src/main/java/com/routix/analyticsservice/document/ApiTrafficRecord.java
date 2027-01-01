package com.routix.analyticsservice.document;

import lombok.Getter;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Getter
@Setter
@Document(collection = "api_traffic_records")
@CompoundIndex(
        name = "org_timestamp_idx",
        def = "{'organizationId': 1, 'timestamp': -1}"
)
@CompoundIndex(
        name = "route_timestamp_idx",
        def = "{'routeId': 1, 'timestamp': -1}"
)
@CompoundIndex(
        name = "status_timestamp_idx",
        def = "{'statusCode': 1, 'timestamp': -1}"
)
public class ApiTrafficRecord {

    @Id
    private String id;

    private String organizationId;
    private String routeId;
    private String path;
    private String httpMethod;
    private int statusCode;
    private long responseTimeMs;
    private LocalDateTime timestamp;
}