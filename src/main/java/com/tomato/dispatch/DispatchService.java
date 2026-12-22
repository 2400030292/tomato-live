package com.tomato.dispatch;

import com.tomato.common.ApiException;
import com.tomato.order.Order;
import com.tomato.order.OrderRepository;
import com.tomato.order.OrderStatus;
import com.tomato.rider.Rider;
import com.tomato.rider.RiderRepository;
import com.tomato.rider.RiderService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DispatchService {

    private final OrderRepository orderRepository;
    private final RiderRepository riderRepository;
    private final RiderOfferRepository riderOfferRepository;
    private final RiderService riderService;

    @Transactional
    public void dispatchOrder(UUID orderId) {
        Order order = orderRepository.findById(orderId).orElse(null);
        if (order == null || order.getStatus() != OrderStatus.READY || order.getRider() != null) {
            return;
        }

        double restLat = order.getRestaurant().getLat();
        double restLng = order.getRestaurant().getLng();

        List<UUID> nearbyRiderIds = riderService.findNearestRiders(restLat, restLng, 10.0, 20);
        for (UUID riderId : nearbyRiderIds) {
            if (riderOfferRepository.existsByOrderIdAndRiderId(orderId, riderId)) {
                continue;
            }
            Rider rider = riderRepository.findById(riderId).orElse(null);
            if (rider == null || !rider.isOnline() || rider.getActiveOrdersCount() >= rider.getCapacity()) {
                continue;
            }

            riderOfferRepository.save(RiderOffer.builder()
                    .order(order)
                    .rider(rider)
                    .status(OfferStatus.PENDING)
                    .expiresAt(Instant.now().plusSeconds(30))
                    .build());
            return; // Offered to nearest eligible rider
        }
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getPendingOffers(UUID riderId) {
        return riderOfferRepository
                .findByRiderIdAndStatusAndExpiresAtAfter(riderId, OfferStatus.PENDING, Instant.now())
                .stream()
                .map(offer -> Map.<String, Object>of(
                        "offer_id", offer.getId().toString(),
                        "order_id", offer.getOrder().getId().toString()
                ))
                .toList();
    }

    @Transactional
    public void acceptOffer(UUID riderId, UUID offerId) {
        RiderOffer offer = riderOfferRepository.findByIdForUpdate(offerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Offer not found"));

        if (!offer.getRider().getId().equals(riderId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Offer does not belong to this rider");
        }
        if (offer.getStatus() != OfferStatus.PENDING) {
            throw new ApiException(HttpStatus.CONFLICT, "Offer is no longer pending");
        }
        if (Instant.now().isAfter(offer.getExpiresAt())) {
            offer.setStatus(OfferStatus.EXPIRED);
            riderOfferRepository.save(offer);
            throw new ApiException(HttpStatus.CONFLICT, "Offer has expired");
        }

        Order order = orderRepository.findByIdForUpdate(offer.getOrder().getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));

        if (order.getStatus() != OrderStatus.READY || order.getRider() != null) {
            throw new ApiException(HttpStatus.CONFLICT, "Order is already assigned or not ready");
        }

        Rider rider = riderRepository.findByIdForUpdate(riderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Rider not found"));

        if (rider.getActiveOrdersCount() >= rider.getCapacity()) {
            throw new ApiException(HttpStatus.CONFLICT, "Rider capacity reached");
        }

        offer.setStatus(OfferStatus.ACCEPTED);
        riderOfferRepository.save(offer);

        order.setRider(rider);
        order.setUpdatedAt(Instant.now());
        orderRepository.save(order);

        rider.setActiveOrdersCount(rider.getActiveOrdersCount() + 1);
        riderRepository.save(rider);
    }
}
