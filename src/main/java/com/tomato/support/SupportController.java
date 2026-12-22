package com.tomato.support;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/support")
@RequiredArgsConstructor
public class SupportController {

    private final SupportService supportService;

    @PostMapping("/ask")
    public ResponseEntity<SupportDtos.AskResponse> ask(@Valid @RequestBody SupportDtos.AskRequest req) {
        return ResponseEntity.ok(supportService.ask(req));
    }
}
