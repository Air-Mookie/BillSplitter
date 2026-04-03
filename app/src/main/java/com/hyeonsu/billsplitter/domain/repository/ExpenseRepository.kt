package com.hyeonsu.billsplitter.domain.repository

import com.hyeonsu.billsplitter.domain.model.ExpenseCategory
import kotlinx.coroutines.flow.Flow

/**
 * ========================================================================
 * ExpenseRepository — 지출 기록 저장소 인터페이스 (가계부)
 * ========================================================================
 *
 * [발표 포인트]
 * Domain 계층의 추상화 인터페이스로, 지출 데이터의 CRUD와
 * 월별/카테고리별 집계를 정의합니다.
 * 실제 구현은 Data 계층의 ExpenseRepositoryImpl에서 Room DB를 사용합니다.
 */
interface ExpenseRepository {

    /** 지출 기록을 저장합니다 */
    suspend fun saveExpense(expense: ExpenseRecord)

    /** 여러 지출 기록을 일괄 저장합니다 */
    suspend fun saveAll(expenses: List<ExpenseRecord>)

    /** 특정 월의 전체 지출 내역을 조회합니다 */
    fun getByMonth(yearMonth: String): Flow<List<ExpenseRecord>>

    /** 월별 카테고리별 합계를 조회합니다 (차트 데이터) */
    fun getCategorySummary(yearMonth: String): Flow<List<CategoryTotal>>

    /** 특정 월의 총 지출액을 조회합니다 */
    fun getMonthlyTotal(yearMonth: String): Flow<Double>

    /** 최근 N개 지출 내역을 조회합니다 */
    fun getRecent(limit: Int = 10): Flow<List<ExpenseRecord>>

    /** 지출 기록을 삭제합니다 */
    suspend fun delete(id: Long)

    /** 지출의 카테고리를 수정합니다 (사용자 수동 변경) */
    suspend fun updateCategory(id: Long, category: ExpenseCategory)
}

/**
 * 지출 기록 도메인 모델.
 *
 * @property id        DB ID (0이면 새 기록)
 * @property itemName  품목명
 * @property price     가격
 * @property category  자동 분류된 카테고리
 * @property date      지출 날짜 (yyyy-MM-dd)
 * @property yearMonth 월별 집계용 (yyyy-MM)
 * @property receiptId 연결된 영수증 ID
 * @property memo      사용자 메모
 */
data class ExpenseRecord(
    val id: Long = 0,
    val itemName: String,
    val price: Double,
    val category: ExpenseCategory,
    val date: String,
    val yearMonth: String,
    val receiptId: Long? = null,
    val memo: String? = null
)

/**
 * 카테고리별 합계 (차트 데이터용).
 */
data class CategoryTotal(
    val category: ExpenseCategory,
    val total: Double
)
