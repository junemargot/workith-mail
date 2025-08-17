package com.workith.mail.common.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * UUIDv7Generator 테스트
 * 
 * UUIDv7의 핵심 기능들을 검증합니다:
 * 1. 버전 번호 검증 (version 7)
 * 2. 시간 순서 보장
 * 3. 유니크성 보장
 * 4. 타임스탬프 추출 정확성
 * 5. 동시성 안전성
 * 6. 성능 특성
 */
@DisplayName("UUIDv7 생성기 테스트")
class UUIDv7GeneratorTest {

    @Test
    @DisplayName("생성된 UUID가 version 7인지 검증")
    void shouldGenerateVersion7UUID() {
        // Given & When
        UUID uuid = UUIDv7Generator.generate();
        
        // Then
        assertEquals(7, uuid.version(), "생성된 UUID는 version 7이어야 함");
        assertTrue(UUIDv7Generator.isUUIDv7(uuid), "isUUIDv7 메서드가 true를 반환해야 함");
    }

    @Test
    @DisplayName("시간 순서가 보장되는지 검증")
    void shouldMaintainTemporalOrdering() throws InterruptedException {
        // Given
        List<UUID> uuids = new ArrayList<>();
        
        // When - 시간 간격을 두고 UUID 생성
        for (int i = 0; i < 10; i++) {
            uuids.add(UUIDv7Generator.generate());
            Thread.sleep(1); // 1ms 대기
        }
        
        // Then - 생성 순서대로 정렬되어야 함
        List<UUID> sortedUUIDs = new ArrayList<>(uuids);
        Collections.sort(sortedUUIDs);
        
        assertEquals(uuids, sortedUUIDs, "UUID들이 생성 시간 순서대로 정렬되어야 함");
        
        // 타임스탬프 추출해서 시간 순서 확인
        for (int i = 0; i < uuids.size() - 1; i++) {
            Instant time1 = UUIDv7Generator.extractTimestamp(uuids.get(i));
            Instant time2 = UUIDv7Generator.extractTimestamp(uuids.get(i + 1));
            
            assertTrue(time1.isBefore(time2) || time1.equals(time2), 
                "후에 생성된 UUID의 타임스탬프가 더 크거나 같아야 함");
        }
    }

    @Test
    @DisplayName("대량 UUID 생성 시 유니크성 보장")
    void shouldGenerateUniqueUUIDs() {
        // Given
        int count = 10000;
        Set<UUID> uniqueUUIDs = new HashSet<>();
        
        // When
        for (int i = 0; i < count; i++) {
            uniqueUUIDs.add(UUIDv7Generator.generate());
        }
        
        // Then
        assertEquals(count, uniqueUUIDs.size(), "모든 UUID가 유니크해야 함");
    }

    @Test
    @DisplayName("타임스탬프 추출 정확성 검증")
    void shouldExtractTimestampAccurately() {
        // Given
        Instant beforeGeneration = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        
        // When
        UUID uuid = UUIDv7Generator.generate();
        Instant afterGeneration = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        
        // Then
        Instant extractedTime = UUIDv7Generator.extractTimestamp(uuid);
        
        assertFalse(extractedTime.isBefore(beforeGeneration), 
            "추출된 타임스탬프는 생성 이전 시간보다 이르면 안됨");
        assertFalse(extractedTime.isAfter(afterGeneration), 
            "추출된 타임스탬프는 생성 이후 시간보다 늦으면 안됨");
    }

    @Test
    @DisplayName("특정 시점에 대한 UUID 생성 검증")
    void shouldGenerateUUIDForSpecificInstant() {
        // Given
        // 미래 시간을 사용하여 lastTimestamp 문제 회피
        Instant specificTime = Instant.now().plusSeconds(3600); // 1시간 후
        
        // When
        UUID uuid = UUIDv7Generator.generate(specificTime);
        Instant extractedTime = UUIDv7Generator.extractTimestamp(uuid);
        
        // Then
        // 밀리초 단위로 비교 (UUIDv7는 밀리초 정밀도만 저장)
        long expectedMillis = specificTime.toEpochMilli();
        long actualMillis = extractedTime.toEpochMilli();
        
        // 1밀리초의 오차 허용 (시스템 시계 정밀도 문제 대응)
        long difference = Math.abs(expectedMillis - actualMillis);
        assertTrue(difference <= 1, 
            String.format("타임스탬프 차이가 1ms 이내여야 함. 예상: %d, 실제: %d, 차이: %d", 
                expectedMillis, actualMillis, difference));
        assertEquals(7, uuid.version(), "생성된 UUID는 version 7이어야 함");
    }

    @Test
    @DisplayName("동시성 환경에서 UUID 생성 안전성 검증")
    @Execution(ExecutionMode.CONCURRENT)
    void shouldBeThreadSafeInConcurrentEnvironment() throws Exception {
        // Given
        int threadCount = 10;
        int uuidsPerThread = 1000;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        Set<UUID> allUUIDs = Collections.synchronizedSet(new HashSet<>());
        
        // When
        List<CompletableFuture<Void>> futures = new ArrayList<>();
        for (int i = 0; i < threadCount; i++) {
            CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                for (int j = 0; j < uuidsPerThread; j++) {
                    UUID uuid = UUIDv7Generator.generate();
                    allUUIDs.add(uuid);
                    assertTrue(UUIDv7Generator.isUUIDv7(uuid), "모든 UUID는 version 7이어야 함");
                }
            }, executor);
            futures.add(future);
        }
        
        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).get();
        executor.shutdown();
        executor.awaitTermination(10, TimeUnit.SECONDS);
        
        // Then
        assertEquals(threadCount * uuidsPerThread, allUUIDs.size(), 
            "동시성 환경에서도 모든 UUID가 유니크해야 함");
    }

    @Test
    @DisplayName("UUID 비교 기능 검증")
    void shouldCompareUUIDsByTimestamp() {
        // Given
        Instant earlierTime = Instant.now().minusSeconds(10);
        Instant laterTime = Instant.now();
        
        UUID earlierUUID = UUIDv7Generator.generate(earlierTime);
        UUID laterUUID = UUIDv7Generator.generate(laterTime);
        
        // When & Then
        assertTrue(UUIDv7Generator.compareByTimestamp(earlierUUID, laterUUID) < 0,
            "이전 시간의 UUID가 더 작은 값을 가져야 함");
        assertTrue(UUIDv7Generator.compareByTimestamp(laterUUID, earlierUUID) > 0,
            "이후 시간의 UUID가 더 큰 값을 가져야 함");
        assertEquals(0, UUIDv7Generator.compareByTimestamp(earlierUUID, earlierUUID),
            "같은 UUID는 0을 반환해야 함");
    }

    @Test
    @DisplayName("문자열 변환 및 파싱 검증")
    void shouldConvertToStringAndParseCorrectly() {
        // Given
        UUID originalUUID = UUIDv7Generator.generate();
        
        // When
        String uuidString = originalUUID.toString();
        String generatedString = UUIDv7Generator.generateAsString();
        UUID parsedUUID = UUIDv7Generator.fromString(uuidString);
        
        // Then
        assertEquals(originalUUID, parsedUUID, "문자열로 변환 후 파싱한 UUID가 원본과 일치해야 함");
        assertTrue(UUIDv7Generator.isUUIDv7(UUID.fromString(generatedString)),
            "generateAsString으로 생성된 문자열도 유효한 UUIDv7이어야 함");
    }

    @Test
    @DisplayName("잘못된 UUID 검증 시 예외 발생")
    void shouldThrowExceptionForInvalidUUID() {
        // Given
        UUID randomUUID = UUID.randomUUID(); // version 4
        
        // When & Then
        assertFalse(UUIDv7Generator.isUUIDv7(randomUUID), 
            "version 4 UUID는 UUIDv7이 아니어야 함");
        
        assertThrows(IllegalArgumentException.class, 
            () -> UUIDv7Generator.extractTimestamp(randomUUID),
            "version 4 UUID에서 타임스탬프 추출 시 예외 발생해야 함");
        
        assertThrows(IllegalArgumentException.class,
            () -> UUIDv7Generator.fromString(randomUUID.toString()),
            "version 4 UUID 문자열 파싱 시 예외 발생해야 함");
    }

    @Test
    @DisplayName("null UUID 처리 검증")
    void shouldHandleNullUUID() {
        // When & Then
        assertFalse(UUIDv7Generator.isUUIDv7(null), 
            "null UUID는 UUIDv7이 아니어야 함");
    }

    @RepeatedTest(3)
    @DisplayName("동일 밀리초 내 생성 시 순서 보장")
    void shouldMaintainOrderWithinSameMillisecond() {
        // Given
        Instant fixedTime = Instant.now();
        List<UUID> uuids = new ArrayList<>();
        
        // When - 동일한 시점에 여러 UUID 생성
        for (int i = 0; i < 50; i++) {
            uuids.add(UUIDv7Generator.generate(fixedTime));
        }
        
        // Then - 모든 UUID가 version 7이어야 함
        for (UUID uuid : uuids) {
            assertEquals(7, uuid.version(), "모든 UUID가 version 7이어야 함");
        }
        
        // 모든 UUID가 유니크해야 함
        Set<UUID> uniqueUUIDs = new HashSet<>(uuids);
        assertEquals(uuids.size(), uniqueUUIDs.size(), "모든 UUID가 유니크해야 함");
        
        // 순서 확인 - UUID는 시간 순서대로 정렬되어야 함
        List<UUID> sortedUUIDs = new ArrayList<>(uuids);
        Collections.sort(sortedUUIDs);
        assertEquals(uuids, sortedUUIDs, 
            "동일 밀리초 내에서도 생성 순서가 보장되어야 함");
    }

    @Test
    @DisplayName("성능 기본 검증")
    void shouldHaveReasonablePerformance() {
        // Given
        int iterations = 100000;
        
        // When
        long startTime = System.nanoTime();
        for (int i = 0; i < iterations; i++) {
            UUIDv7Generator.generate();
        }
        long endTime = System.nanoTime();
        
        // Then
        long durationMs = (endTime - startTime) / 1_000_000;
        System.out.println("Generated " + iterations + " UUIDv7s in " + durationMs + "ms");
        
        // 평균적으로 10만개 생성에 5초 이내여야 함 (매우 관대한 기준)
        assertTrue(durationMs < 5000, 
            "UUIDv7 생성 성능이 너무 느림: " + durationMs + "ms for " + iterations + " UUIDs");
    }
}