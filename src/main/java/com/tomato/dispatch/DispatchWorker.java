package com.tomato.dispatch;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.stream.*;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class DispatchWorker {

    private final StringRedisTemplate redisTemplate;
    private final DispatchService dispatchService;

    @Scheduled(fixedDelay = 500)
    public void pollStream() {
        try {
            @SuppressWarnings("unchecked")
            List<MapRecord<String, Object, Object>> records = redisTemplate.opsForStream().read(
                    Consumer.from(DispatchStreamProducer.GROUP_NAME, "worker-1"),
                    StreamReadOptions.empty().count(10),
                    StreamOffset.create(DispatchStreamProducer.STREAM_KEY, ReadOffset.lastConsumed())
            );

            if (records == null || records.isEmpty()) {
                return;
            }

            for (MapRecord<String, Object, Object> record : records) {
                Object orderIdObj = record.getValue().get("orderId");
                if (orderIdObj != null) {
                    try {
                        UUID orderId = UUID.fromString(orderIdObj.toString());
                        dispatchService.dispatchOrder(orderId);
                    } catch (Exception e) {
                        log.error("Failed to dispatch order from stream record {}: {}", record.getId(), e.getMessage());
                    }
                }
                redisTemplate.opsForStream().acknowledge(
                        DispatchStreamProducer.STREAM_KEY,
                        DispatchStreamProducer.GROUP_NAME,
                        record.getId()
                );
            }
        } catch (Exception e) {
            log.debug("Stream poll error: {}", e.getMessage());
        }
    }
}
