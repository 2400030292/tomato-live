package com.tomato.tracking;

import com.tomato.common.ApiException;
import com.tomato.order.Order;
import com.tomato.order.OrderRepository;
import com.tomato.order.OrderStatus;
import com.tomato.rider.RiderService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.geo.Point;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
@RequiredArgsConstructor
public class TrackingService {

    private static final double AVG_SPEED_KMH = 25.0;

    private final OrderRepository orderRepository;
    private final RiderService riderService;

    private final Map<UUID, CopyOnWriteArrayList<SseEmitter>> emitters = new ConcurrentHashMap<>();

    public SseEmitter subscribe(UUID orderId) {
        if (!orderRepository.existsById(orderId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Order not found");
        }
        SseEmitter emitter = new SseEmitter(0L);
        emitters.computeIfAbsent(orderId, k -> new CopyOnWriteArrayList<>()).add(emitter);

        emitter.onCompletion(() -> removeEmitter(orderId, emitter));
        emitter.onTimeout(() -> removeEmitter(orderId, emitter));
        emitter.onError(e -> removeEmitter(orderId, emitter));

        sendSnapshot(orderId, emitter);
        return emitter;
    }

    @Scheduled(fixedDelay = 2000)
    public void pushUpdates() {
        for (UUID orderId : emitters.keySet()) {
            var list = emitters.get(orderId);
            if (list == null || list.isEmpty()) {
                emitters.remove(orderId);
                continue;
            }
            for (SseEmitter emitter : list) {
                sendSnapshot(orderId, emitter);
            }
        }
    }

    public Map<String, Object> buildTrackingSnapshot(Order order) {
        Double riderLat = null;
        Double riderLng = null;
        Integer etaMinutes = null;

        if (order.getRider() != null) {
            Point p = riderService.getRiderLocation(order.getRider().getId());
            if (p != null) {
                riderLng = p.getX();
                riderLat = p.getY();
                double distKm = (order.getStatus() == OrderStatus.PICKED_UP)
                        ? haversineKm(riderLat, riderLng, order.getDeliveryLat(), order.getDeliveryLng())
                        : haversineKm(riderLat, riderLng, order.getRestaurant().getLat(), order.getRestaurant().getLng())
                          + haversineKm(order.getRestaurant().getLat(), order.getRestaurant().getLng(),
                                        order.getDeliveryLat(), order.getDeliveryLng());
                etaMinutes = Math.max(1, (int) Math.ceil((distKm / AVG_SPEED_KMH) * 60.0));
            }
        }

        return Map.of(
                "orderId", order.getId().toString(),
                "status", order.getStatus().name(),
                "riderLat", riderLat != null ? riderLat : 0.0,
                "riderLng", riderLng != null ? riderLng : 0.0,
                "etaMinutes", etaMinutes != null ? etaMinutes : -1
        );
    }

    private void sendSnapshot(UUID orderId, SseEmitter emitter) {
        Order order = orderRepository.findById(orderId).orElse(null);
        if (order == null) {
            removeEmitter(orderId, emitter);
            return;
        }
        try {
            emitter.send(SseEmitter.event().name("tracking").data(buildTrackingSnapshot(order)));
            if (order.getStatus() == OrderStatus.DELIVERED || order.getStatus() == OrderStatus.CANCELLED) {
                emitter.complete();
                removeEmitter(orderId, emitter);
            }
        } catch (IOException e) {
            removeEmitter(orderId, emitter);
        }
    }

    private void removeEmitter(UUID orderId, SseEmitter emitter) {
        var list = emitters.get(orderId);
        if (list != null) {
            list.remove(emitter);
        }
    }

    public static double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        double r = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return r * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
