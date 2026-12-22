package com.tomato.support;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

public class SupportDtos {

    @Data
    public static class AskRequest {
        @NotNull
        private UUID orderId;

        @NotBlank
        private String question;
    }

    public record AskResponse(
            UUID orderId,
            String status,
            String delayClassification,
            Integer etaMinutes,
            String answer
    ) {}
}
