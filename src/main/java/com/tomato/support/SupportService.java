package com.tomato.support;

import com.tomato.common.ApiException;
import com.tomato.order.Order;
import com.tomato.order.OrderRepository;
import com.tomato.order.OrderStatus;
import com.tomato.rider.RiderService;
import com.tomato.tracking.TrackingService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.geo.Point;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SupportService {

    private final OrderRepository orderRepository;
    private final RiderService riderService;
    private final TrackingService trackingService;

    @Transactional(readOnly = true)
    public SupportDtos.AskResponse ask(SupportDtos.AskRequest req) {
        Order order = getOrderTool(req.getOrderId());
        String delayClass = classifyDelayTool(order);
        var snapshot = trackingService.buildTrackingSnapshot(order);
        int eta = (int) snapshot.get("etaMinutes");

        String answer = buildGroundedAnswer(order, delayClass, eta);
        return new SupportDtos.AskResponse(
                order.getId(),
                order.getStatus().name(),
                delayClass,
                eta >= 0 ? eta : null,
                answer
        );
    }

    public Order getOrderTool(UUID orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));
    }

    public String classifyDelayTool(Order order) {
        Instant now = Instant.now();
        if (order.getStatus() == OrderStatus.READY && order.getRider() == null) {
            if (order.getReadyAt() != null && Duration.between(order.getReadyAt(), now).toMinutes() >= 2) {
                return "NO_RIDER_AVAILABLE";
            }
        }
        if (order.getStatus() == OrderStatus.ACCEPTED
                && Duration.between(order.getCreatedAt(), now).toMinutes() >= 15) {
            return "PREPARATION_DELAY";
        }
        if (order.getStatus() == OrderStatus.PICKED_UP && order.getPickedUpAt() != null
                && Duration.between(order.getPickedUpAt(), now).toMinutes() >= 30) {
            return "RIDER_DELAYED";
        }
        return "ON_TIME";
    }

    private String buildGroundedAnswer(Order order, String delayClass, int eta) {
        StringBuilder sb = new StringBuilder();
        sb.append("Order ").append(order.getId()).append(" is currently ").append(order.getStatus().name()).append(". ");

        if (order.getRider() != null) {
            Point loc = riderService.getRiderLocation(order.getRider().getId());
            if (loc != null) {
                double distKm = TrackingService.haversineKm(
                        loc.getY(), loc.getX(), order.getDeliveryLat(), order.getDeliveryLng());
                sb.append(String.format("Your rider is %.2f km from your delivery location. ", distKm));
            }
        } else if (order.getStatus() == OrderStatus.READY) {
            sb.append("We are currently assigning a nearby rider. ");
        }

        if (eta >= 0) {
            sb.append("Estimated delivery time is ").append(eta).append(" minutes. ");
        }

        if (!"ON_TIME".equals(delayClass)) {
            sb.append("Delay reason: ").append(delayClass).append(".");
        }
        return sb.toString().trim();
    }
}
