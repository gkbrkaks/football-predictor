package com.footballpredictor.service;

import com.footballpredictor.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;

@Service
@RequiredArgsConstructor
public class PublicUserCodeService {

    private static final String PREFIX = "GP";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;

    public String generateUniqueCode() {
        for (int attempt = 0; attempt < 50; attempt++) {
            String code = PREFIX + "-" + (100000 + RANDOM.nextInt(900000));
            if (!userRepository.existsByPublicUserCode(code)) {
                return code;
            }
        }
        throw new IllegalStateException("Kullanıcı kodu üretilemedi");
    }
}
