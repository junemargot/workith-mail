package com.workith.mail.mail.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.*;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;
import software.amazon.awssdk.core.retry.RetryPolicy;
import software.amazon.awssdk.core.retry.backoff.BackoffStrategy;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.ses.SesClient;

import java.time.Duration;

/**
 * AWS SES 클라이언트 설정 클래스
 * 
 * mail.provider=ses일 때 AWS SES 클라이언트를 구성합니다.
 * AWS 인증, 리전, 재시도 정책 등을 설정합니다.
 * 
 * @author Workith Mail Team
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
@ConditionalOnProperty(name = "mail.provider", havingValue = "ses")
public class AwsSesConfig {

    private final EmailProperties emailProperties;

    /**
     * AWS SES 클라이언트 빈 생성
     * 
     * AWS SDK v2를 사용하여 SES 클라이언트를 구성합니다.
     * 인증, 리전, 재시도 정책, 타임아웃 등을 설정합니다.
     * 
     * @return 설정된 SES 클라이언트
     */
    @Bean
    public SesClient sesClient() {
        EmailProperties.SesProperties sesProps = emailProperties.getSes();
        
        log.info("AWS SES 클라이언트 초기화 시작 - 리전: {}", sesProps.getRegion());

        try {
            // AWS 리전 설정
            Region region = Region.of(sesProps.getRegion());
            
            // AWS 인증 설정
            AwsCredentialsProvider credentialsProvider = createCredentialsProvider(sesProps);
            
            // 재시도 정책 설정
            RetryPolicy retryPolicy = createRetryPolicy(sesProps);
            
            // 클라이언트 오버라이드 설정
            ClientOverrideConfiguration clientConfig = ClientOverrideConfiguration.builder()
                    .retryPolicy(retryPolicy)
                    .apiCallTimeout(Duration.ofSeconds(sesProps.getRequestTimeout()))
                    .apiCallAttemptTimeout(Duration.ofSeconds(sesProps.getSocketTimeout()))
                    .build();

            // SES 클라이언트 생성
            SesClient sesClient = SesClient.builder()
                    .region(region)
                    .credentialsProvider(credentialsProvider)
                    .overrideConfiguration(clientConfig)
                    .build();

            log.info("AWS SES 클라이언트 초기화 완료 - 리전: {}, 재시도: {}회", 
                    sesProps.getRegion(), sesProps.getMaxRetries());
            
            // 클라이언트 연결 테스트
            testSesConnection(sesClient);
            
            return sesClient;

        } catch (Exception e) {
            log.error("AWS SES 클라이언트 초기화 실패: {}", e.getMessage(), e);
            throw new RuntimeException("AWS SES 클라이언트 초기화에 실패했습니다: " + e.getMessage(), e);
        }
    }

    /**
     * AWS 인증 제공자 생성
     * 
     * 우선순위:
     * 1. 설정 파일에서 지정한 액세스 키/시크릿 키
     * 2. 설정 파일에서 지정한 프로파일
     * 3. 환경변수 (AWS_ACCESS_KEY_ID, AWS_SECRET_ACCESS_KEY)
     * 4. 시스템 프로퍼티
     * 5. AWS 프로파일 (~/.aws/credentials)
     * 6. IAM 역할 (EC2, ECS, Lambda 등)
     * 
     * @param sesProps SES 설정 속성
     * @return AWS 인증 제공자
     */
    private AwsCredentialsProvider createCredentialsProvider(EmailProperties.SesProperties sesProps) {
        // 1. 설정 파일에서 액세스 키가 지정된 경우
        if (sesProps.getAccessKeyId() != null && sesProps.getSecretAccessKey() != null) {
            log.info("AWS SES 인증: 설정 파일 액세스 키 사용");
            return StaticCredentialsProvider.create(
                    AwsBasicCredentials.create(sesProps.getAccessKeyId(), sesProps.getSecretAccessKey())
            );
        }

        // 2. 설정 파일에서 프로파일이 지정된 경우
        if (sesProps.getProfileName() != null) {
            log.info("AWS SES 인증: 프로파일 사용 - {}", sesProps.getProfileName());
            return ProfileCredentialsProvider.create(sesProps.getProfileName());
        }

        // 3. 기본 인증 체인 사용
        log.info("AWS SES 인증: 기본 인증 체인 사용 (환경변수 -> 프로파일 -> IAM 역할)");
        return DefaultCredentialsProvider.create();
    }

    /**
     * 재시도 정책 생성
     * 
     * AWS SES의 제한과 일시적 오류에 대한 재시도 정책을 설정합니다.
     * 지수 백오프를 사용하여 재시도 간격을 조정합니다.
     * 
     * @param sesProps SES 설정 속성
     * @return 재시도 정책
     */
    private RetryPolicy createRetryPolicy(EmailProperties.SesProperties sesProps) {
        // 지수 백오프 전략 설정
        BackoffStrategy backoffStrategy = BackoffStrategy.defaultStrategy();
        
        return RetryPolicy.builder()
                .numRetries(sesProps.getMaxRetries())
                .backoffStrategy(backoffStrategy)
                .throttlingBackoffStrategy(backoffStrategy)
                .build();
    }

    /**
     * SES 연결 테스트
     * 
     * 애플리케이션 시작시 SES 서비스 연결을 테스트합니다.
     * 발송 할당량을 조회하여 연결 상태를 확인합니다.
     * 
     * @param sesClient SES 클라이언트
     */
    private void testSesConnection(SesClient sesClient) {
        try {
            log.info("AWS SES 연결 테스트 시작...");
            
            // 발송 할당량 조회로 연결 테스트
            var sendQuotaResponse = sesClient.getSendQuota();
            
            log.info("AWS SES 연결 테스트 성공!");
            log.info("24시간 발송 한도: {}", sendQuotaResponse.max24HourSend());
            log.info("초당 발송 한도: {}", sendQuotaResponse.maxSendRate());
            log.info("지난 24시간 발송량: {}", sendQuotaResponse.sentLast24Hours());
            
            // 검증된 발신자 목록 조회 (선택사항)
            try {
                var identitiesResponse = sesClient.listIdentities();
                log.info("검증된 이메일/도메인 수: {}", identitiesResponse.identities().size());
                
                if (!identitiesResponse.identities().isEmpty()) {
                    log.info("검증된 이메일/도메인 목록: {}", identitiesResponse.identities());
                }
            } catch (Exception e) {
                log.warn("검증된 이메일 목록 조회 실패 (권한 부족 가능): {}", e.getMessage());
            }
            
        } catch (Exception e) {
            log.error("AWS SES 연결 테스트 실패: {}", e.getMessage());
            throw new RuntimeException("AWS SES 연결에 실패했습니다. 인증 정보와 권한을 확인하세요: " + e.getMessage(), e);
        }
    }

    /**
     * SES 서비스 상태 모니터링 빈
     * 
     * 주기적으로 SES 서비스 상태를 모니터링하는 빈입니다.
     * 실제 운영에서는 별도의 스케줄러로 구현하는 것이 좋습니다.
     * 
     * @param sesClient SES 클라이언트
     * @return SES 모니터
     */
    @Bean
    public SesServiceMonitor sesServiceMonitor(SesClient sesClient) {
        return new SesServiceMonitor(sesClient, emailProperties);
    }

    /**
     * SES 서비스 모니터링 클래스
     */
    public static class SesServiceMonitor {
        private final SesClient sesClient;
        private final EmailProperties emailProperties;

        public SesServiceMonitor(SesClient sesClient, EmailProperties emailProperties) {
            this.sesClient = sesClient;
            this.emailProperties = emailProperties;
            logSesServiceInfo();
        }

        /**
         * SES 서비스 정보 로깅
         */
        private void logSesServiceInfo() {
            EmailProperties.SesProperties sesProps = emailProperties.getSes();
            
            log.info("=== AWS SES 서비스 정보 ===");
            log.info("리전: {}", sesProps.getRegion());
            log.info("Configuration Set: {}", sesProps.getConfigurationSet());
            log.info("요청 타임아웃: {}초", sesProps.getRequestTimeout());
            log.info("연결 타임아웃: {}초", sesProps.getConnectionTimeout());
            log.info("소켓 타임아웃: {}초", sesProps.getSocketTimeout());
            log.info("최대 재시도: {}회", sesProps.getMaxRetries());
            log.info("통계 수집: {}", sesProps.isStatisticsEnabled());
            log.info("이벤트 처리: {}", sesProps.isEventHandlingEnabled());
            log.info("============================");
        }

        /**
         * 현재 발송 할당량 조회
         * 
         * @return 발송 할당량 정보
         */
        public String getCurrentQuota() {
            try {
                var response = sesClient.getSendQuota();
                return String.format("24시간 한도: %.0f, 초당 한도: %.2f, 사용량: %.0f", 
                                    response.max24HourSend(), 
                                    response.maxSendRate(), 
                                    response.sentLast24Hours());
            } catch (Exception e) {
                return "할당량 조회 실패: " + e.getMessage();
            }
        }

        /**
         * SES 서비스 상태 확인
         * 
         * @return 서비스 정상 여부
         */
        public boolean isHealthy() {
            try {
                sesClient.getSendQuota();
                return true;
            } catch (Exception e) {
                log.warn("SES 서비스 상태 확인 실패: {}", e.getMessage());
                return false;
            }
        }

        /**
         * 검증된 이메일/도메인 목록 조회
         * 
         * @return 검증된 이메일/도메인 목록
         */
        public java.util.List<String> getVerifiedIdentities() {
            try {
                return sesClient.listIdentities().identities();
            } catch (Exception e) {
                log.warn("검증된 이메일 목록 조회 실패: {}", e.getMessage());
                return java.util.Collections.emptyList();
            }
        }
    }
}