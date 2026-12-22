package com.tomato.rider;

import com.tomato.user.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "riders")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Rider {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    @Builder.Default
    private int capacity = 2;

    @Column(nullable = false)
    @Builder.Default
    private int activeOrdersCount = 0;

    @Column(nullable = false)
    @Builder.Default
    private boolean online = false;

    private Instant lastSeenAt;
}
