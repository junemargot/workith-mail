package com.workith.mail.mailserver.service;

import com.workith.mail.mailserver.filter.dto.MessageMetadata;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.io.IOException;
import java.util.*;
import java.util.regex.Pattern;

/**
 * 스팸 탐지 서비스
 * 메일의 스팸 점수를 계산하고 필터링 결정
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SpamDetectionService {
    
    // 스팸 키워드 및 가중치
    private static final Map<String, Double> SPAM_KEYWORDS = new HashMap<>() {{
        // 일반적인 스팸 키워드
        put("viagra", 5.0);
        put("casino", 4.0);
        put("lottery", 4.5);
        put("winner", 3.0);
        put("congratulations", 2.5);
        put("free money", 4.0);
        put("click here", 2.0);
        put("limited time", 2.0);
        put("act now", 2.5);
        put("100% guaranteed", 3.5);
        put("no risk", 2.5);
        put("urgent", 2.0);
        
        // 한글 스팸 키워드
        put("대출", 3.0);
        put("카지노", 4.0);
        put("무료", 2.0);
        put("당첨", 3.5);
        put("수익", 2.5);
        put("투자", 2.0);
        put("광고", 1.5);
        put("홍보", 1.5);
        put("할인", 1.0);
        put("이벤트", 1.0);
    }};
    
    // 의심스러운 패턴
    private static final List<Pattern> SUSPICIOUS_PATTERNS = Arrays.asList(
        Pattern.compile("\\$\\d+"), // 금액 표시
        Pattern.compile("\\d+%\\s*off", Pattern.CASE_INSENSITIVE), // 할인율
        Pattern.compile("!!+"), // 과도한 느낌표
        Pattern.compile("[A-Z]{5,}"), // 과도한 대문자
        Pattern.compile("https?://bit\\.ly/"), // 단축 URL
        Pattern.compile("https?://tinyurl\\.com/"), // 단축 URL
        Pattern.compile("\\b(?:call|text|contact)\\s*now\\b", Pattern.CASE_INSENSITIVE)
    );
    
    /**
     * 스팸 점수 계산
     * 0-10 범위의 점수 반환 (높을수록 스팸 가능성 높음)
     */
    public double calculateSpamScore(MimeMessage message, MessageMetadata metadata) {
        double score = 0.0;
        
        try {
            // 1. 제목 검사
            score += analyzeSubject(metadata.getSubject());
            
            // 2. 본문 검사
            score += analyzeContent(metadata.getTextContent(), metadata.getHtmlContent());
            
            // 3. 발신자 검사
            score += analyzeSender(metadata.getFrom(), metadata.getFromName());
            
            // 4. 수신자 검사
            score += analyzeRecipients(metadata.getTo(), metadata.getCc(), metadata.getBcc());
            
            // 5. 첨부파일 검사
            score += analyzeAttachments(metadata.getAttachments());
            
            // 6. SPF/DKIM/DMARC 검사
            score += analyzeAuthentication(metadata);
            
            // 7. 헤더 검사
            score += analyzeHeaders(metadata.getHeaders());
            
            // 8. 링크 검사
            score += analyzeLinks(metadata.getHtmlContent());
            
            // 점수 정규화 (0-10 범위)
            score = Math.min(10.0, Math.max(0.0, score));
            
            log.debug("스팸 점수 계산 완료: score={}, subject={}", score, metadata.getSubject());
            
        } catch (Exception e) {
            log.error("스팸 점수 계산 실패", e);
            // 에러 시 중간 점수 반환
            return 3.0;
        }
        
        return score;
    }
    
    /**
     * 제목 분석
     */
    private double analyzeSubject(String subject) {
        if (subject == null || subject.isEmpty()) {
            return 1.0; // 제목 없음은 의심스러움
        }
        
        double score = 0.0;
        String lowerSubject = subject.toLowerCase();
        
        // 스팸 키워드 검사
        for (Map.Entry<String, Double> entry : SPAM_KEYWORDS.entrySet()) {
            if (lowerSubject.contains(entry.getKey())) {
                score += entry.getValue() * 0.5; // 제목은 가중치 50%
            }
        }
        
        // 대문자 비율 검사
        long upperCount = subject.chars().filter(Character::isUpperCase).count();
        double upperRatio = (double) upperCount / subject.length();
        if (upperRatio > 0.5) {
            score += 2.0; // 과도한 대문자
        }
        
        // 특수문자 과다 사용
        if (subject.contains("!!!") || subject.contains("$$$") || subject.contains("***")) {
            score += 1.5;
        }
        
        // 이모지 과다 사용
        long emojiCount = subject.codePoints()
            .filter(cp -> cp >= 0x1F300 && cp <= 0x1F9FF)
            .count();
        if (emojiCount > 3) {
            score += 1.0;
        }
        
        return score;
    }
    
    /**
     * 본문 분석
     */
    private double analyzeContent(String textContent, String htmlContent) {
        double score = 0.0;
        String content = textContent != null ? textContent : "";
        if (htmlContent != null && !htmlContent.isEmpty()) {
            content += " " + htmlContent;
        }
        
        if (content.isEmpty()) {
            return 0.5; // 본문이 없는 메일
        }
        
        String lowerContent = content.toLowerCase();
        
        // 스팸 키워드 검사
        for (Map.Entry<String, Double> entry : SPAM_KEYWORDS.entrySet()) {
            int count = countOccurrences(lowerContent, entry.getKey());
            if (count > 0) {
                score += entry.getValue() * Math.min(count, 3) * 0.3; // 본문은 가중치 30%
            }
        }
        
        // 의심스러운 패턴 검사
        for (Pattern pattern : SUSPICIOUS_PATTERNS) {
            if (pattern.matcher(content).find()) {
                score += 0.5;
            }
        }
        
        // 짧은 본문 + 링크
        if (content.length() < 100 && content.contains("http")) {
            score += 2.0;
        }
        
        // 숨겨진 텍스트 (HTML)
        if (htmlContent != null) {
            if (htmlContent.contains("display:none") || 
                htmlContent.contains("visibility:hidden") ||
                htmlContent.contains("font-size:0")) {
                score += 3.0; // 숨겨진 텍스트는 매우 의심스러움
            }
        }
        
        return score;
    }
    
    /**
     * 발신자 분석
     */
    private double analyzeSender(String from, String fromName) {
        double score = 0.0;
        
        if (from == null || from.isEmpty()) {
            return 5.0; // 발신자 없음은 매우 의심스러움
        }
        
        // 의심스러운 도메인
        List<String> suspiciousDomains = Arrays.asList(
            "qq.com", "126.com", "163.com", // 중국 무료 메일
            "mail.ru", "yandex.ru", // 러시아 메일
            "guerrillamail.com", "mailinator.com" // 임시 메일
        );
        
        String domain = from.substring(from.lastIndexOf("@") + 1).toLowerCase();
        if (suspiciousDomains.contains(domain)) {
            score += 2.0;
        }
        
        // 발신자 이름과 이메일 불일치
        if (fromName != null && !fromName.isEmpty()) {
            if (!from.toLowerCase().contains(fromName.toLowerCase().replaceAll("\\s+", ""))) {
                score += 1.0;
            }
        }
        
        // 숫자가 많은 이메일 주소
        long digitCount = from.chars().filter(Character::isDigit).count();
        if (digitCount > 5) {
            score += 1.0;
        }
        
        return score;
    }
    
    /**
     * 수신자 분석
     */
    private double analyzeRecipients(List<String> to, List<String> cc, List<String> bcc) {
        double score = 0.0;
        
        // 수신자가 없는 경우
        if ((to == null || to.isEmpty()) && 
            (cc == null || cc.isEmpty()) && 
            (bcc == null || bcc.isEmpty())) {
            return 3.0;
        }
        
        // 대량 수신자
        int totalRecipients = (to != null ? to.size() : 0) + 
                             (cc != null ? cc.size() : 0) + 
                             (bcc != null ? bcc.size() : 0);
        
        if (totalRecipients > 50) {
            score += 2.0;
        } else if (totalRecipients > 20) {
            score += 1.0;
        }
        
        // undisclosed-recipients
        if (to != null && to.stream().anyMatch(r -> r.contains("undisclosed"))) {
            score += 1.5;
        }
        
        return score;
    }
    
    /**
     * 첨부파일 분석
     */
    private double analyzeAttachments(List<MessageMetadata.AttachmentInfo> attachments) {
        if (attachments == null || attachments.isEmpty()) {
            return 0.0;
        }
        
        double score = 0.0;
        
        // 위험한 확장자
        List<String> dangerousExtensions = Arrays.asList(
            ".exe", ".bat", ".cmd", ".com", ".pif", ".scr",
            ".vbs", ".js", ".jar", ".zip", ".rar"
        );
        
        for (MessageMetadata.AttachmentInfo attachment : attachments) {
            String fileName = attachment.getFileName();
            if (fileName != null) {
                String lowerFileName = fileName.toLowerCase();
                
                // 위험한 확장자 검사
                for (String ext : dangerousExtensions) {
                    if (lowerFileName.endsWith(ext)) {
                        score += 3.0;
                        break;
                    }
                }
                
                // 이중 확장자 검사
                if (lowerFileName.matches(".*\\.(jpg|png|pdf|doc)\\.(exe|bat|scr)$")) {
                    score += 5.0; // 이중 확장자는 매우 위험
                }
            }
        }
        
        return score;
    }
    
    /**
     * 인증 검사 (SPF/DKIM/DMARC)
     */
    private double analyzeAuthentication(MessageMetadata metadata) {
        double score = 0.0;
        
        // SPF 실패
        if (metadata.getSpfResult() != null && 
            (metadata.getSpfResult().contains("fail") || 
             metadata.getSpfResult().contains("softfail"))) {
            score += 2.0;
        }
        
        // DKIM 없음
        if (metadata.getDkimResult() == null || metadata.getDkimResult().isEmpty()) {
            score += 1.0;
        }
        
        // DMARC 실패
        if (metadata.getDmarcResult() != null && 
            metadata.getDmarcResult().contains("fail")) {
            score += 2.0;
        }
        
        return score;
    }
    
    /**
     * 헤더 분석
     */
    private double analyzeHeaders(Map<String, String> headers) {
        if (headers == null || headers.isEmpty()) {
            return 0.0;
        }
        
        double score = 0.0;
        
        // X-Mailer 검사
        String xMailer = headers.get("X-Mailer");
        if (xMailer != null) {
            List<String> suspiciousMailers = Arrays.asList(
                "The Bat!", "DarkMailer", "EmailSpoofer"
            );
            
            if (suspiciousMailers.stream().anyMatch(xMailer::contains)) {
                score += 2.0;
            }
        }
        
        // 다중 Received 헤더 (메일 경로가 복잡함)
        long receivedCount = headers.keySet().stream()
            .filter(k -> k.startsWith("Received"))
            .count();
        
        if (receivedCount > 10) {
            score += 1.0;
        }
        
        // Precedence: bulk
        if ("bulk".equals(headers.get("Precedence"))) {
            score += 1.0;
        }
        
        return score;
    }
    
    /**
     * 링크 분석
     */
    private double analyzeLinks(String htmlContent) {
        if (htmlContent == null || htmlContent.isEmpty()) {
            return 0.0;
        }
        
        double score = 0.0;
        
        // 단축 URL 검사
        List<String> urlShorteners = Arrays.asList(
            "bit.ly", "tinyurl.com", "goo.gl", "ow.ly", "t.co"
        );
        
        for (String shortener : urlShorteners) {
            if (htmlContent.contains(shortener)) {
                score += 1.5;
            }
        }
        
        // 링크와 표시 텍스트 불일치
        Pattern linkPattern = Pattern.compile(
            "<a[^>]+href=[\"']([^\"']+)[\"'][^>]*>([^<]+)</a>",
            Pattern.CASE_INSENSITIVE
        );
        
        java.util.regex.Matcher matcher = linkPattern.matcher(htmlContent);
        while (matcher.find()) {
            String href = matcher.group(1);
            String text = matcher.group(2);
            
            // 링크 URL과 표시 텍스트가 다른 도메인
            if (text.contains("http") && !href.contains(extractDomain(text))) {
                score += 2.0;
                break;
            }
        }
        
        return score;
    }
    
    /**
     * 문자열에서 특정 단어 출현 횟수 계산
     */
    private int countOccurrences(String text, String word) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(word, index)) != -1) {
            count++;
            index += word.length();
        }
        return count;
    }
    
    /**
     * URL에서 도메인 추출
     */
    private String extractDomain(String url) {
        try {
            if (!url.startsWith("http")) {
                url = "http://" + url;
            }
            java.net.URL u = new java.net.URL(url);
            return u.getHost();
        } catch (Exception e) {
            return "";
        }
    }
}