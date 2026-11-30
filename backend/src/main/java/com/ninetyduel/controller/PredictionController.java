package com.ninetyduel.controller;

import com.ninetyduel.dto.request.BatchPredictionRequest;
import com.ninetyduel.dto.request.PredictionRequest;
import com.ninetyduel.dto.response.BatchSubmitResponse;
import com.ninetyduel.dto.response.PredictionResponse;
import com.ninetyduel.security.CurrentUserService;
import com.ninetyduel.service.PredictionService;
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
