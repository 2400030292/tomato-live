package com.tomato.payment;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payment_events", indexes = {
        @Index(name = "idx_payment_events_event_id", columnList = "eventId", unique = true)
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 128)
    private String eventId;

    @Column(nullable = false)
    private UUID orderId;

    @Column(nullable = false, length = 64)
    private String eventType;

    @Column(nullable = false, updatable = false)
    @Builder.Default
    private Instant processedAt = Instant.now();
}
