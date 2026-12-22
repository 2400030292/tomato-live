package com.tomato.dispatch;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class DispatchStreamProducer {

    public static final String STREAM_KEY = "dispatch:orders";
    public static final String GROUP_NAME = "dispatch-group";

    private final StringRedisTemplate redisTemplate;

    @PostConstruct
    public void initStream() {
        try {
            if (Boolean.FALSE.equals(redisTemplate.hasKey(STREAM_KEY))) {
                redisTemplate.opsForStream().add(STREAM_KEY, Map.of("init", "true"));
            }
            redisTemplate.opsForStream().createGroup(STREAM_KEY, ReadOffset.from("0-0"), GROUP_NAME);
        } catch (Exception e) {
            log.debug("Stream group {} may already exist: {}", GROUP_NAME, e.getMessage());
        }
    }

    public void enqueueOrder(UUID orderId) {
        redisTemplate.opsForStream().add(STREAM_KEY, Map.of("orderId", orderId.toString()));
    }
}
