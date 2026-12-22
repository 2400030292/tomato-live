package com.tomato.dispatch;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RiderOfferRepository extends JpaRepository<RiderOffer, UUID> {
    List<RiderOffer> findByRiderIdAndStatusAndExpiresAtAfter(UUID riderId, OfferStatus status, Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT ro FROM RiderOffer ro WHERE ro.id = :id")
    Optional<RiderOffer> findByIdForUpdate(@Param("id") UUID id);

    List<RiderOffer> findByStatusAndExpiresAtBefore(OfferStatus status, Instant now);

    boolean existsByOrderIdAndRiderId(UUID orderId, UUID riderId);
}
