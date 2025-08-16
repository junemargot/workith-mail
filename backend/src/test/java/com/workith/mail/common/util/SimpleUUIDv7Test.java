package com.workith.mail.common.util;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

public class SimpleUUIDv7Test {
    
    @Test
    void debugUUIDv7() {
        // 현재 시간으로 UUID 생성
        UUID uuid1 = UUIDv7Generator.generate();
        System.out.println("Generated UUID: " + uuid1);
        System.out.println("Version: " + uuid1.version());
        System.out.println("Variant: " + uuid1.variant());
        
        // 특정 시간으로 UUID 생성
        Instant specificTime = Instant.parse("2024-01-01T12:00:00Z");
        System.out.println("Target time: " + specificTime + " (" + specificTime.toEpochMilli() + "ms)");
        
        UUID uuid2 = UUIDv7Generator.generate(specificTime);
        System.out.println("Generated UUID for specific time: " + uuid2);
        System.out.println("Version: " + uuid2.version());
        
        // 타임스탬프 추출
        Instant extracted = UUIDv7Generator.extractTimestamp(uuid2);
        System.out.println("Extracted time: " + extracted + " (" + extracted.toEpochMilli() + "ms)");
        
        System.out.println("Time match: " + (specificTime.toEpochMilli() == extracted.toEpochMilli()));
        
        // 비트 분석
        long mostSigBits = uuid2.getMostSignificantBits();
        System.out.println("Most significant bits: " + Long.toHexString(mostSigBits));
        System.out.println("Timestamp part: " + Long.toHexString(mostSigBits >>> 16));
        System.out.println("Expected timestamp: " + Long.toHexString(specificTime.toEpochMilli()));
    }
}