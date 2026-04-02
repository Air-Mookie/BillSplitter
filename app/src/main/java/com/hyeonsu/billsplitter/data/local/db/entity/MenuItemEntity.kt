package com.hyeonsu.billsplitter.data.local.db.entity

/*
 * ============================================================================
 *  MenuItemEntity.kt — 메뉴 항목 Room Entity (DB 테이블 정의)
 * ============================================================================
 *
 *  [클래스 개요]
 *  영수증에 포함된 개별 메뉴 항목을 저장하는 Room Entity이다.
 *  하나의 영수증(ReceiptEntity)에 여러 메뉴 항목이 1:N 관계로 연결된다.
 *
 *  [기술적 의미]
 *  - @ForeignKey를 사용하여 receipts 테이블과의 관계를 명시한다.
 *    → parentColumns: 부모 테이블(receipts)의 기본 키 컬럼 = "id"
 *    → childColumns: 자식 테이블(menu_items)의 외래 키 컬럼 = "receiptId"
 *    → onDelete = CASCADE: 영수증이 삭제되면 연관 메뉴 항목도 자동 삭제
 *
 *  - CASCADE 삭제가 중요한 이유:
 *    → 영수증을 삭제할 때 고아(orphan) 메뉴 레코드가 남지 않는다.
 *    → 별도의 삭제 로직 없이 DB 레벨에서 참조 무결성이 보장된다.
 *
 *  [테이블 스키마]
 *  CREATE TABLE menu_items (
 *      id TEXT PRIMARY KEY,
 *      receiptId TEXT REFERENCES receipts(id) ON DELETE CASCADE,
 *      name TEXT,
 *      price REAL,
 *      quantity INTEGER,
 *      assignedTo TEXT  ← List<String>이 JSON으로 변환되어 저장됨
 *  )
 *
 *  [assignedTo 필드의 역할]
 *  더치페이 핵심 기능: 각 메뉴를 누가 먹었는지 배정하는 정보이다.
 *  예: assignedTo = ["홍길동", "김철수"] → 이 메뉴 가격을 2명이 나눠 낸다.
 *  TypeConverter(Converters)가 List<String>을 JSON 문자열로 변환하여 저장한다.
 * ============================================================================
 */

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

/**
 * 영수증의 개별 메뉴 항목을 저장하는 Room Entity.
 *
 * [관계]
 * menu_items (N) → receipts (1) 관계
 * receiptId 외래 키로 연결되며, 영수증 삭제 시 CASCADE로 함께 삭제된다.
 *
 * @property id 메뉴 항목 고유 식별자 (UUID 문자열, Primary Key)
 * @property receiptId 소속 영수증의 ID (외래 키 → receipts.id)
 *                     → 이 메뉴가 어느 영수증에 속하는지를 나타냄
 * @property name 메뉴 이름 (OCR로 인식된 텍스트, 예: "아메리카노", "生ビール")
 * @property price 메뉴 단가 (예: 4500.0 → 4,500원)
 * @property quantity 수량 (예: 2 → 아메리카노 2잔)
 *                    → 총 금액 = price * quantity
 * @property assignedTo 이 메뉴에 배정된 사람 이름 목록
 *                      → 더치페이 정산의 핵심 데이터
 *                      → 예: ["홍길동", "김철수"] → 가격을 2명이 분담
 *                      → TypeConverter가 JSON 문자열로 변환하여 저장
 */
@Entity(
    tableName = "menu_items",  // SQLite 테이블 이름을 "menu_items"로 지정
    foreignKeys = [
        ForeignKey(
            entity = ReceiptEntity::class,    // 부모 Entity: 영수증
            parentColumns = ["id"],           // 부모의 기본 키 컬럼
            childColumns = ["receiptId"],     // 자식의 외래 키 컬럼
            onDelete = ForeignKey.CASCADE     // 부모 삭제 시 자식도 연쇄 삭제
        )
    ]
)
data class MenuItemEntity(
    @PrimaryKey val id: String,       // 기본 키: UUID 문자열
    val receiptId: String,            // 외래 키: 소속 영수증 ID
    val name: String,                 // 메뉴 이름 (OCR 인식 결과)
    val price: Double,                // 메뉴 단가
    val quantity: Int,                // 수량
    val assignedTo: List<String>      // 배정된 사람 목록 (JSON으로 저장)
)
