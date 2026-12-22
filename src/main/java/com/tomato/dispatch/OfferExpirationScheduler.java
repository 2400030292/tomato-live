package com.tomato.dispatch;

import com.tomato.order.OrderStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Component
@RequiredArgsConstructor
public class OfferExpirationScheduler {

    private final RiderOfferRepository riderOfferRepository;
    private final DispatchStreamProducer dispatchStreamProducer;

    @Scheduled(fixedDelay = 5000)
    @Transactional
    public void expireOffers() {
        List<RiderOffer> expired = riderOfferRepository.findByStatusAndExpiresAtBefore(
                OfferStatus.PENDING, Instant.now());

        for (RiderOffer offer : expired) {
            offer.setStatus(OfferStatus.EXPIRED);
            riderOfferRepository.save(offer);

            if (offer.getOrder().getStatus() == OrderStatus.READY && offer.getOrder().getRider() == null) {
                dispatchStreamProducer.enqueueOrder(offer.getOrder().getId());
            }
        }
    }
}
