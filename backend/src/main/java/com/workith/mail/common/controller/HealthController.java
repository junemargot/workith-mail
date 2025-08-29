package com.workith.mail.common.controller;

import com.workith.mail.common.dto.ApiResponse;
import com.workith.mail.common.util.I18nUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Tag(name = "Health Check", description = "서버 상태 확인 API")
@RestController
@RequestMapping
@RequiredArgsConstructor
public class HealthController {

    @Operation(summary = "서버 상태 확인", description = "서버가 정상적으로 동작하는지 확인합니다.")
    @GetMapping("/health")
    public ApiResponse<Map<String, Object>> health() {
        Map<String, Object> healthStatus = new HashMap<>();
        healthStatus.put("status", "UP");
        healthStatus.put("timestamp", LocalDateTime.now());
        healthStatus.put("service", "Workith Mail API");
        healthStatus.put("version", "1.0.0");
        
        return ApiResponse.success(I18nUtils.getMessage("api.server.health"), healthStatus);
    }

    @Operation(summary = "루트 경로", description = "API 루트 경로입니다.")
    @GetMapping("/")
    public ApiResponse<Map<String, String>> root() {
        Map<String, String> info = new HashMap<>();
        info.put("service", "Workith Mail API");
        info.put("version", "1.0.0");
        info.put("docs", "/swagger-ui/index.html");
        
        return ApiResponse.success(I18nUtils.getMessage("api.server.welcome"), info);
    }
}