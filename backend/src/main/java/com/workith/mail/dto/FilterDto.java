package com.workith.mail.dto;

import com.workith.mail.domain.enums.FilterActionType;
import com.workith.mail.domain.enums.FilterConditionType;
import com.workith.mail.domain.enums.FilterOperator;
import com.workith.mail.domain.enums.GroupOperator;
import lombok.Data;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 필터 관련 DTO 클래스들
 */
public class FilterDto {

    /**
     * 필터 생성 요청 DTO
     */
    @Data
    public static class CreateRequest {
        @NotBlank(message = "필터 이름은 필수입니다")
        @Size(max = 100, message = "필터 이름은 100자를 초과할 수 없습니다")
        private String name;

        @Size(max = 500, message = "설명은 500자를 초과할 수 없습니다")
        private String description;

        private Boolean isActive = true;
        private Integer priority;
        private Boolean applyToExisting = false;

        @Valid
        @NotNull(message = "조건은 최소 하나 이상 필요합니다")
        @Size(min = 1, message = "조건은 최소 하나 이상 필요합니다")
        private List<ConditionRequest> conditions;

        @Valid
        @NotNull(message = "액션은 최소 하나 이상 필요합니다")
        @Size(min = 1, message = "액션은 최소 하나 이상 필요합니다")
        private List<ActionRequest> actions;
    }

    /**
     * 필터 수정 요청 DTO
     */
    @Data
    public static class UpdateRequest {
        @NotBlank(message = "필터 이름은 필수입니다")
        @Size(max = 100, message = "필터 이름은 100자를 초과할 수 없습니다")
        private String name;

        @Size(max = 500, message = "설명은 500자를 초과할 수 없습니다")
        private String description;

        private Boolean isActive;
        private Boolean applyToExisting;

        @Valid
        private List<ConditionRequest> conditions;

        @Valid
        private List<ActionRequest> actions;
    }

    /**
     * 조건 요청 DTO
     */
    @Data
    public static class ConditionRequest {
        @NotNull(message = "조건 타입은 필수입니다")
        private FilterConditionType conditionType;

        @NotNull(message = "연산자는 필수입니다")
        private FilterOperator operator;

        private String value;
        private Boolean caseSensitive = false;
        private Boolean isRegex = false;
    }

    /**
     * 액션 요청 DTO
     */
    @Data
    public static class ActionRequest {
        @NotNull(message = "액션 타입은 필수입니다")
        private FilterActionType actionType;

        private String actionValue;
        private Integer sortOrder = 0;
    }

    /**
     * 필터 응답 DTO
     */
    @Data
    public static class Response {
        private UUID id;
        private String name;
        private String description;
        private Boolean isActive;
        private Integer priority;
        private Boolean applyToExisting;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
        private List<ConditionResponse> conditions;
        private List<ActionResponse> actions;
        private FilterStats stats;
    }

    /**
     * 조건 응답 DTO
     */
    @Data
    public static class ConditionResponse {
        private UUID id;
        private FilterConditionType conditionType;
        private FilterOperator operator;
        private String value;
        private Boolean caseSensitive;
        private Boolean isRegex;
    }

    /**
     * 액션 응답 DTO
     */
    @Data
    public static class ActionResponse {
        private UUID id;
        private FilterActionType actionType;
        private String actionValue;
        private Integer sortOrder;
    }

    /**
     * 필터 간단 응답 DTO (목록용)
     */
    @Data
    public static class SummaryResponse {
        private UUID id;
        private String name;
        private String description;
        private Boolean isActive;
        private Integer priority;
        private Integer conditionCount;
        private Integer actionCount;
        private LocalDateTime createdAt;
        private FilterStats stats;
    }

    /**
     * 필터 우선순위 변경 요청 DTO
     */
    @Data
    public static class PriorityUpdateRequest {
        @NotNull(message = "필터 ID는 필수입니다")
        private UUID filterId;

        @NotNull(message = "새 우선순위는 필수입니다")
        private Integer newPriority;
    }

    /**
     * 필터 테스트 요청 DTO
     */
    @Data
    public static class TestRequest {
        @NotNull(message = "테스트할 메시지 ID는 필수입니다")
        private UUID messageId;
    }

    /**
     * 필터 테스트 결과 DTO
     */
    @Data
    public static class TestResult {
        private UUID messageId;
        private Boolean matched;
        private List<String> matchedConditions;
        private List<String> appliedActions;
        private String reason;
    }

    /**
     * 필터 통계 DTO
     */
    @Data
    public static class FilterStats {
        private Long executionCount;
        private Double averageExecutionTime;
        private LocalDateTime lastExecuted;
        private Long messagesProcessed;
    }

    /**
     * 필터 일괄 활성화/비활성화 요청 DTO
     */
    @Data
    public static class BulkStatusUpdateRequest {
        @NotNull(message = "필터 ID 목록은 필수입니다")
        @Size(min = 1, message = "최소 하나 이상의 필터 ID가 필요합니다")
        private List<UUID> filterIds;

        @NotNull(message = "활성화 상태는 필수입니다")
        private Boolean isActive;
    }

    /**
     * 필터 실행 로그 응답 DTO
     */
    @Data
    public static class ExecutionLogResponse {
        private UUID id;
        private UUID filterId;
        private String filterName;
        private UUID messageId;
        private String messageSubject;
        private LocalDateTime executedAt;
        private List<String> actionsApplied;
        private Integer executionTimeMs;
    }

    /**
     * 필터 검색 요청 DTO
     */
    @Data
    public static class SearchRequest {
        private String name;
        private Boolean isActive;
        private FilterConditionType conditionType;
        private FilterActionType actionType;
        private String sortBy = "priority";
        private String sortDirection = "asc";
        private Integer page = 0;
        private Integer size = 20;
    }
}