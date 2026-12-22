package com.tomato.payment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomato.common.ApiException;
import com.tomato.order.Order;
import com.tomato.order.OrderRepository;
import com.tomato.order.PaymentStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PaymentWebhookService {

    private final PaymentEventRepository paymentEventRepository;
    private final OrderRepository orderRepository;
    private final ObjectMapper objectMapper;

    @Value("${app.payment.webhook-secret}")
    private String webhookSecret;

    @Transactional
    public void handleWebhook(String signatureHeader, String rawBody) {
        if (signatureHeader == null || signatureHeader.isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Missing X-Signature header");
        }

        String timestamp = null;
        String v1Signature = null;
        for (String part : signatureHeader.split(",")) {
            String[] kv = part.trim().split("=", 2);
            if (kv.length == 2) {
                if ("t".equals(kv[0])) timestamp = kv[1];
                if ("v1".equals(kv[0])) v1Signature = kv[1];
            }
        }

        if (timestamp == null || v1Signature == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid X-Signature format");
        }

        long ts;
        try {
            ts = Long.parseLong(timestamp);
        } catch (NumberFormatException e) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid signature timestamp");
        }

        long now = Instant.now().getEpochSecond();
        if (Math.abs(now - ts) > 300) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Webhook timestamp expired");
        }

        String expectedSig = computeHmacSha256(webhookSecret, timestamp + "." + rawBody);
        if (!MessageDigest.isEqual(
                expectedSig.getBytes(StandardCharsets.UTF_8),
                v1Signature.toLowerCase().getBytes(StandardCharsets.UTF_8))) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid webhook signature");
        }

        JsonNode root;
        try {
            root = objectMapper.readTree(rawBody);
        } catch (Exception e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid JSON payload");
        }

        String eventId = root.path("id").asText(null);
        String eventType = root.path("type").asText(null);
        String orderIdStr = root.path("data").path("order_id").asText(null);

        if (eventId == null || eventType == null || orderIdStr == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Missing required webhook fields");
        }

        if (paymentEventRepository.existsByEventId(eventId)) {
            return; // Idempotent: already processed
        }

        UUID orderId = UUID.fromString(orderIdStr);
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));

        if ("payment.succeeded".equals(eventType)) {
            order.setPaymentStatus(PaymentStatus.SUCCEEDED);
        } else if ("payment.failed".equals(eventType)) {
            order.setPaymentStatus(PaymentStatus.FAILED);
        }
        order.setUpdatedAt(Instant.now());
        orderRepository.save(order);

        paymentEventRepository.save(PaymentEvent.builder()
                .eventId(eventId)
                .orderId(orderId)
                .eventType(eventType)
                .build());
    }

    private String computeHmacSha256(String secret, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] rawHmac = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(rawHmac);
        } catch (Exception e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to verify signature");
        }
    }
}
