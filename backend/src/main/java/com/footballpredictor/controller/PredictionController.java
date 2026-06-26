package com.footballpredictor.controller;

import com.footballpredictor.dto.request.BatchPredictionRequest;
import com.footballpredictor.dto.request.PredictionRequest;
import com.footballpredictor.dto.response.BatchSubmitResponse;
import com.footballpredictor.dto.response.PredictionResponse;
import com.footballpredictor.security.CurrentUserService;
import com.footballpredictor.service.PredictionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/predictions")
@RequiredArgsConstructor
public class PredictionController {

    private final PredictionService predictionService;
    private final CurrentUserService currentUserService;

    @GetMapping("/me")
    public List<PredictionResponse> myPredictions(@AuthenticationPrincipal UserDetails userDetails) {
        return predictionService.getMyPredictions(currentUserService.requireUser(userDetails));
    }

    @PostMapping
    public PredictionResponse create(
            @Valid @RequestBody PredictionRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        return predictionService.createOrUpdate(currentUserService.requireUser(userDetails), request);
    }

    @PostMapping("/submit")
    public BatchSubmitResponse submitBatch(
            @Valid @RequestBody BatchPredictionRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        return predictionService.submitBatch(currentUserService.requireUser(userDetails), request);
    }
}
