package com.workith.mail.mail.service;

import com.workith.mail.domain.entity.Message;
import com.workith.mail.mail.dto.EmailRequest;
import com.workith.mail.mail.dto.EmailResponse;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * 이메일 서비스 인터페이스
 * 
 * AWS SES와 SMTP 구현체를 지원하는 공통 인터페이스를 제공합니다.
 * 프로파일 설정에 따라 적절한 구현체가 자동으로 선택됩니다.
 * 
 * @author Workith Mail Team
 */
public interface EmailService {

    /**
     * 단일 이메일 발송
     * 
     * @param emailRequest 이메일 발송 요청 정보
     * @return 발송 결과 (비동기)
     */
    CompletableFuture<EmailResponse> sendEmail(EmailRequest emailRequest);

    /**
     * 메시지 엔티티를 사용한 이메일 발송
     * 
     * @param message 메시지 엔티티
     * @return 발송 성공 여부 (비동기)
     */
    CompletableFuture<Boolean> sendEmail(Message message);

    /**
     * 대량 이메일 발송
     * 
     * @param emailRequests 이메일 발송 요청 목록
     * @return 발송 결과 목록 (비동기)
     */
    CompletableFuture<List<EmailResponse>> sendBulkEmails(List<EmailRequest> emailRequests);

    /**
     * 첨부파일이 포함된 이메일 발송
     * 
     * @param emailRequest 이메일 발송 요청 정보
     * @param attachmentUrls 첨부파일 URL 목록
     * @return 발송 결과 (비동기)
     */
    CompletableFuture<EmailResponse> sendEmailWithAttachments(EmailRequest emailRequest, List<String> attachmentUrls);

    /**
     * HTML 템플릿을 사용한 이메일 발송
     * 
     * @param emailRequest 이메일 발송 요청 정보
     * @param templateName 템플릿 이름
     * @param templateVariables 템플릿 변수
     * @return 발송 결과 (비동기)
     */
    CompletableFuture<EmailResponse> sendTemplateEmail(EmailRequest emailRequest, String templateName, 
                                                       java.util.Map<String, Object> templateVariables);

    /**
     * 테스트 이메일 발송
     * 
     * @param toEmail 수신자 이메일
     * @param subject 제목
     * @param body 본문
     * @return 발송 성공 여부 (비동기)
     */
    CompletableFuture<Boolean> sendTestEmail(String toEmail, String subject, String body);

    /**
     * 이메일 서비스 상태 확인
     * 
     * @return 서비스 가용성 여부
     */
    boolean isServiceAvailable();

    /**
     * 이메일 발송 통계 조회
     * 
     * @return 발송 통계 정보
     */
    EmailResponse.Statistics getEmailStatistics();

    /**
     * 이메일 서비스 유형 반환
     * 
     * @return 서비스 유형 (SES, SMTP 등)
     */
    String getServiceType();

    /**
     * 이메일 발송 제한 확인
     * 
     * @return 현재 발송 제한 정보
     */
    EmailResponse.SendingQuota getSendingQuota();
}