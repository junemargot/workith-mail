package com.workith.mail.service;

import com.workith.mail.common.util.I18nUtils;
import com.workith.mail.common.util.UUIDv7Generator;
import com.workith.mail.domain.entity.Attachment;
import com.workith.mail.domain.entity.Message;
import com.workith.mail.repository.AttachmentRepository;
import com.workith.mail.repository.MessageRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@Transactional(readOnly = true)
public class AttachmentService {

    private final AttachmentRepository attachmentRepository;
    private final MessageRepository messageRepository;
    
    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    @Autowired
    public AttachmentService(AttachmentRepository attachmentRepository, 
                           MessageRepository messageRepository) {
        this.attachmentRepository = attachmentRepository;
        this.messageRepository = messageRepository;
    }

    /**
     * 파일 업로드
     */
    @Transactional
    public Attachment uploadFile(MultipartFile file, UUID messageId) throws IOException {
        // 메시지 존재 확인
        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new IllegalArgumentException(I18nUtils.getMessage("attachment.messageNotFound", new Object[]{messageId.toString()}, null)));

        // 원본 파일명 정리
        String originalFilename = StringUtils.cleanPath(file.getOriginalFilename());
        
        // 파일 확장자 검증
        if (originalFilename.contains("..")) {
            throw new IllegalArgumentException(I18nUtils.getMessage("attachment.invalidPath", new Object[]{originalFilename}, null));
        }

        // 업로드 디렉토리 생성
        Path uploadPath = Paths.get(uploadDir);
        if (!Files.exists(uploadPath)) {
            Files.createDirectories(uploadPath);
        }

        // 고유한 파일명 생성
        String fileExtension = "";
        if (originalFilename.contains(".")) {
            fileExtension = originalFilename.substring(originalFilename.lastIndexOf("."));
        }
        String storedFilename = UUIDv7Generator.generateAsString() + fileExtension;

        // 파일 저장
        Path targetPath = uploadPath.resolve(storedFilename);
        Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);

        // DB에 첨부파일 정보 저장
        Attachment attachment = Attachment.builder()
                .message(message)
                .originalFilename(originalFilename)
                .filename(storedFilename)
                .filePath(targetPath.toString())
                .sizeBytes(Math.toIntExact(file.getSize()))
                .contentType(file.getContentType())
                .build();

        Attachment savedAttachment = attachmentRepository.save(attachment);

        // 메시지의 첨부파일 유무 업데이트
        updateMessageAttachmentFlag(messageId);

        log.info(I18nUtils.getMessage("attachment.uploadComplete", 
                new Object[]{messageId.toString(), originalFilename, String.valueOf(file.getSize())}, null));

        return savedAttachment;
    }

    /**
     * 메시지의 첨부파일 목록 조회
     */
    public List<Attachment> getAttachmentsByMessage(UUID messageId) {
        return attachmentRepository.findByMessageIdOrderByCreatedAtDesc(messageId);
    }

    /**
     * 첨부파일 다운로드를 위한 파일 정보 조회
     */
    public Optional<Attachment> getAttachment(UUID attachmentId) {
        return attachmentRepository.findById(attachmentId);
    }

    /**
     * 첨부파일 삭제
     */
    @Transactional
    public void deleteAttachment(UUID attachmentId) {
        Attachment attachment = attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new IllegalArgumentException(I18nUtils.getMessage("attachment.notFound", new Object[]{attachmentId.toString()}, null)));

        // 실제 파일 삭제
        try {
            Path filePath = Paths.get(attachment.getFilePath());
            Files.deleteIfExists(filePath);
        } catch (IOException e) {
            log.warn(I18nUtils.getMessage("attachment.fileDeleteFailed", new Object[]{attachment.getFilePath()}, null), e);
        }

        // DB에서 삭제
        attachmentRepository.delete(attachment);

        // 메시지의 첨부파일 유무 업데이트
        updateMessageAttachmentFlag(attachment.getMessage().getId());

        log.info(I18nUtils.getMessage("attachment.deleteComplete", 
                new Object[]{attachmentId.toString(), attachment.getOriginalFilename()}, null));
    }

    /**
     * 메시지의 첨부파일 유무 플래그 업데이트
     */
    private void updateMessageAttachmentFlag(UUID messageId) {
        long attachmentCount = attachmentRepository.countByMessageId(messageId);
        
        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new IllegalArgumentException(I18nUtils.getMessage("attachment.messageNotFound", new Object[]{messageId.toString()}, null)));
        
        message.setHasAttachments(attachmentCount > 0);
        messageRepository.save(message);
    }

    /**
     * 파일 크기 유효성 검증
     */
    public boolean isValidFileSize(MultipartFile file) {
        // 최대 50MB
        long maxSize = 50 * 1024 * 1024; 
        return file.getSize() <= maxSize;
    }

    /**
     * 파일 타입 유효성 검증
     */
    public boolean isValidFileType(MultipartFile file) {
        String contentType = file.getContentType();
        if (contentType == null) {
            return false;
        }

        // 허용된 파일 타입
        return contentType.startsWith("image/") || 
               contentType.startsWith("text/") || 
               contentType.equals("application/pdf") ||
               contentType.equals("application/msword") ||
               contentType.equals("application/vnd.openxmlformats-officedocument.wordprocessingml.document") ||
               contentType.equals("application/vnd.ms-excel") ||
               contentType.equals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet") ||
               contentType.equals("application/zip") ||
               contentType.equals("application/x-zip-compressed");
    }

    /**
     * 파일 존재 여부 확인
     */
    public boolean fileExists(String filePath) {
        return Files.exists(Paths.get(filePath));
    }

    /**
     * 파일 읽기
     */
    public byte[] readFile(String filePath) throws IOException {
        return Files.readAllBytes(Paths.get(filePath));
    }
}