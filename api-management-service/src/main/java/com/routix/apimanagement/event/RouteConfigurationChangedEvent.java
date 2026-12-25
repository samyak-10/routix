package com.routix.apimanagement.event;

import java.time.Instant;

public record RouteConfigurationChangedEvent(
        Long organizationId,
        String routeId,
        Long configurationVersion,
        String changeType,
        Instant occurredAt
) {
}