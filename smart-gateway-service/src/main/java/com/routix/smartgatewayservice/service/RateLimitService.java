
package com.routix.smartgatewayservice.service;

import com.routix.smartgatewayservice.dto.model.GatewayRoute;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class RateLimitService {

    private final StringRedisTemplate redisTemplate;

    private static final String RATE_LIMIT_SCRIPT = """
            local count = redis.call('INCR', KEYS[1])

            if count == 1 then
                redis.call('EXPIRE', KEYS[1], ARGV[1])
            end

            return count
            """;

    public RateLimitService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public boolean isAllowed(
            GatewayRoute route,
            String clientIp
    ) {

        String key = "rate_limit:"
                + route.getOrganizationId() + ":"
                + route.getRouteId() + ":"
                + clientIp;

        DefaultRedisScript<Long> script =
                new DefaultRedisScript<>();

        script.setScriptText(RATE_LIMIT_SCRIPT);
        script.setResultType(Long.class);

        Long requestCount = redisTemplate.execute(
                script,
                List.of(key),
                "60"
        );

        return requestCount != null
                && requestCount <= route.getRequestsPerMinute();
    }
}
