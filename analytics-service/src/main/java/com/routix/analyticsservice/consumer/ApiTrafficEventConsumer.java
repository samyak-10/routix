package com.routix.analyticsservice.consumer;
import com.routix.analyticsservice.document.ApiTrafficRecord;
import com.routix.analyticsservice.event.ApiTrafficEvent;
import com.routix.analyticsservice.repository.ApiTrafficRecordRepository;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Service
public class ApiTrafficEventConsumer {

    private final ApiTrafficRecordRepository repository;

    public ApiTrafficEventConsumer(ApiTrafficRecordRepository repository) {
        this.repository = repository;
    }

    @KafkaListener(
            topics = "${routix.kafka.topic.api-traffic}",
            groupId = "${spring.kafka.consumer.group-id}"
    )
    public void consume(ApiTrafficEvent event) {

        ApiTrafficRecord record = new ApiTrafficRecord();

        record.setOrganizationId(event.getOrganizationId());
        record.setRouteId(event.getRouteId());
        record.setPath(event.getPath());
        record.setHttpMethod(event.getHttpMethod());
        record.setStatusCode(event.getStatusCode());
        record.setResponseTimeMs(event.getResponseTimeMs());
        record.setTimestamp(event.getTimestamp());

        repository.save(record);
    }
}