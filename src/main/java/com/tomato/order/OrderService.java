package com.tomato.order;

import com.tomato.common.ApiException;
import com.tomato.customer.Customer;
import com.tomato.customer.CustomerRepository;
import com.tomato.dispatch.DispatchStreamProducer;
import com.tomato.restaurant.Restaurant;
import com.tomato.restaurant.RestaurantRepository;
import com.tomato.rider.Rider;
import com.tomato.rider.RiderRepository;
import com.tomato.security.AuthenticatedUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final CustomerRepository customerRepository;
    private final RestaurantRepository restaurantRepository;
    private final RiderRepository riderRepository;
    private final DispatchStreamProducer dispatchStreamProducer;

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED_TRANSITIONS = Map.of(
            OrderStatus.PLACED, Set.of(OrderStatus.ACCEPTED, OrderStatus.CANCELLED),
            OrderStatus.ACCEPTED, Set.of(OrderStatus.READY, OrderStatus.CANCELLED),
            OrderStatus.READY, Set.of(OrderStatus.PICKED_UP, OrderStatus.CANCELLED),
            OrderStatus.PICKED_UP, Set.of(OrderStatus.DELIVERED),
            OrderStatus.DELIVERED, Set.of(),
            OrderStatus.CANCELLED, Set.of()
    );

    @Transactional
    public OrderDtos.OrderResponse createOrder(AuthenticatedUser user, String idempotencyKey, OrderDtos.CreateOrderRequest req) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Idempotency-Key header is required");
        }

        var existing = orderRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return OrderDtos.OrderResponse.from(existing.get());
        }

        Customer customer = customerRepository.findById(user.getActorUuid())
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Customer profile not found"));

        Restaurant restaurant = restaurantRepository.findById(req.getRestaurantId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Restaurant not found"));

        BigDecimal total = req.getItems().stream()
                .map(i -> i.getUnitPrice().multiply(BigDecimal.valueOf(i.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Order order = Order.builder()
                .idempotencyKey(idempotencyKey)
                .customer(customer)
                .restaurant(restaurant)
                .status(OrderStatus.PLACED)
                .paymentStatus(PaymentStatus.PENDING)
                .total(total)
                .deliveryLat(req.getDeliveryLat())
                .deliveryLng(req.getDeliveryLng())
                .build();

        for (var itemReq : req.getItems()) {
            order.getItems().add(OrderItem.builder()
                    .order(order)
                    .name(itemReq.getName())
                    .quantity(itemReq.getQuantity())
                    .unitPrice(itemReq.getUnitPrice())
                    .build());
        }

        Order saved = orderRepository.save(order);
        return OrderDtos.OrderResponse.from(saved);
    }

    @Transactional
    public OrderDtos.OrderResponse updateStatus(AuthenticatedUser user, UUID orderId, OrderDtos.UpdateStatusRequest req) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));

        OrderStatus target = req.getStatus();
        Set<OrderStatus> allowed = ALLOWED_TRANSITIONS.getOrDefault(order.getStatus(), Set.of());
        if (!allowed.contains(target)) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Illegal transition from " + order.getStatus() + " to " + target);
        }

        if (target == OrderStatus.ACCEPTED && order.getPaymentStatus() != PaymentStatus.SUCCEEDED) {
            throw new ApiException(HttpStatus.CONFLICT, "Order cannot be accepted before payment succeeds");
        }

        Instant now = Instant.now();
        order.setStatus(target);
        order.setUpdatedAt(now);

        if (target == OrderStatus.READY) {
            order.setReadyAt(now);
            dispatchStreamProducer.enqueueOrder(order.getId());
        } else if (target == OrderStatus.PICKED_UP) {
            order.setPickedUpAt(now);
        } else if (target == OrderStatus.DELIVERED || target == OrderStatus.CANCELLED) {
            if (target == OrderStatus.DELIVERED) {
                order.setDeliveredAt(now);
            }
            if (order.getRider() != null) {
                Rider rider = riderRepository.findByIdForUpdate(order.getRider().getId()).orElse(null);
                if (rider != null && rider.getActiveOrdersCount() > 0) {
                    rider.setActiveOrdersCount(rider.getActiveOrdersCount() - 1);
                    riderRepository.save(rider);
                }
            }
        }

        return OrderDtos.OrderResponse.from(orderRepository.save(order));
    }

    @Transactional(readOnly = true)
    public OrderDtos.OrderResponse getOrder(UUID orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));
        return OrderDtos.OrderResponse.from(order);
    }
}
