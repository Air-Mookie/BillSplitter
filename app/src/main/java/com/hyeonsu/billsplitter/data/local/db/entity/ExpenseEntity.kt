package com.hyeonsu.billsplitter.data.local.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * ========================================================================
 * ExpenseEntity — 품목별 지출 기록 Room Entity
 * ========================================================================
 *
 * [발표 포인트]
 * 기존 가계부 앱: "4월 3일 - 식비 45,000원" (총액만 기록)
 * BillSplitter:  "4월 3일 - 아메리카노 4,500원(카페), 삼겹살 15,000원(식비)" (품목 단위)
 *
 * 이 Entity는 영수증의 개별 품목을 저장하여
 * "편의점 음료에 월 5만원 쓰고 있다" 같은 인사이트를 제공합니다.
 *
 * [테이블 구조]
 * expenses 테이블:
 * | id | itemName | price | category | date | receiptId | memo |
 *
 * @property id         자동 생성 PK
 * @property itemName   품목명 (OCR에서 파싱, 예: "아메리카노 ICE")
 * @property price      가격 (원화 기준)
 * @property category   자동 분류된 카테고리 (예: "CAFE")
 * @property date       지출 날짜 (ISO 8601, 예: "2026-04-03")
 * @property yearMonth  월별 집계용 (예: "2026-04")
 * @property receiptId  연결된 영수증 ID (정산 히스토리와 연결, nullable)
 * @property memo       사용자 메모 (선택)
 */
@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val itemName: String,
    val price: Double,
    val category: String,         // ExpenseCategory.name (예: "FOOD", "CAFE")
    val date: String,             // "2026-04-03"
    val yearMonth: String,        // "2026-04" (월별 집계 인덱스)
    val receiptId: Long? = null,  // 정산 히스토리 연결 (nullable)
    val memo: String? = null
)
