package com.ninetyduel.service;

import com.ninetyduel.dto.request.UserReportRequest;
import com.ninetyduel.entity.User;
import com.ninetyduel.entity.UserReport;
import com.ninetyduel.exception.ApiException;
import com.ninetyduel.repository.UserReportRepository;
import com.ninetyduel.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserReportService {

    private final UserReportRepository userReportRepository;
    private final UserRepository userRepository;

    @Transactional
    public void reportUser(User reporter, Long reportedUserId, UserReportRequest request) {
        if (reporter.getId().equals(reportedUserId)) {
            throw new ApiException("Kendini şikayet edemezsin", HttpStatus.BAD_REQUEST);
        }
        User reported = userRepository.findById(reportedUserId)
                .orElseThrow(() -> new ApiException("Kullanıcı bulunamadı", HttpStatus.NOT_FOUND));
        userReportRepository.save(UserReport.builder()
                .reporter(reporter)
                .reported(reported)
                .reason(request.getReason().trim())
                .build());
    }
}
