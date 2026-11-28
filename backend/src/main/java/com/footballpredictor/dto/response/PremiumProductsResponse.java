package com.footballpredictor.dto.response;

import java.util.List;

/** Store product ids the app should load and offer. */
public record PremiumProductsResponse(List<String> apple, List<String> google) {}
