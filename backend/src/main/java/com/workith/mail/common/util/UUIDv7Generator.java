package com.workith.mail.common.util;

import org.hibernate.engine.spi.SharedSessionContractImplementor;
import org.hibernate.id.IdentifierGenerator;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * UUIDv7 생성기
 * 
 * UUIDv7은 시간 순서가 보장되는 UUID로, 다음과 같은 구조를 가집니다:
 * - 48비트: Unix timestamp (milliseconds)
 * - 12비트: 버전과 추가 타임스탬프 정보
 * - 14비트: 랜덤 또는 카운터 (동일 밀리초 내 순서 보장)
 * - 48비트: 랜덤 데이터
 * 
 * 장점:
 * 1. 시간 순서 보장으로 데이터베이스 성능 향상
 * 2. 인덱스 단편화 최소화
 * 3. 범위 쿼리 최적화
 * 4. 정렬된 삽입으로 인한 B-Tree 성능 향상
 */
public final class UUIDv7Generator implements IdentifierGenerator {
    
    private static final int VERSION = 7;
    private static final long VERSION_MASK = 0x7000L;
    private static final long VERSION_SHIFT = 12;
    
    // 동일 밀리초 내에서 순서를 보장하기 위한 카운터
    private static volatile long lastTimestamp = 0;
    private static volatile int counter = 0;
    private static final Object LOCK = new Object();
    
    // 과거 시점에 대한 카운터 관리를 위한 ThreadLocal
    private static final ThreadLocal<Long> pastTimestamp = new ThreadLocal<>();
    private static final ThreadLocal<Integer> pastCounter = new ThreadLocal<>();
    
    // 암호학적으로 안전한 랜덤 생성기
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    
    /**
     * Hibernate IdentifierGenerator 인터페이스 구현
     */
    @Override
    public Object generate(SharedSessionContractImplementor session, Object object) {
        return generate();
    }
    
    /**
     * UUIDv7을 생성합니다.
     * 
     * @return 시간 순서가 보장되는 UUIDv7
     */
    public static UUID generate() {
        return generate(Instant.now());
    }
    
    /**
     * 특정 시점에 대한 UUIDv7을 생성합니다.
     * 주로 테스트 목적으로 사용됩니다.
     * 
     * @param instant 생성 시점
     * @return 지정된 시점의 UUIDv7
     */
    public static UUID generate(Instant instant) {
        long timestampMs = instant.toEpochMilli();
        
        // 동일 밀리초 내에서 순서를 보장하기 위한 카운터 처리
        int currentCounter;
        synchronized (LOCK) {
            if (timestampMs == lastTimestamp) {
                // 동일한 타임스탬프인 경우 카운터 증가
                counter = (counter + 1) & 0x3FFF; // 14비트 마스크
                if (counter == 0) {
                    // 카운터 오버플로우 시 1ms 증가
                    timestampMs++;
                    lastTimestamp = timestampMs;
                }
                currentCounter = counter;
            } else if (timestampMs > lastTimestamp) {
                // 미래 시간인 경우 정상 처리
                counter = ThreadLocalRandom.current().nextInt(0x1000); // 12비트 랜덤 시작값
                currentCounter = counter;
                lastTimestamp = timestampMs;
            } else {
                // 과거 시간에 대한 UUID 생성 요청
                // ThreadLocal을 사용하여 동일 시점에 대한 순서 보장
                Long prevPastTimestamp = pastTimestamp.get();
                Integer prevPastCounter = pastCounter.get();
                
                if (prevPastTimestamp != null && prevPastTimestamp == timestampMs) {
                    // 동일한 과거 시점에 대한 연속 생성 - 카운터 증가
                    currentCounter = (prevPastCounter + 1) & 0x3FFF;
                } else {
                    // 새로운 과거 시점 - 랜덤 시작값
                    currentCounter = ThreadLocalRandom.current().nextInt(0x1000);
                }
                
                // ThreadLocal 업데이트 (과거 시점 전용)
                pastTimestamp.set(timestampMs);
                pastCounter.set(currentCounter);
                
                // lastTimestamp는 업데이트하지 않음 (과거 시점이므로)
            }
        }
        
        return createUUIDv7(timestampMs, currentCounter);
    }
    
    /**
     * UUIDv7 구조체를 생성합니다.
     * 
     * @param timestampMs 타임스탬프 (밀리초)
     * @param counter 카운터 값
     * @return UUIDv7
     */
    private static UUID createUUIDv7(long timestampMs, int counter) {
        // UUIDv7 구조 생성 (RFC 4122 기반)
        // 상위 64비트: [timestamp_ms(48)] [version(4)] [rand_a(12)]
        long mostSigBits = (timestampMs & 0xFFFFFFFFFFFFL) << 16; // 48비트 타임스탬프
        mostSigBits |= 0x7000L; // 4비트 버전 7 (비트 12-15에 0111)
        mostSigBits |= (counter >>> 2) & 0x0FFF; // 상위 12비트 counter
        
        // 하위 64비트: [variant(2)] [rand_b(62)]
        long leastSigBits = 0x8000000000000000L; // Variant 10 (RFC 4122)
        leastSigBits |= ((long) (counter & 0x3)) << 60; // 하위 2비트 counter
        leastSigBits |= SECURE_RANDOM.nextLong() & 0x0FFFFFFFFFFFFFFFL; // 60비트 랜덤
        
        return new UUID(mostSigBits, leastSigBits);
    }
    
    /**
     * UUIDv7에서 타임스탬프를 추출합니다.
     * 
     * @param uuid UUIDv7
     * @return 추출된 타임스탬프 (Instant)
     * @throws IllegalArgumentException UUID가 UUIDv7이 아닌 경우
     */
    public static Instant extractTimestamp(UUID uuid) {
        if (uuid.version() != VERSION) {
            throw new IllegalArgumentException("UUID is not version 7: " + uuid);
        }
        
        // 상위 48비트에서 타임스탬프 추출
        // mostSigBits의 상위 48비트가 타임스탬프
        // 48비트 마스크를 적용하여 정확한 타임스탬프 추출
        long timestampMs = (uuid.getMostSignificantBits() >>> 16) & 0xFFFFFFFFFFFFL;
        return Instant.ofEpochMilli(timestampMs);
    }
    
    /**
     * 두 UUIDv7의 생성 시간을 비교합니다.
     * 
     * @param uuid1 첫 번째 UUID
     * @param uuid2 두 번째 UUID
     * @return 시간 비교 결과 (음수: uuid1이 먼저, 0: 동일, 양수: uuid2가 먼저)
     */
    public static int compareByTimestamp(UUID uuid1, UUID uuid2) {
        Instant time1 = extractTimestamp(uuid1);
        Instant time2 = extractTimestamp(uuid2);
        return time1.compareTo(time2);
    }
    
    /**
     * UUIDv7인지 확인합니다.
     * 
     * @param uuid 확인할 UUID
     * @return UUIDv7 여부
     */
    public static boolean isUUIDv7(UUID uuid) {
        return uuid != null && uuid.version() == VERSION;
    }
    
    /**
     * 문자열을 UUIDv7으로 파싱하고 검증합니다.
     * 
     * @param uuidString UUID 문자열
     * @return 파싱된 UUIDv7
     * @throws IllegalArgumentException 유효하지 않은 UUIDv7인 경우
     */
    public static UUID fromString(String uuidString) {
        UUID uuid = UUID.fromString(uuidString);
        if (!isUUIDv7(uuid)) {
            throw new IllegalArgumentException("String does not represent a valid UUIDv7: " + uuidString);
        }
        return uuid;
    }
    
    /**
     * 현재 시간을 기준으로 한 UUIDv7을 문자열로 생성합니다.
     * 
     * @return UUIDv7 문자열
     */
    public static String generateAsString() {
        return generate().toString();
    }
}