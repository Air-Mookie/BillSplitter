package com.hyeonsu.billsplitter.data.local.db.entity

/*
 * ============================================================================
 *  ReceiptEntity.kt — 영수증 Room Entity (DB 테이블 정의)
 * ============================================================================
 *
 *  [클래스 개요]
 *  SQLite 데이터베이스의 "receipts" 테이블 스키마를 정의하는 Entity 클래스이다.
 *  하나의 영수증에 대한 전체 금액 정보, 통화, 팁, 할인 등을 저장한다.
 *
 *  [기술적 의미]
 *  - @Entity 어노테이션이 붙은 data class는 Room이 자동으로 SQLite 테이블로 매핑한다.
 *    → 각 프로퍼티가 테이블의 컬럼이 된다.
 *    → 컴파일 타임에 CREATE TABLE SQL이 자동 생성된다.
 *
 *  - @PrimaryKey로 지정된 id 필드가 테이블의 기본 키(Primary Key)이다.
 *    → UUID 문자열을 사용하여 고유성을 보장한다.
 *    → autoGenerate를 사용하지 않는 이유: Domain 레이어에서 ID를 생성하여
 *      오프라인에서도 충돌 없이 동작하게 하기 위함이다.
 *
 *  [테이블 스키마]
 *  CREATE TABLE receipts (
 *      id TEXT PRIMARY KEY,
 *      subtotal REAL,
 *      taxAmount REAL,
 *      discountAmount REAL,
 *      tipPercent REAL,
 *      tipAmount REAL,
 *      totalAmount REAL,
 *      currencyCode TEXT,
 *      createdAt INTEGER,
 *      rawOcrLines TEXT  ← List<String>이 JSON으로 변환되어 저장됨
 *  )
 *
 *  [Entity와 Domain Model의 분리]
 *  이 Entity는 DB 저장 전용이며, UI에서 사용하는 Domain Model(Receipt)과 분리되어 있다.
 *  → DB 스키마 변경이 UI 로직에 영향을 주지 않는다.
 *  → ReceiptRepositoryImpl에서 Entity ↔ Domain 변환을 담당한다.
 * ============================================================================
 */

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 영수증 정보를 저장하는 Room Entity.
 *
 * 하나의 영수증이 하나의 행(row)으로 저장되며,
 * 관련 메뉴 항목들은 menu_items 테이블에서 receiptId로 참조된다.
 *
 * @property id 영수증 고유 식별자 (UUID 문자열, Primary Key)
 * @property subtotal 소계 — 메뉴 가격의 합계 (세금/할인 적용 전)
 * @property taxAmount 세금 금액 (예: 부가세 10%)
 * @property discountAmount 할인 금액 (쿠폰, 멤버십 할인 등)
 * @property tipPercent 팁 비율 (예: 15.0 = 15%). null이면 팁 없음
 * @property tipAmount 팁 금액 (직접 입력한 경우). null이면 비율로 계산
 * @property totalAmount 최종 결제 금액 (소계 + 세금 - 할인 + 팁)
 * @property currencyCode 통화 코드 (ISO 4217, 예: "KRW", "JPY", "USD")
 * @property createdAt 영수증 생성 시각 (Unix 타임스탬프, 밀리초)
 *                     → 영수증 목록을 최신순으로 정렬할 때 사용
 * @property rawOcrLines OCR로 인식한 원본 텍스트 줄 목록
 *                       → TypeConverter(Converters)가 List<String> ↔ JSON 변환
 *                       → 나중에 인식 결과를 재확인할 때 활용
 */
@Entity(tableName = "receipts")  // SQLite 테이블 이름을 "receipts"로 지정
data class ReceiptEntity(
    @PrimaryKey val id: String,          // 기본 키: UUID 문자열
    val subtotal: Double,                // 소계 (세금/할인 전 메뉴 합계)
    val taxAmount: Double,               // 세금 금액
    val discountAmount: Double,          // 할인 금액
    val tipPercent: Double?,             // 팁 비율 (%, nullable)
    val tipAmount: Double?,              // 팁 금액 (직접 입력, nullable)
    val totalAmount: Double,             // 최종 결제 금액
    val currencyCode: String,            // 통화 코드 (ISO 4217)
    val createdAt: Long,                 // 생성 시각 (Unix timestamp, ms)
    val rawOcrLines: List<String>        // OCR 원본 텍스트 (JSON으로 저장)
)
