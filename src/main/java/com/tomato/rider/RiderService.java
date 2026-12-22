package com.tomato.rider;

import com.tomato.common.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.geo.Circle;
import org.springframework.data.geo.Distance;
import org.springframework.data.geo.GeoResults;
import org.springframework.data.geo.Metrics;
import org.springframework.data.geo.Point;
import org.springframework.data.redis.connection.RedisGeoCommands;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RiderService {

    public static final String RIDERS_GEO_KEY = "riders:geo";

    private final RiderRepository riderRepository;
    private final StringRedisTemplate redisTemplate;

    @Transactional
    public void updateLocation(UUID riderId, double lat, double lng) {
        Rider rider = riderRepository.findById(riderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Rider not found"));

        // Store in Redis GEO (Point(x=lng, y=lat))
        redisTemplate.opsForGeo().add(RIDERS_GEO_KEY, new Point(lng, lat), riderId.toString());

        rider.setOnline(true);
        rider.setLastSeenAt(Instant.now());
        riderRepository.save(rider);
    }

    public List<UUID> findNearestRiders(double lat, double lng, double radiusKm, int limit) {
        GeoResults<RedisGeoCommands.GeoLocation<String>> results = redisTemplate.opsForGeo().radius(
                RIDERS_GEO_KEY,
                new Circle(new Point(lng, lat), new Distance(radiusKm, Metrics.KILOMETERS)),
                RedisGeoCommands.GeoRadiusCommandArgs.newGeoRadiusArgs()
                        .sortAscending()
                        .limit(limit)
        );

        if (results == null) {
            return List.of();
        }

        return results.getContent().stream()
                .map(r -> UUID.fromString(r.getContent().getName()))
                .toList();
    }

    public Point getRiderLocation(UUID riderId) {
        List<Point> points = redisTemplate.opsForGeo().position(RIDERS_GEO_KEY, riderId.toString());
        if (points == null || points.isEmpty()) {
            return null;
        }
        return points.get(0);
    }

    @Scheduled(fixedDelay = 15000)
    @Transactional
    public void markSilentRidersOffline() {
        Instant cutoff = Instant.now().minusSeconds(60);
        List<Rider> riders = riderRepository.findAll();
        for (Rider rider : riders) {
            if (rider.isOnline() && (rider.getLastSeenAt() == null || rider.getLastSeenAt().isBefore(cutoff))) {
                rider.setOnline(false);
                riderRepository.save(rider);
                redisTemplate.opsForGeo().remove(RIDERS_GEO_KEY, rider.getId().toString());
            }
        }
    }
}
