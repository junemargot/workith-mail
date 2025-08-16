package com.workith.mail.domain.entity;

import com.workith.mail.domain.converter.StringListConverter;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 필터 실행 로그 엔티티
 */
@Entity
@Table(name = "filter_execution_logs")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FilterExecutionLog {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "filter_id", nullable = false)
    private MailFilter filter;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "message_id", nullable = false)
    private Message message;

    @Column(name = "executed_at", nullable = false)
    private LocalDateTime executedAt;

    @Convert(converter = StringListConverter.class)
    @Column(name = "actions_applied", columnDefinition = "TEXT")
    private List<String> actionsApplied;

    @Column(name = "execution_time_ms", nullable = false)
    private Integer executionTimeMs = 0;

    @Builder
    public FilterExecutionLog(MailFilter filter, Message message, List<String> actionsApplied, 
                             Integer executionTimeMs) {
        this.filter = filter;
        this.message = message;
        this.actionsApplied = actionsApplied;
        this.executionTimeMs = executionTimeMs != null ? executionTimeMs : 0;
        this.executedAt = LocalDateTime.now();
    }

    @PrePersist
    protected void onCreate() {
        if (executedAt == null) {
            executedAt = LocalDateTime.now();
        }
    }
}