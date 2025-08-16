package com.workith.mail.exception;

/**
 * 파일 업로드 관련 예외 클래스
 * Phase 1 MVP MinIO 파일 업로드 서비스 전용 예외
 * 
 * 파일 업로드, 다운로드, 삭제 과정에서 발생하는 모든 예외를 처리
 * 사용자에게 친화적인 에러 메시지 제공 및 로깅을 위한 상세 정보 포함
 * 
 * @author Workith Mail Team
 * @version 1.0
 * @since Phase 1 MVP
 */
public class FileUploadException extends RuntimeException {

    /**
     * 파일 업로드 예외 타입
     * Phase 1에서 처리하는 주요 예외 상황들
     */
    public enum ErrorType {
        // 파일 크기 관련
        FILE_TOO_LARGE("파일 크기가 너무 큽니다"),
        FILE_EMPTY("빈 파일은 업로드할 수 없습니다"),
        
        // 파일 형식 관련  
        INVALID_FILE_TYPE("지원하지 않는 파일 형식입니다"),
        INVALID_FILENAME("유효하지 않은 파일명입니다"),
        
        // MinIO 연결 관련
        MINIO_CONNECTION_FAILED("파일 저장소 연결에 실패했습니다"),
        MINIO_BUCKET_NOT_FOUND("파일 저장소 버킷을 찾을 수 없습니다"),
        MINIO_UPLOAD_FAILED("파일 업로드에 실패했습니다"),
        MINIO_DOWNLOAD_FAILED("파일 다운로드에 실패했습니다"),
        MINIO_DELETE_FAILED("파일 삭제에 실패했습니다"),
        
        // 권한 관련
        ACCESS_DENIED("파일에 접근할 권한이 없습니다"),
        FILE_NOT_FOUND("파일을 찾을 수 없습니다"),
        
        // 다운로드 관련
        DOWNLOAD_FAILED("파일 다운로드에 실패했습니다"),
        
        // 저장소 용량 관련
        STORAGE_QUOTA_EXCEEDED("저장소 용량을 초과했습니다"),
        
        // 무결성 검증 관련
        CHECKSUM_MISMATCH("파일 무결성 검증에 실패했습니다"),
        CORRUPTED_FILE("손상된 파일입니다"),
        
        // 일반적인 오류
        INTERNAL_ERROR("내부 서버 오류가 발생했습니다"),
        UNKNOWN_ERROR("알 수 없는 오류가 발생했습니다");
        
        private final String message;
        
        ErrorType(String message) {
            this.message = message;
        }
        
        public String getMessage() {
            return message;
        }
    }
    
    private final ErrorType errorType;
    private final String filename;
    private final Long fileSize;
    
    /**
     * 기본 생성자
     * 
     * @param errorType 오류 유형
     */
    public FileUploadException(ErrorType errorType) {
        super(errorType.getMessage());
        this.errorType = errorType;
        this.filename = null;
        this.fileSize = null;
    }
    
    /**
     * 메시지를 포함한 생성자
     * 
     * @param errorType 오류 유형
     * @param message 상세 메시지
     */
    public FileUploadException(ErrorType errorType, String message) {
        super(message);
        this.errorType = errorType;
        this.filename = null;
        this.fileSize = null;
    }
    
    /**
     * 파일 정보를 포함한 생성자
     * 
     * @param errorType 오류 유형
     * @param filename 파일명
     * @param fileSize 파일 크기
     */
    public FileUploadException(ErrorType errorType, String filename, Long fileSize) {
        super(buildMessage(errorType, filename, fileSize));
        this.errorType = errorType;
        this.filename = filename;
        this.fileSize = fileSize;
    }
    
    /**
     * 원인 예외를 포함한 생성자
     * 
     * @param errorType 오류 유형
     * @param cause 원인 예외
     */
    public FileUploadException(ErrorType errorType, Throwable cause) {
        super(errorType.getMessage(), cause);
        this.errorType = errorType;
        this.filename = null;
        this.fileSize = null;
    }
    
    /**
     * 파일 정보와 원인 예외를 모두 포함한 생성자
     * 
     * @param errorType 오류 유형
     * @param filename 파일명
     * @param fileSize 파일 크기
     * @param cause 원인 예외
     */
    public FileUploadException(ErrorType errorType, String filename, Long fileSize, Throwable cause) {
        super(buildMessage(errorType, filename, fileSize), cause);
        this.errorType = errorType;
        this.filename = filename;
        this.fileSize = fileSize;
    }
    
    /**
     * 상세 메시지 생성
     * 파일 정보를 포함한 친화적인 오류 메시지 구성
     * 
     * @param errorType 오류 유형
     * @param filename 파일명
     * @param fileSize 파일 크기
     * @return 구성된 오류 메시지
     */
    private static String buildMessage(ErrorType errorType, String filename, Long fileSize) {
        StringBuilder message = new StringBuilder(errorType.getMessage());
        
        if (filename != null) {
            message.append(" (파일: ").append(filename);
            
            if (fileSize != null) {
                message.append(", 크기: ").append(formatFileSize(fileSize));
            }
            
            message.append(")");
        }
        
        return message.toString();
    }
    
    /**
     * 파일 크기 형식화
     * 바이트 단위를 읽기 쉬운 형태로 변환
     * 
     * @param sizeBytes 바이트 단위 크기
     * @return 형식화된 크기 문자열
     */
    private static String formatFileSize(Long sizeBytes) {
        if (sizeBytes == null || sizeBytes == 0) return "0 B";
        
        double size = sizeBytes.doubleValue();
        String[] units = {"B", "KB", "MB", "GB"};
        int unitIndex = 0;
        
        while (size >= 1024 && unitIndex < units.length - 1) {
            size /= 1024;
            unitIndex++;
        }
        
        return String.format("%.1f %s", size, units[unitIndex]);
    }
    
    // Getter 메소드들
    public ErrorType getErrorType() {
        return errorType;
    }
    
    public String getFilename() {
        return filename;
    }
    
    public Long getFileSize() {
        return fileSize;
    }
    
    /**
     * 사용자에게 표시할 친화적인 메시지 반환
     * Phase 1에서는 기본 메시지 사용, Phase 2에서 다국어 지원 예정
     * 
     * @return 사용자 친화적인 오류 메시지
     */
    public String getUserFriendlyMessage() {
        return getMessage();
    }
    
    /**
     * 로깅용 상세 정보 반환
     * 개발자 및 관리자용 상세 오류 정보
     * 
     * @return 로깅용 상세 메시지
     */
    public String getDetailedMessage() {
        StringBuilder detail = new StringBuilder();
        detail.append("FileUploadException: ").append(errorType).append(" - ").append(getMessage());
        
        if (filename != null) {
            detail.append(", filename=").append(filename);
        }
        
        if (fileSize != null) {
            detail.append(", fileSize=").append(fileSize);
        }
        
        if (getCause() != null) {
            detail.append(", cause=").append(getCause().getClass().getSimpleName())
                  .append(": ").append(getCause().getMessage());
        }
        
        return detail.toString();
    }
    
    // 편의 메소드들 - 자주 사용하는 예외 상황을 위한 정적 팩토리 메소드
    
    /**
     * 파일 크기 초과 예외 생성
     * 
     * @param filename 파일명
     * @param actualSize 실제 파일 크기
     * @param maxSize 최대 허용 크기
     * @return 파일 크기 초과 예외
     */
    public static FileUploadException fileTooLarge(String filename, Long actualSize, Long maxSize) {
        String message = String.format("파일 크기가 제한을 초과했습니다. (실제: %s, 제한: %s)", 
                formatFileSize(actualSize), formatFileSize(maxSize));
        return new FileUploadException(ErrorType.FILE_TOO_LARGE, filename, actualSize);
    }
    
    /**
     * MinIO 연결 실패 예외 생성
     * 
     * @param cause 원인 예외
     * @return MinIO 연결 실패 예외
     */
    public static FileUploadException minioConnectionFailed(Throwable cause) {
        return new FileUploadException(ErrorType.MINIO_CONNECTION_FAILED, cause);
    }
    
    /**
     * 파일을 찾을 수 없는 예외 생성
     * 
     * @param filename 파일명
     * @return 파일 없음 예외
     */
    public static FileUploadException fileNotFound(String filename) {
        return new FileUploadException(ErrorType.FILE_NOT_FOUND, filename, null);
    }
    
    /**
     * 접근 권한 없음 예외 생성
     * 
     * @param filename 파일명
     * @return 접근 권한 없음 예외
     */
    public static FileUploadException accessDenied(String filename) {
        return new FileUploadException(ErrorType.ACCESS_DENIED, filename, null);
    }
}