package com.hyeonsu.billsplitter.data.local.db

import androidx.room.*
import com.hyeonsu.billsplitter.data.local.db.entity.ExpenseEntity
import kotlinx.coroutines.flow.Flow

/**
 * ========================================================================
 * ExpenseDao — 지출 데이터 접근 객체
 * ========================================================================
 *
 * [발표 포인트]
 * Room DAO는 SQL 쿼리를 Kotlin 함수로 추상화합니다.
 * Flow를 반환하여 데이터 변경 시 UI가 자동으로 업데이트됩니다.
 *
 * [핵심 쿼리]
 * - 월별 전체 지출 조회
 * - 월별 카테고리별 합계 (차트용)
 * - 월별 총 지출액
 * - 최근 지출 내역
 */
@Dao
interface ExpenseDao {

    /**
     * 지출 기록을 저장합니다.
     * 정산 완료 시 각 품목이 개별 ExpenseEntity로 저장됩니다.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(expense: ExpenseEntity): Long

    /**
     * 여러 지출 기록을 일괄 저장합니다.
     * 영수증 하나에 메뉴가 여러 개이므로 일괄 저장이 효율적입니다.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(expenses: List<ExpenseEntity>)

    /**
     * 특정 월의 전체 지출 내역을 조회합니다.
     * Flow로 반환하여 새 지출 추가 시 UI가 자동 업데이트됩니다.
     *
     * @param yearMonth 조회할 월 (예: "2026-04")
     * @return 해당 월의 지출 목록 (날짜 내림차순)
     */
    @Query("SELECT * FROM expenses WHERE yearMonth = :yearMonth ORDER BY date DESC, id DESC")
    fun getByMonth(yearMonth: String): Flow<List<ExpenseEntity>>

    /**
     * 월별 카테고리별 합계를 조회합니다 (차트 데이터용).
     *
     * [발표 포인트]
     * "이 쿼리가 가계부의 핵심 인사이트를 제공합니다.
     *  GROUP BY로 카테고리별 합산을 하여
     *  '식비 32만원, 카페 8만원, 교통 5만원' 같은 데이터를 만듭니다."
     *
     * @param yearMonth 조회할 월 (예: "2026-04")
     * @return 카테고리-합계 쌍 리스트
     */
    @Query("""
        SELECT category, SUM(price) as total
        FROM expenses
        WHERE yearMonth = :yearMonth
        GROUP BY category
        ORDER BY total DESC
    """)
    fun getCategorySummary(yearMonth: String): Flow<List<CategorySummary>>

    /**
     * 특정 월의 총 지출액을 조회합니다.
     *
     * @param yearMonth 조회할 월 (예: "2026-04")
     * @return 총 지출액 (Flow)
     */
    @Query("SELECT COALESCE(SUM(price), 0) FROM expenses WHERE yearMonth = :yearMonth")
    fun getMonthlyTotal(yearMonth: String): Flow<Double>

    /**
     * 최근 N개의 지출 내역을 조회합니다 (홈 화면 요약용).
     *
     * @param limit 조회할 개수
     * @return 최근 지출 목록
     */
    @Query("SELECT * FROM expenses ORDER BY date DESC, id DESC LIMIT :limit")
    fun getRecent(limit: Int = 10): Flow<List<ExpenseEntity>>

    /**
     * 지출 기록을 삭제합니다.
     */
    @Delete
    suspend fun delete(expense: ExpenseEntity)

    /**
     * 지출 기록을 수정합니다 (카테고리 수정 등).
     */
    @Update
    suspend fun update(expense: ExpenseEntity)
}

/**
 * 카테고리별 합계 데이터 클래스 (Room Query 결과 매핑용).
 *
 * @property category 카테고리명 (ExpenseCategory.name)
 * @property total    해당 카테고리의 총 지출액
 */
data class CategorySummary(
    val category: String,
    val total: Double
)
