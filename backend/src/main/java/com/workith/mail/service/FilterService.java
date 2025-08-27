package com.workith.mail.service;

import com.workith.mail.common.exception.BusinessException;
import com.workith.mail.common.util.I18nUtils;
import com.workith.mail.domain.entity.*;
import com.workith.mail.domain.enums.FilterActionType;
import com.workith.mail.domain.enums.FilterConditionType;
import com.workith.mail.domain.enums.FilterOperator;
import com.workith.mail.dto.FilterDto;
import com.workith.mail.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 필터 서비스
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FilterService {

    private final MailFilterRepository mailFilterRepository;
    private final FilterConditionRepository filterConditionRepository;
    private final FilterActionRepository filterActionRepository;
    private final FilterExecutionLogRepository filterExecutionLogRepository;
    private final MessageRepository messageRepository;
    private final MailboxRepository mailboxRepository;
    private final UserService userService;

    /**
     * 사용자의 모든 필터 조회
     */
    public List<FilterDto.SummaryResponse> getUserFilters(UUID userId) {
        User user = userService.findById(userId).orElseThrow(() -> new BusinessException(I18nUtils.getMessage("filter.userNotFound")));
        List<MailFilter> filters = mailFilterRepository.findByUserOrderByPriorityAscCreatedAtAsc(user);
        
        return filters.stream()
                .map(this::convertToSummaryResponse)
                .collect(Collectors.toList());
    }

    /**
     * 필터 상세 조회
     */
    public FilterDto.Response getFilter(UUID userId, UUID filterId) {
        User user = userService.findById(userId).orElseThrow(() -> new BusinessException(I18nUtils.getMessage("filter.userNotFound")));
        MailFilter filter = findFilterByIdAndUser(filterId, user);
        
        return convertToResponse(filter);
    }

    /**
     * 필터 생성
     */
    @Transactional
    public FilterDto.Response createFilter(UUID userId, FilterDto.CreateRequest request) {
        User user = userService.findById(userId).orElseThrow(() -> new BusinessException(I18nUtils.getMessage("filter.userNotFound")));
        
        // 우선순위 설정
        Integer priority = request.getPriority();
        if (priority == null) {
            priority = mailFilterRepository.getNextPriority(user);
        }
        
        // 필터 생성
        MailFilter filter = MailFilter.builder()
                .user(user)
                .name(request.getName())
                .description(request.getDescription())
                .isActive(request.getIsActive())
                .priority(priority)
                .applyToExisting(request.getApplyToExisting())
                .build();
        
        filter = mailFilterRepository.save(filter);
        
        // 조건 생성
        for (FilterDto.ConditionRequest conditionReq : request.getConditions()) {
            FilterCondition condition = FilterCondition.builder()
                    .filter(filter)
                    .conditionType(conditionReq.getConditionType())
                    .operator(conditionReq.getOperator())
                    .value(conditionReq.getValue())
                    .caseSensitive(conditionReq.getCaseSensitive())
                    .isRegex(conditionReq.getIsRegex())
                    .build();
            
            filterConditionRepository.save(condition);
            filter.addCondition(condition);
        }
        
        // 액션 생성
        for (FilterDto.ActionRequest actionReq : request.getActions()) {
            FilterAction action = FilterAction.builder()
                    .filter(filter)
                    .actionType(actionReq.getActionType())
                    .actionValue(actionReq.getActionValue())
                    .sortOrder(actionReq.getSortOrder())
                    .build();
            
            filterActionRepository.save(action);
            filter.addAction(action);
        }
        
        log.info(I18nUtils.getMessage("filter.created", new Object[]{userId, request.getName(), filter.getId()}, null));
        
        return convertToResponse(filter);
    }

    /**
     * 필터 수정
     */
    @Transactional
    public FilterDto.Response updateFilter(UUID userId, UUID filterId, FilterDto.UpdateRequest request) {
        User user = userService.findById(userId).orElseThrow(() -> new BusinessException(I18nUtils.getMessage("filter.userNotFound")));
        MailFilter filter = findFilterByIdAndUser(filterId, user);
        
        // 기본 정보 업데이트
        filter.updateInfo(request.getName(), request.getDescription());
        
        if (request.getIsActive() != null) {
            if (!request.getIsActive().equals(filter.getIsActive())) {
                filter.toggleActive();
            }
        }
        
        // 기존 조건과 액션 삭제 후 재생성
        if (request.getConditions() != null) {
            filterConditionRepository.deleteAll(filter.getConditions());
            filter.getConditions().clear();
            
            for (FilterDto.ConditionRequest conditionReq : request.getConditions()) {
                FilterCondition condition = FilterCondition.builder()
                        .filter(filter)
                        .conditionType(conditionReq.getConditionType())
                        .operator(conditionReq.getOperator())
                        .value(conditionReq.getValue())
                        .caseSensitive(conditionReq.getCaseSensitive())
                        .isRegex(conditionReq.getIsRegex())
                        .build();
                
                filterConditionRepository.save(condition);
                filter.addCondition(condition);
            }
        }
        
        if (request.getActions() != null) {
            filterActionRepository.deleteAll(filter.getActions());
            filter.getActions().clear();
            
            for (FilterDto.ActionRequest actionReq : request.getActions()) {
                FilterAction action = FilterAction.builder()
                        .filter(filter)
                        .actionType(actionReq.getActionType())
                        .actionValue(actionReq.getActionValue())
                        .sortOrder(actionReq.getSortOrder())
                        .build();
                
                filterActionRepository.save(action);
                filter.addAction(action);
            }
        }
        
        log.info(I18nUtils.getMessage("filter.updated", new Object[]{userId, request.getName(), filterId}, null));
        
        return convertToResponse(filter);
    }

    /**
     * 필터 삭제
     */
    @Transactional
    public void deleteFilter(UUID userId, UUID filterId) {
        User user = userService.findById(userId).orElseThrow(() -> new BusinessException(I18nUtils.getMessage("filter.userNotFound")));
        MailFilter filter = findFilterByIdAndUser(filterId, user);
        
        mailFilterRepository.delete(filter);
        
        log.info(I18nUtils.getMessage("filter.deleted", new Object[]{userId, filterId}, null));
    }

    /**
     * 필터 우선순위 변경
     */
    @Transactional
    public void updateFilterPriority(UUID userId, List<FilterDto.PriorityUpdateRequest> requests) {
        User user = userService.findById(userId).orElseThrow(() -> new BusinessException(I18nUtils.getMessage("filter.userNotFound")));
        
        for (FilterDto.PriorityUpdateRequest request : requests) {
            MailFilter filter = findFilterByIdAndUser(request.getFilterId(), user);
            filter.updatePriority(request.getNewPriority());
            mailFilterRepository.save(filter);
        }
        
        log.info(I18nUtils.getMessage("filter.priorityUpdateComplete", new Object[]{userId, requests.size()}, null));
    }

    /**
     * 필터 활성화/비활성화 일괄 처리
     */
    @Transactional
    public void updateFiltersStatus(UUID userId, FilterDto.BulkStatusUpdateRequest request) {
        User user = userService.findById(userId).orElseThrow(() -> new BusinessException(I18nUtils.getMessage("filter.userNotFound")));
        
        List<MailFilter> filters = mailFilterRepository.findAllById(request.getFilterIds());
        
        // 사용자 소유 필터만 필터링
        filters = filters.stream()
                .filter(filter -> filter.getUser().getId().equals(userId))
                .collect(Collectors.toList());
        
        for (MailFilter filter : filters) {
            if (!request.getIsActive().equals(filter.getIsActive())) {
                filter.toggleActive();
            }
        }
        
        mailFilterRepository.saveAll(filters);
        
        log.info(I18nUtils.getMessage("filter.statusUpdateComplete", 
                new Object[]{userId, filters.size(), request.getIsActive()}, null));
    }

    /**
     * 메시지에 필터 적용
     */
    @Transactional
    public List<String> applyFiltersToMessage(UUID messageId) {
        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new IllegalArgumentException(I18nUtils.getMessage("filter.messageNotFound", new Object[]{messageId}, null)));
        
        User user = message.getUser();
        List<MailFilter> activeFilters = mailFilterRepository
                .findByUserAndIsActiveTrueOrderByPriorityAscCreatedAtAsc(user);
        
        List<String> appliedActions = new ArrayList<>();
        
        for (MailFilter filter : activeFilters) {
            long startTime = System.currentTimeMillis();
            
            if (evaluateFilterConditions(filter, message)) {
                List<String> actions = applyFilterActions(filter, message);
                appliedActions.addAll(actions);
                
                // 실행 로그 기록
                long executionTime = System.currentTimeMillis() - startTime;
                FilterExecutionLog executionLog = FilterExecutionLog.builder()
                        .filter(filter)
                        .message(message)
                        .actionsApplied(actions)
                        .executionTimeMs((int) executionTime)
                        .build();
                
                filterExecutionLogRepository.save(executionLog);
                
                log.debug(I18nUtils.getMessage("filter.applied", 
                        new Object[]{filter.getName(), messageId, actions.size(), executionTime}, null));
            }
        }
        
        return appliedActions;
    }

    /**
     * 필터 테스트
     */
    public FilterDto.TestResult testFilter(UUID userId, UUID filterId, FilterDto.TestRequest request) {
        User user = userService.findById(userId).orElseThrow(() -> new BusinessException(I18nUtils.getMessage("filter.userNotFound")));
        MailFilter filter = findFilterByIdAndUser(filterId, user);
        
        Message message = messageRepository.findById(request.getMessageId())
                .orElseThrow(() -> new IllegalArgumentException(I18nUtils.getMessage("filter.messageNotFound", new Object[]{request.getMessageId()}, null)));
        
        // 메시지 소유자 확인
        if (!message.getUser().getId().equals(userId)) {
            throw new IllegalArgumentException(I18nUtils.getMessage("filter.otherUserMessage"));
        }
        
        FilterDto.TestResult result = new FilterDto.TestResult();
        result.setMessageId(request.getMessageId());
        
        List<String> matchedConditions = new ArrayList<>();
        boolean matched = evaluateFilterConditions(filter, message, matchedConditions);
        
        result.setMatched(matched);
        result.setMatchedConditions(matchedConditions);
        
        if (matched) {
            List<String> wouldApplyActions = filter.getActions().stream()
                    .map(action -> action.getActionType().name())
                    .collect(Collectors.toList());
            result.setAppliedActions(wouldApplyActions);
            result.setReason(I18nUtils.getMessage("filter.conditionMatch"));
        } else {
            result.setAppliedActions(new ArrayList<>());
            result.setReason(I18nUtils.getMessage("filter.conditionMismatch"));
        }
        
        return result;
    }

    /**
     * 필터 조건 평가
     */
    private boolean evaluateFilterConditions(MailFilter filter, Message message) {
        return evaluateFilterConditions(filter, message, null);
    }

    /**
     * 필터 조건 평가 (매치된 조건 추적)
     */
    private boolean evaluateFilterConditions(MailFilter filter, Message message, List<String> matchedConditions) {
        List<FilterCondition> conditions = filter.getConditions();
        
        if (conditions.isEmpty()) {
            return false;
        }
        
        // 현재는 모든 조건이 AND로 평가 (추후 OR 로직 추가 가능)
        for (FilterCondition condition : conditions) {
            boolean conditionMatched = evaluateCondition(condition, message);
            
            if (matchedConditions != null && conditionMatched) {
                matchedConditions.add(condition.getConditionType().name() + " " + 
                                    condition.getOperator().name() + " " + condition.getValue());
            }
            
            if (!conditionMatched) {
                return false; // AND 조건이므로 하나라도 false면 전체 false
            }
        }
        
        return true;
    }

    /**
     * 개별 조건 평가
     */
    private boolean evaluateCondition(FilterCondition condition, Message message) {
        String targetValue = getMessageFieldValue(condition.getConditionType(), message);
        String conditionValue = condition.getValue();
        
        if (targetValue == null) {
            return condition.getOperator() == FilterOperator.EXISTS ? false : true;
        }
        
        // 대소문자 구분 처리
        if (!condition.getCaseSensitive()) {
            targetValue = targetValue.toLowerCase();
            if (conditionValue != null) {
                conditionValue = conditionValue.toLowerCase();
            }
        }
        
        return switch (condition.getOperator()) {
            case EQUALS -> targetValue.equals(conditionValue);
            case NOT_EQUALS -> !targetValue.equals(conditionValue);
            case CONTAINS -> targetValue.contains(conditionValue);
            case NOT_CONTAINS -> !targetValue.contains(conditionValue);
            case STARTS_WITH -> targetValue.startsWith(conditionValue);
            case ENDS_WITH -> targetValue.endsWith(conditionValue);
            case GREATER_THAN -> compareNumeric(targetValue, conditionValue) > 0;
            case LESS_THAN -> compareNumeric(targetValue, conditionValue) < 0;
            case EXISTS -> true; // targetValue가 null이 아니므로 존재함
        };
    }

    /**
     * 메시지에서 필드 값 추출
     */
    private String getMessageFieldValue(FilterConditionType conditionType, Message message) {
        return switch (conditionType) {
            case FROM -> message.getFromAddress();
            case TO -> String.join(",", message.getToAddresses());
            case CC -> message.getCcAddresses() != null ? String.join(",", message.getCcAddresses()) : "";
            case BCC -> message.getBccAddresses() != null ? String.join(",", message.getBccAddresses()) : "";
            case SUBJECT -> message.getSubject();
            case BODY -> message.getBodyText() != null ? message.getBodyText() : "";
            case SIZE -> String.valueOf(message.getSizeBytes());
            case IMPORTANCE -> message.getImportance().name();
            case HAS_ATTACHMENT -> String.valueOf(message.getHasAttachments());
            case ATTACHMENT -> ""; // 첨부파일명은 별도 처리 필요
        };
    }

    /**
     * 숫자 비교
     */
    private int compareNumeric(String value1, String value2) {
        try {
            double num1 = Double.parseDouble(value1);
            double num2 = Double.parseDouble(value2);
            return Double.compare(num1, num2);
        } catch (NumberFormatException e) {
            return value1.compareTo(value2);
        }
    }

    /**
     * 필터 액션 적용
     */
    private List<String> applyFilterActions(MailFilter filter, Message message) {
        List<String> appliedActions = new ArrayList<>();
        List<FilterAction> actions = filter.getActions();
        
        for (FilterAction action : actions) {
            try {
                applyAction(action, message);
                appliedActions.add(action.getActionType().name());
            } catch (Exception e) {
                log.error(I18nUtils.getMessage("filter.actionApplyFailed", 
                        new Object[]{action.getActionType(), message.getId(), e.getMessage()}, null));
            }
        }
        
        if (!appliedActions.isEmpty()) {
            messageRepository.save(message);
        }
        
        return appliedActions;
    }

    /**
     * 개별 액션 적용
     */
    private void applyAction(FilterAction action, Message message) {
        switch (action.getActionType()) {
            case MARK_READ -> message.markAsRead();
            case MARK_STARRED -> message.toggleStar();
            case MARK_SPAM -> message.markAsSpam();
            case DELETE -> {
                // 실제 삭제는 하지 않고 삭제 상태로만 마킹
                // message.markAsDeleted();
            }
            case MOVE_TO_FOLDER -> {
                UUID mailboxId = UUID.fromString(action.getActionValue());
                Mailbox targetMailbox = mailboxRepository.findById(mailboxId)
                        .orElseThrow(() -> new IllegalArgumentException(I18nUtils.getMessage("filter.mailboxNotFound")));
                
                // 메일함 소유자 확인
                if (!targetMailbox.getUser().getId().equals(message.getUser().getId())) {
                    throw new IllegalArgumentException(I18nUtils.getMessage("filter.otherUserMailbox"));
                }
                
                message.moveToMailbox(targetMailbox);
            }
            case ADD_LABEL -> {
                List<String> labels = message.getLabels();
                if (labels == null) {
                    labels = new ArrayList<>();
                }
                if (!labels.contains(action.getActionValue())) {
                    labels.add(action.getActionValue());
                    message.updateLabels(labels);
                }
            }
            // 추후 FORWARD, AUTO_REPLY 등 구현
        }
    }

    /**
     * 필터 조회 (사용자 검증 포함)
     */
    private MailFilter findFilterByIdAndUser(UUID filterId, User user) {
        return mailFilterRepository.findById(filterId)
                .filter(filter -> filter.getUser().getId().equals(user.getId()))
                .orElseThrow(() -> new IllegalArgumentException(I18nUtils.getMessage("filter.notFound", new Object[]{filterId}, null)));
    }

    /**
     * 엔티티를 응답 DTO로 변환
     */
    private FilterDto.Response convertToResponse(MailFilter filter) {
        FilterDto.Response response = new FilterDto.Response();
        response.setId(filter.getId());
        response.setName(filter.getName());
        response.setDescription(filter.getDescription());
        response.setIsActive(filter.getIsActive());
        response.setPriority(filter.getPriority());
        response.setApplyToExisting(filter.getApplyToExisting());
        response.setCreatedAt(filter.getCreatedAt());
        response.setUpdatedAt(filter.getUpdatedAt());
        
        // 조건 변환
        List<FilterDto.ConditionResponse> conditions = filter.getConditions().stream()
                .map(this::convertToConditionResponse)
                .collect(Collectors.toList());
        response.setConditions(conditions);
        
        // 액션 변환
        List<FilterDto.ActionResponse> actions = filter.getActions().stream()
                .map(this::convertToActionResponse)
                .collect(Collectors.toList());
        response.setActions(actions);
        
        // 통계 정보
        FilterDto.FilterStats stats = getFilterStats(filter);
        response.setStats(stats);
        
        return response;
    }

    /**
     * 엔티티를 요약 응답 DTO로 변환
     */
    private FilterDto.SummaryResponse convertToSummaryResponse(MailFilter filter) {
        FilterDto.SummaryResponse response = new FilterDto.SummaryResponse();
        response.setId(filter.getId());
        response.setName(filter.getName());
        response.setDescription(filter.getDescription());
        response.setIsActive(filter.getIsActive());
        response.setPriority(filter.getPriority());
        response.setConditionCount(filter.getConditions().size());
        response.setActionCount(filter.getActions().size());
        response.setCreatedAt(filter.getCreatedAt());
        
        // 통계 정보
        FilterDto.FilterStats stats = getFilterStats(filter);
        response.setStats(stats);
        
        return response;
    }

    /**
     * 조건 응답 DTO 변환
     */
    private FilterDto.ConditionResponse convertToConditionResponse(FilterCondition condition) {
        FilterDto.ConditionResponse response = new FilterDto.ConditionResponse();
        response.setId(condition.getId());
        response.setConditionType(condition.getConditionType());
        response.setOperator(condition.getOperator());
        response.setValue(condition.getValue());
        response.setCaseSensitive(condition.getCaseSensitive());
        response.setIsRegex(condition.getIsRegex());
        return response;
    }

    /**
     * 액션 응답 DTO 변환
     */
    private FilterDto.ActionResponse convertToActionResponse(FilterAction action) {
        FilterDto.ActionResponse response = new FilterDto.ActionResponse();
        response.setId(action.getId());
        response.setActionType(action.getActionType());
        response.setActionValue(action.getActionValue());
        response.setSortOrder(action.getSortOrder());
        return response;
    }

    /**
     * 필터 통계 정보 조회
     */
    private FilterDto.FilterStats getFilterStats(MailFilter filter) {
        FilterDto.FilterStats stats = new FilterDto.FilterStats();
        
        long executionCount = filterExecutionLogRepository.countByFilter(filter);
        stats.setExecutionCount(executionCount);
        
        Double avgExecutionTime = filterExecutionLogRepository.getAverageExecutionTime(filter);
        stats.setAverageExecutionTime(avgExecutionTime);
        
        if (executionCount > 0) {
            List<FilterExecutionLog> recentLogs = filterExecutionLogRepository
                    .findByFilterOrderByExecutedAtDesc(filter, PageRequest.of(0, 1))
                    .getContent();
            
            if (!recentLogs.isEmpty()) {
                stats.setLastExecuted(recentLogs.get(0).getExecutedAt());
            }
        }
        
        stats.setMessagesProcessed(executionCount); // 실행 횟수와 동일
        
        return stats;
    }
}