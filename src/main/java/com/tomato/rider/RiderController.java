package com.tomato.rider;

import com.tomato.dispatch.DispatchService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/riders")
@RequiredArgsConstructor
public class RiderController {

    private final RiderService riderService;
    private final DispatchService dispatchService;

    @PostMapping("/{id}/location")
    @PreAuthorize("hasAnyRole('RIDER', 'ADMIN')")
    public ResponseEntity<Map<String, String>> updateLocation(
            @PathVariable UUID id,
            @Valid @RequestBody RiderLocationDtos.LocationUpdateRequest req) {
        riderService.updateLocation(id, req.getLat(), req.getLng());
        return ResponseEntity.ok(Map.of("status", "ok"));
    }

    @GetMapping("/{id}/offers")
    @PreAuthorize("hasAnyRole('RIDER', 'ADMIN')")
    public ResponseEntity<Map<String, Object>> getOffers(@PathVariable UUID id) {
        return ResponseEntity.ok(Map.of("offers", dispatchService.getPendingOffers(id)));
    }

    @PostMapping("/{id}/offers/{offerId}/accept")
    @PreAuthorize("hasAnyRole('RIDER', 'ADMIN')")
    public ResponseEntity<Map<String, String>> acceptOffer(
            @PathVariable UUID id,
            @PathVariable UUID offerId) {
        dispatchService.acceptOffer(id, offerId);
        return ResponseEntity.ok(Map.of("status", "accepted"));
    }
}
