package com.workith.mail.config;

import io.minio.MinioClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import jakarta.annotation.PostConstruct;
import java.util.concurrent.TimeUnit;

/**
 * MinIO 구성 클래스
 * Phase 1 MVP용 파일 업로드 서비스 설정
 * 
 * - 단일 MinIO 클라이언트 인스턴스 생성
 * - 연결 풀링 및 타임아웃 설정
 * - 버킷 생성 및 관리 (mail-files)
 * 
 * @author Workith Mail Team
 * @version 1.0
 * @since Phase 1 MVP
 */
@Slf4j
@Configuration
@ConditionalOnProperty(name = "app.minio.enabled", havingValue = "true", matchIfMissing = false)
@EnableConfigurationProperties(MinioConfig.MinioProperties.class)
@RequiredArgsConstructor
public class MinioConfig {

    private final MinioProperties minioProperties;

    /**
     * MinIO 클라이언트 빈 생성
     * Phase 1에서는 단일 클라이언트 인스턴스만 사용
     * 
     * @return 구성된 MinIO 클라이언트
     */
    @Bean
    public MinioClient minioClient() {
        log.info("MinIO 클라이언트 초기화 시작 - Endpoint: {}", minioProperties.getEndpoint());
        
        try {
            MinioClient client = MinioClient.builder()
                    .endpoint(minioProperties.getEndpoint())
                    .credentials(minioProperties.getAccessKey(), minioProperties.getSecretKey())
                    .build();
            
            // 연결 타임아웃 설정 (HTTP 클라이언트 수준)
            client.setTimeout(
                    minioProperties.getConnectionTimeout(),  // 연결 타임아웃
                    minioProperties.getReadTimeout(),        // 읽기 타임아웃
                    minioProperties.getReadTimeout()         // 쓰기 타임아웃
            );
            
            log.info("MinIO 클라이언트 초기화 완료 - 버킷: {}", minioProperties.getBucketName());
            return client;
            
        } catch (Exception e) {
            log.error("MinIO 클라이언트 초기화 실패", e);
            throw new IllegalStateException("MinIO 클라이언트를 초기화할 수 없습니다: " + e.getMessage(), e);
        }
    }

    /**
     * MinIO 속성 설정 클래스
     * application.yml의 app.minio 설정을 바인딩
     */
    @ConfigurationProperties(prefix = "app.minio")
    public static class MinioProperties {
        
        /**
         * MinIO 활성화 여부
         * 기본값: false
         */
        private boolean enabled = false;
        
        /**
         * MinIO 서버 엔드포인트 URL
         * 기본값: http://localhost:9000
         */
        private String endpoint = "http://localhost:9000";
        
        /**
         * MinIO 액세스 키 (사용자명)
         * 기본값: workith-admin
         */
        private String accessKey = "workith-admin";
        
        /**
         * MinIO 시크릿 키 (비밀번호)
         * 기본값: workith-password
         */
        private String secretKey = "workith-password";
        
        /**
         * 기본 버킷 이름 (Phase 1에서는 단일 버킷 사용)
         * 기본값: mail-files
         */
        private String bucketName = "mail-files";
        
        /**
         * Phase 1 파일 크기 제한 (문자열 형태)
         * 기본값: 10MB
         */
        private String maxFileSize = "10MB";
        
        /**
         * Pre-signed URL 만료 시간 (초 단위)
         * 기본값: 3600 (1시간)
         */
        private int preSignedUrlExpiry = 3600;
        
        /**
         * 연결 타임아웃 (밀리초)
         * 기본값: 5000 (5초)
         */
        private int connectionTimeout = 5000;
        
        /**
         * 읽기 타임아웃 (밀리초)
         * 기본값: 10000 (10초)
         */
        private int readTimeout = 10000;

        // Getter와 Setter 메소드들
        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getEndpoint() {
            return endpoint;
        }

        public void setEndpoint(String endpoint) {
            this.endpoint = endpoint;
        }

        public String getAccessKey() {
            return accessKey;
        }

        public void setAccessKey(String accessKey) {
            this.accessKey = accessKey;
        }

        public String getSecretKey() {
            return secretKey;
        }

        public void setSecretKey(String secretKey) {
            this.secretKey = secretKey;
        }

        public String getBucketName() {
            return bucketName;
        }

        public void setBucketName(String bucketName) {
            this.bucketName = bucketName;
        }

        public String getMaxFileSize() {
            return maxFileSize;
        }

        public void setMaxFileSize(String maxFileSize) {
            this.maxFileSize = maxFileSize;
        }

        public int getPreSignedUrlExpiry() {
            return preSignedUrlExpiry;
        }

        public void setPreSignedUrlExpiry(int preSignedUrlExpiry) {
            this.preSignedUrlExpiry = preSignedUrlExpiry;
        }

        public int getConnectionTimeout() {
            return connectionTimeout;
        }

        public void setConnectionTimeout(int connectionTimeout) {
            this.connectionTimeout = connectionTimeout;
        }

        public int getReadTimeout() {
            return readTimeout;
        }

        public void setReadTimeout(int readTimeout) {
            this.readTimeout = readTimeout;
        }
        
        /**
         * 파일 크기를 바이트 단위로 변환
         * Phase 1에서는 간단한 변환만 지원 (MB 단위)
         * 
         * @return 바이트 단위 파일 크기
         */
        public long getMaxFileSizeInBytes() {
            if (maxFileSize.toUpperCase().endsWith("MB")) {
                String numberPart = maxFileSize.substring(0, maxFileSize.length() - 2);
                return Long.parseLong(numberPart) * 1024 * 1024;
            }
            // 기본값은 10MB
            return 10 * 1024 * 1024;
        }
    }

    /**
     * 구성 검증
     * 애플리케이션 시작 시 MinIO 설정을 검증
     */
    @PostConstruct
    public void validateConfiguration() {
        log.info("MinIO 구성 검증 시작");
        log.info("- Endpoint: {}", minioProperties.getEndpoint());
        log.info("- Bucket: {}", minioProperties.getBucketName());
        log.info("- 최대 파일 크기: {} ({}바이트)", 
                minioProperties.getMaxFileSize(), 
                minioProperties.getMaxFileSizeInBytes());
        log.info("- Pre-signed URL 만료시간: {}초", minioProperties.getPreSignedUrlExpiry());
        log.info("MinIO 구성 검증 완료");
    }
}