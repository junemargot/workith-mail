package com.workith.mail.controller;

import com.workith.mail.common.dto.ApiResponse;
import com.workith.mail.common.util.I18nUtils;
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
            return ResponseEntity.status(401).body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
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
            return ResponseEntity.status(401).body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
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
            return ResponseEntity.status(401).body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }
        
        UUID userId = principal.getId();
        FilterDto.Response filter = filterService.createFilter(userId, request);
        
        log.info(I18nUtils.getMessage("log.filter.createApi", new Object[]{userId, request.getName()}, null));
        
        return ResponseEntity.ok(ApiResponse.success(I18nUtils.getMessage("controller.filter.created"), filter));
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
            return ResponseEntity.status(401).body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }
        
        UUID userId = principal.getId();
        FilterDto.Response filter = filterService.updateFilter(userId, filterId, request);
        
        log.info(I18nUtils.getMessage("log.filter.updateApi", new Object[]{userId, filterId}, null));
        
        return ResponseEntity.ok(ApiResponse.success(I18nUtils.getMessage("controller.filter.updated"), filter));
    }

    /**
     * 필터 삭제
     */
    @DeleteMapping("/{filterId}")
    public ResponseEntity<ApiResponse<Void>> deleteFilter(
            @PathVariable UUID filterId,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(401).body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }
        
        UUID userId = principal.getId();
        filterService.deleteFilter(userId, filterId);
        
        log.info(I18nUtils.getMessage("log.filter.deleteApi", new Object[]{userId, filterId}, null));
        
        return ResponseEntity.ok(ApiResponse.success(I18nUtils.getMessage("controller.filter.deleted")));
    }

    /**
     * 필터 우선순위 변경
     */
    @PutMapping("/priority")
    public ResponseEntity<ApiResponse<Void>> updateFilterPriority(
            @Valid @RequestBody List<FilterDto.PriorityUpdateRequest> requests,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(401).body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }
        
        UUID userId = principal.getId();
        filterService.updateFilterPriority(userId, requests);
        
        log.info(I18nUtils.getMessage("log.filter.priorityUpdateApi", new Object[]{userId, requests.size()}, null));
        
        return ResponseEntity.ok(ApiResponse.success(I18nUtils.getMessage("controller.filter.priorityChanged")));
    }

    /**
     * 필터 활성화/비활성화 일괄 처리
     */
    @PutMapping("/status")
    public ResponseEntity<ApiResponse<Void>> updateFiltersStatus(
            @Valid @RequestBody FilterDto.BulkStatusUpdateRequest request,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(401).body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }
        
        UUID userId = principal.getId();
        filterService.updateFiltersStatus(userId, request);
        
                    String action = request.getIsActive() ? I18nUtils.getMessage("filter.activate") : I18nUtils.getMessage("filter.deactivate");
        log.info(I18nUtils.getMessage("log.filter.bulkStatusUpdateApi", new Object[]{action, userId, request.getFilterIds().size()}, null));
        
                return ResponseEntity.ok(ApiResponse.success(
            I18nUtils.getMessage("filter.statusUpdateContent", new Object[]{action}, null)));
    }

    /**
     * 특정 메시지에 필터 적용 (수동 실행)
     */
    @PostMapping("/apply/{messageId}")
    public ResponseEntity<ApiResponse<List<String>>> applyFiltersToMessage(
            @PathVariable UUID messageId,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(401).body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }
        
        List<String> appliedActions = filterService.applyFiltersToMessage(messageId);
        
        log.info(I18nUtils.getMessage("log.filter.applyManualApi", new Object[]{messageId, appliedActions.size()}, null));
        
                return ResponseEntity.ok(ApiResponse.success(
            I18nUtils.getMessage("controller.filter.applied", new Object[]{appliedActions.size()}, null), appliedActions));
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
            return ResponseEntity.status(401).body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }
        
        UUID userId = principal.getId();
        FilterDto.TestResult result = filterService.testFilter(userId, filterId, request);
        
        log.info(I18nUtils.getMessage("log.filter.testApi", new Object[]{userId, filterId, request.getMessageId(), result.getMatched()}, null));
        
        return ResponseEntity.ok(ApiResponse.success(I18nUtils.getMessage("controller.filter.testCompleted"), result));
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
            return ResponseEntity.status(401).body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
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
        
        log.info(I18nUtils.getMessage("log.filter.copyApi", new Object[]{userId, filterId, copiedFilter.getId()}, null));
        
        return ResponseEntity.ok(ApiResponse.success(I18nUtils.getMessage("controller.filter.copied"), copiedFilter));
    }

    /**
     * 필터 가져오기/내보내기 (JSON 형태)
     */
    @GetMapping("/{filterId}/export")
    public ResponseEntity<ApiResponse<FilterDto.Response>> exportFilter(
            @PathVariable UUID filterId,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(401).body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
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
            return ResponseEntity.status(401).body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }
        
        UUID userId = principal.getId();
        
        // 가져온 필터는 비활성화 상태로 생성
        request.setIsActive(false);
        
        FilterDto.Response filter = filterService.createFilter(userId, request);
        
        log.info(I18nUtils.getMessage("log.filter.importApi", new Object[]{userId, request.getName()}, null));
        
        return ResponseEntity.ok(ApiResponse.success(I18nUtils.getMessage("controller.filter.imported"), filter));
    }

    /**
     * 필터 사용 통계 조회
     */
    @GetMapping("/statistics")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getFilterStatistics(
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(401).body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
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