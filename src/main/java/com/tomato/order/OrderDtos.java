package com.tomato.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public class OrderDtos {

    @Data
    public static class CreateOrderRequest {
        @NotNull
        private UUID restaurantId;

        @NotNull
        private Double deliveryLat;

        @NotNull
        private Double deliveryLng;

        @NotEmpty
        @Valid
        private List<OrderItemRequest> items;
    }

    @Data
    public static class OrderItemRequest {
        @NotBlank
        private String name;

        @Min(1)
        private int quantity;

        @NotNull
        @DecimalMin("0.01")
        private BigDecimal unitPrice;
    }

    @Data
    public static class UpdateStatusRequest {
        @NotNull
        private OrderStatus status;
    }

    public record OrderResponse(
            UUID id,
            OrderStatus status,
            PaymentStatus paymentStatus,
            BigDecimal total,
            UUID customerId,
            UUID restaurantId,
            UUID riderId,
            Double deliveryLat,
            Double deliveryLng,
            Instant createdAt,
            Instant updatedAt
    ) {
        public static OrderResponse from(Order o) {
            return new OrderResponse(
                    o.getId(),
                    o.getStatus(),
                    o.getPaymentStatus(),
                    o.getTotal(),
                    o.getCustomer().getId(),
                    o.getRestaurant().getId(),
                    o.getRider() != null ? o.getRider().getId() : null,
                    o.getDeliveryLat(),
                    o.getDeliveryLng(),
                    o.getCreatedAt(),
                    o.getUpdatedAt()
            );
        }
    }
}
