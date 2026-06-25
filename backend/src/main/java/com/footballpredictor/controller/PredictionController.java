package com.footballpredictor.controller;

import com.footballpredictor.dto.request.BatchPredictionRequest;
import com.footballpredictor.dto.request.PredictionRequest;
import com.footballpredictor.dto.response.BatchSubmitResponse;
import com.footballpredictor.dto.response.PredictionResponse;
import com.footballpredictor.entity.User;
import com.footballpredictor.exception.ApiException;
import com.footballpredictor.repository.UserRepository;
import com.footballpredictor.service.PredictionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/predictions")
@RequiredArgsConstructor
public class PredictionController {

    private final PredictionService predictionService;
    private final UserRepository userRepository;

    @GetMapping("/me")
    public List<PredictionResponse> myPredictions(@AuthenticationPrincipal UserDetails userDetails) {
        return predictionService.getMyPredictions(getUser(userDetails));
    }

    @PostMapping
    public PredictionResponse create(
            @Valid @RequestBody PredictionRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        return predictionService.createOrUpdate(getUser(userDetails), request);
    }

    @PostMapping("/submit")
    public BatchSubmitResponse submitBatch(
            @Valid @RequestBody BatchPredictionRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        return predictionService.submitBatch(getUser(userDetails), request);
    }

    private User getUser(UserDetails userDetails) {
        if (userDetails == null) {
            throw new ApiException("Oturum geçersiz. Tekrar giriş yap.", HttpStatus.UNAUTHORIZED);
        }
        return userRepository.findByEmail(userDetails.getUsername())
                .orElseThrow(() -> new ApiException("User not found", HttpStatus.NOT_FOUND));
    }
}
