package com.footballpredictor.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Name of the active football data provider ({@code football.data.provider}).
 * Matches are namespaced by it: external ids of different providers never mix.
 */
@Component
public class ActiveDataProvider {

    private final String name;

    public ActiveDataProvider(@Value("${football.data.provider:api-football}") String name) {
        this.name = name;
    }

    public String name() {
        return name;
    }
}
