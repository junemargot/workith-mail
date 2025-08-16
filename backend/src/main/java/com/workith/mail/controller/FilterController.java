package com.workith.mail.controller;

import com.workith.mail.common.dto.ApiResponse;
import com.workith.mail.domain.enums.FilterActionType;
import com.workith.mail.domain.enums.FilterConditionType;
import com.workith.mail.domain.enums.FilterOperator;
import com.workith.mail.dto.FilterDto;
import com.workith.mail.service.FilterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.workith.mail.common.security.OAuth2UserPrincipal;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 필터 관리 API 컨트롤러
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/filters")
@RequiredArgsConstructor
@CrossOrigin(origins = {"http://localhost:3000", "http://localhost:5173"})
public class FilterController {

    private final FilterService filterService;

    /**
     * 필터 메타데이터 조회 (조건 타입, 연산자, 액션 타입)
     */
    @GetMapping("/metadata")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getFilterMetadata() {
        Map<String, Object> metadata = Map.of(
            "conditionTypes", Arrays.stream(FilterConditionType.values())
                .map(type -> Map.of(
                    "value", type.name(),
                    "label", type.getDescription()
                )).collect(Collectors.toList()),
            
            "operators", Arrays.stream(FilterOperator.values())
                .map(op -> Map.of(
                    "value", op.name(),
                    "label", op.getDescription()
                )).collect(Collectors.toList()),
            
            "actionTypes", Arrays.stream(FilterActionType.values())
                .map(action -> Map.of(
                    "value", action.name(),
                    "label", action.getDescription()
                )).collect(Collectors.toList())
        );
        
        return ResponseEntity.ok(ApiResponse.success(metadata));
    }

    /**
     * 사용자의 모든 필터 조회
     */
    @GetMapping
    public ResponseEntity<ApiResponse<List<FilterDto.SummaryResponse>>> getUserFilters(
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("인증이 필요합니다"));
        }
        
        UUID userId = principal.getId();
        List<FilterDto.SummaryResponse> filters = filterService.getUserFilters(userId);
        
        return ResponseEntity.ok(ApiResponse.success(filters));
    }

    /**
     * 필터 상세 조회
     */
    @GetMapping("/{filterId}")
    public ResponseEntity<ApiResponse<FilterDto.Response>> getFilter(
            @PathVariable UUID filterId,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("인증이 필요합니다"));
        }
        
        UUID userId = principal.getId();
        FilterDto.Response filter = filterService.getFilter(userId, filterId);
        
        return ResponseEntity.ok(ApiResponse.success(filter));
    }

    /**
     * 필터 생성
     */
    @PostMapping
    public ResponseEntity<ApiResponse<FilterDto.Response>> createFilter(
            @Valid @RequestBody FilterDto.CreateRequest request,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("인증이 필요합니다"));
        }
        
        UUID userId = principal.getId();
        FilterDto.Response filter = filterService.createFilter(userId, request);
        
        log.info("필터 생성 API 호출: 사용자={}, 필터명={}", userId, request.getName());
        
        return ResponseEntity.ok(ApiResponse.success("필터가 생성되었습니다.", filter));
    }

    /**
     * 필터 수정
     */
    @PutMapping("/{filterId}")
    public ResponseEntity<ApiResponse<FilterDto.Response>> updateFilter(
            @PathVariable UUID filterId,
            @Valid @RequestBody FilterDto.UpdateRequest request,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("인증이 필요합니다"));
        }
        
        UUID userId = principal.getId();
        FilterDto.Response filter = filterService.updateFilter(userId, filterId, request);
        
        log.info("필터 수정 API 호출: 사용자={}, 필터ID={}", userId, filterId);
        
        return ResponseEntity.ok(ApiResponse.success("필터가 수정되었습니다.", filter));
    }

    /**
     * 필터 삭제
     */
    @DeleteMapping("/{filterId}")
    public ResponseEntity<ApiResponse<Void>> deleteFilter(
            @PathVariable UUID filterId,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("인증이 필요합니다"));
        }
        
        UUID userId = principal.getId();
        filterService.deleteFilter(userId, filterId);
        
        log.info("필터 삭제 API 호출: 사용자={}, 필터ID={}", userId, filterId);
        
        return ResponseEntity.ok(ApiResponse.success("필터가 삭제되었습니다."));
    }

    /**
     * 필터 우선순위 변경
     */
    @PutMapping("/priority")
    public ResponseEntity<ApiResponse<Void>> updateFilterPriority(
            @Valid @RequestBody List<FilterDto.PriorityUpdateRequest> requests,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("인증이 필요합니다"));
        }
        
        UUID userId = principal.getId();
        filterService.updateFilterPriority(userId, requests);
        
        log.info("필터 우선순위 변경 API 호출: 사용자={}, 변경 수={}", userId, requests.size());
        
        return ResponseEntity.ok(ApiResponse.success("필터 우선순위가 변경되었습니다."));
    }

    /**
     * 필터 활성화/비활성화 일괄 처리
     */
    @PutMapping("/status")
    public ResponseEntity<ApiResponse<Void>> updateFiltersStatus(
            @Valid @RequestBody FilterDto.BulkStatusUpdateRequest request,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("인증이 필요합니다"));
        }
        
        UUID userId = principal.getId();
        filterService.updateFiltersStatus(userId, request);
        
        String action = request.getIsActive() ? "활성화" : "비활성화";
        log.info("필터 {} API 호출: 사용자={}, 필터 수={}", action, userId, request.getFilterIds().size());
        
        return ResponseEntity.ok(ApiResponse.success(
                String.format("선택한 필터들이 %s되었습니다.", action)));
    }

    /**
     * 특정 메시지에 필터 적용 (수동 실행)
     */
    @PostMapping("/apply/{messageId}")
    public ResponseEntity<ApiResponse<List<String>>> applyFiltersToMessage(
            @PathVariable UUID messageId,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("인증이 필요합니다"));
        }
        
        List<String> appliedActions = filterService.applyFiltersToMessage(messageId);
        
        log.info("필터 수동 적용 API 호출: 메시지={}, 적용 액션 수={}", messageId, appliedActions.size());
        
        return ResponseEntity.ok(ApiResponse.success(
                String.format("필터가 적용되었습니다. (액션 %d개 실행)", appliedActions.size()), appliedActions));
    }

    /**
     * 필터 테스트
     */
    @PostMapping("/{filterId}/test")
    public ResponseEntity<ApiResponse<FilterDto.TestResult>> testFilter(
            @PathVariable UUID filterId,
            @Valid @RequestBody FilterDto.TestRequest request,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("인증이 필요합니다"));
        }
        
        UUID userId = principal.getId();
        FilterDto.TestResult result = filterService.testFilter(userId, filterId, request);
        
        log.info("필터 테스트 API 호출: 사용자={}, 필터ID={}, 메시지ID={}, 매치={}", 
                userId, filterId, request.getMessageId(), result.getMatched());
        
        return ResponseEntity.ok(ApiResponse.success("필터 테스트가 완료되었습니다.", result));
    }

    /**
     * 필터 복사
     */
    @PostMapping("/{filterId}/copy")
    public ResponseEntity<ApiResponse<FilterDto.Response>> copyFilter(
            @PathVariable UUID filterId,
            @RequestBody(required = false) Map<String, String> params,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("인증이 필요합니다"));
        }
        
        UUID userId = principal.getId();
        
        // 기존 필터 조회
        FilterDto.Response originalFilter = filterService.getFilter(userId, filterId);
        
        // 복사본 생성 요청 구성
        FilterDto.CreateRequest copyRequest = new FilterDto.CreateRequest();
        copyRequest.setName(params != null && params.containsKey("name") ? 
                          params.get("name") : originalFilter.getName() + " (복사본)");
        copyRequest.setDescription(originalFilter.getDescription());
        copyRequest.setIsActive(false); // 복사본은 비활성화 상태로 생성
        copyRequest.setApplyToExisting(originalFilter.getApplyToExisting());
        
        // 조건 복사
        List<FilterDto.ConditionRequest> conditions = originalFilter.getConditions().stream()
                .map(cond -> {
                    FilterDto.ConditionRequest condReq = new FilterDto.ConditionRequest();
                    condReq.setConditionType(cond.getConditionType());
                    condReq.setOperator(cond.getOperator());
                    condReq.setValue(cond.getValue());
                    condReq.setCaseSensitive(cond.getCaseSensitive());
                    condReq.setIsRegex(cond.getIsRegex());
                    return condReq;
                }).collect(Collectors.toList());
        copyRequest.setConditions(conditions);
        
        // 액션 복사
        List<FilterDto.ActionRequest> actions = originalFilter.getActions().stream()
                .map(action -> {
                    FilterDto.ActionRequest actionReq = new FilterDto.ActionRequest();
                    actionReq.setActionType(action.getActionType());
                    actionReq.setActionValue(action.getActionValue());
                    actionReq.setSortOrder(action.getSortOrder());
                    return actionReq;
                }).collect(Collectors.toList());
        copyRequest.setActions(actions);
        
        FilterDto.Response copiedFilter = filterService.createFilter(userId, copyRequest);
        
        log.info("필터 복사 API 호출: 사용자={}, 원본={}, 복사본={}", 
                userId, filterId, copiedFilter.getId());
        
        return ResponseEntity.ok(ApiResponse.success("필터가 복사되었습니다.", copiedFilter));
    }

    /**
     * 필터 가져오기/내보내기 (JSON 형태)
     */
    @GetMapping("/{filterId}/export")
    public ResponseEntity<ApiResponse<FilterDto.Response>> exportFilter(
            @PathVariable UUID filterId,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("인증이 필요합니다"));
        }
        
        UUID userId = principal.getId();
        FilterDto.Response filter = filterService.getFilter(userId, filterId);
        
        // ID와 사용자별 정보는 제거하고 순수 설정만 반환
        filter.setId(null);
        filter.setCreatedAt(null);
        filter.setUpdatedAt(null);
        filter.setStats(null);
        
        return ResponseEntity.ok(ApiResponse.success(filter));
    }

    /**
     * 필터 가져오기
     */
    @PostMapping("/import")
    public ResponseEntity<ApiResponse<FilterDto.Response>> importFilter(
            @Valid @RequestBody FilterDto.CreateRequest request,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("인증이 필요합니다"));
        }
        
        UUID userId = principal.getId();
        
        // 가져온 필터는 비활성화 상태로 생성
        request.setIsActive(false);
        
        FilterDto.Response filter = filterService.createFilter(userId, request);
        
        log.info("필터 가져오기 API 호출: 사용자={}, 필터명={}", userId, request.getName());
        
        return ResponseEntity.ok(ApiResponse.success("필터를 가져왔습니다.", filter));
    }

    /**
     * 필터 사용 통계 조회
     */
    @GetMapping("/statistics")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getFilterStatistics(
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("인증이 필요합니다"));
        }
        
        UUID userId = principal.getId();
        List<FilterDto.SummaryResponse> filters = filterService.getUserFilters(userId);
        
        long totalFilters = filters.size();
        long activeFilters = filters.stream()
                .mapToLong(f -> f.getIsActive() ? 1 : 0)
                .sum();
        
        long totalExecutions = filters.stream()
                .mapToLong(f -> f.getStats() != null ? f.getStats().getExecutionCount() : 0)
                .sum();
        
        Map<String, Object> statistics = Map.of(
            "totalFilters", totalFilters,
            "activeFilters", activeFilters,
            "inactiveFilters", totalFilters - activeFilters,
            "totalExecutions", totalExecutions,
            "topFilters", filters.stream()
                .filter(f -> f.getStats() != null && f.getStats().getExecutionCount() > 0)
                .sorted((f1, f2) -> Long.compare(
                    f2.getStats().getExecutionCount(), 
                    f1.getStats().getExecutionCount()))
                .limit(5)
                .collect(Collectors.toList())
        );
        
        return ResponseEntity.ok(ApiResponse.success(statistics));
    }
}