package com.hyeonsu.billsplitter.data.local.db

/*
 * ============================================================================
 *  Converters.kt — Room TypeConverter (타입 변환기)
 * ============================================================================
 *
 *  [클래스 개요]
 *  Room 데이터베이스가 기본적으로 저장할 수 없는 복합 타입을
 *  저장 가능한 원시 타입으로 변환하는 TypeConverter 모음이다.
 *
 *  [기술적 의미]
 *  - SQLite는 TEXT, INTEGER, REAL, BLOB 같은 원시 타입만 저장할 수 있다.
 *    → List<String>은 SQLite가 직접 저장할 수 없는 복합 타입이다.
 *    → TypeConverter가 List<String> ↔ JSON 문자열로 상호 변환한다.
 *
 *  - Moshi 라이브러리를 사용하여 JSON 직렬화/역직렬화를 수행한다.
 *    → Moshi는 Gson보다 가볍고, Kotlin 친화적이며, null 안전성이 우수하다.
 *    → Square에서 개발한 현대적인 JSON 라이브러리이다.
 *
 *  [사용되는 곳]
 *  - ReceiptEntity.rawOcrLines: List<String> → OCR로 인식한 원본 텍스트 줄 목록
 *  - MenuItemEntity.assignedTo: List<String> → 해당 메뉴에 배정된 사람 이름 목록
 *
 *  [변환 예시]
 *  List<String>: ["아메리카노 4,500", "카페라떼 5,000"]
 *    ↓ fromStringList()
 *  JSON String: "[\"아메리카노 4,500\",\"카페라떼 5,000\"]"
 *    ↓ toStringList()
 *  List<String>: ["아메리카노 4,500", "카페라떼 5,000"]
 * ============================================================================
 */

import androidx.room.TypeConverter
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types

/**
 * Room DB용 타입 변환기 클래스.
 *
 * @TypeConverters 어노테이션으로 AppDatabase에 등록하면,
 * Room이 Entity 필드를 저장/조회할 때 자동으로 이 변환기를 호출한다.
 */
class Converters {

    /**
     * Moshi JSON 파서 인스턴스.
     * 기본 빌더로 생성하며, Kotlin 리플렉션 어댑터 없이도
     * 단순 타입(String, List 등)은 처리 가능하다.
     */
    private val moshi = Moshi.Builder().build()

    /**
     * List<String>의 제네릭 타입 정보.
     * Java의 타입 소거(type erasure) 때문에 런타임에 제네릭 정보가 사라지므로,
     * Moshi의 Types.newParameterizedType()으로 명시적으로 타입을 지정해야 한다.
     * → 이것이 없으면 Moshi가 List의 원소 타입을 알 수 없다.
     */
    private val listType = Types.newParameterizedType(List::class.java, String::class.java)

    /**
     * List<String> 전용 JSON 어댑터.
     * 이 어댑터가 List<String> ↔ JSON String 변환을 수행한다.
     */
    private val adapter = moshi.adapter<List<String>>(listType)

    /**
     * List<String>을 JSON 문자열로 변환한다 (DB 저장 시 호출).
     *
     * [동작 과정]
     * 1. null인 경우 빈 리스트로 대체 (NPE 방지)
     * 2. Moshi 어댑터가 리스트를 JSON 배열 문자열로 직렬화
     * 3. Room이 이 문자열을 SQLite TEXT 컬럼에 저장
     *
     * @param value 저장할 문자열 리스트 (null 가능)
     * @return JSON 배열 문자열 (예: '["홍길동","김철수"]')
     */
    @TypeConverter
    fun fromStringList(value: List<String>?): String = adapter.toJson(value ?: emptyList())

    /**
     * JSON 문자열을 List<String>으로 변환한다 (DB 조회 시 호출).
     *
     * [동작 과정]
     * 1. SQLite에서 읽은 TEXT 값을 Moshi 어댑터로 역직렬화
     * 2. JSON 파싱 실패 시 null이 반환되므로 빈 리스트로 대체
     * 3. Room이 이 리스트를 Entity 필드에 설정
     *
     * @param value SQLite에서 읽은 JSON 문자열
     * @return 파싱된 문자열 리스트 (파싱 실패 시 빈 리스트)
     */
    @TypeConverter
    fun toStringList(value: String): List<String> = adapter.fromJson(value) ?: emptyList()
}
