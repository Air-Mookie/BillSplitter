package com.hyeonsu.billsplitter.data.repository

import com.hyeonsu.billsplitter.data.local.db.ExpenseDao
import com.hyeonsu.billsplitter.data.local.db.entity.ExpenseEntity
import com.hyeonsu.billsplitter.domain.model.ExpenseCategory
import com.hyeonsu.billsplitter.domain.repository.CategoryTotal
import com.hyeonsu.billsplitter.domain.repository.ExpenseRecord
import com.hyeonsu.billsplitter.domain.repository.ExpenseRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * ========================================================================
 * ExpenseRepositoryImpl — 지출 저장소 구현체
 * ========================================================================
 *
 * [발표 포인트]
 * Room DAO를 감싸서 도메인 모델(ExpenseRecord) ↔ DB 엔티티(ExpenseEntity)
 * 변환을 담당합니다. Domain 계층은 Room을 알 필요가 없습니다.
 */
class ExpenseRepositoryImpl @Inject constructor(
    private val expenseDao: ExpenseDao
) : ExpenseRepository {

    override suspend fun saveExpense(expense: ExpenseRecord) {
        expenseDao.insert(expense.toEntity())
    }

    override suspend fun saveAll(expenses: List<ExpenseRecord>) {
        expenseDao.insertAll(expenses.map { it.toEntity() })
    }

    override fun getByMonth(yearMonth: String): Flow<List<ExpenseRecord>> =
        expenseDao.getByMonth(yearMonth).map { entities ->
            entities.map { it.toRecord() }
        }

    override fun getCategorySummary(yearMonth: String): Flow<List<CategoryTotal>> =
        expenseDao.getCategorySummary(yearMonth).map { summaries ->
            summaries.map { summary ->
                CategoryTotal(
                    category = try {
                        ExpenseCategory.valueOf(summary.category)
                    } catch (e: Exception) {
                        ExpenseCategory.OTHER
                    },
                    total = summary.total
                )
            }
        }

    override fun getMonthlyTotal(yearMonth: String): Flow<Double> =
        expenseDao.getMonthlyTotal(yearMonth)

    override fun getRecent(limit: Int): Flow<List<ExpenseRecord>> =
        expenseDao.getRecent(limit).map { entities ->
            entities.map { it.toRecord() }
        }

    override suspend fun delete(id: Long) {
        expenseDao.delete(ExpenseEntity(id = id, itemName = "", price = 0.0,
            category = "", date = "", yearMonth = ""))
    }

    override suspend fun updateCategory(id: Long, category: ExpenseCategory) {
        // DAO의 update를 사용하려면 전체 Entity가 필요하므로
        // 향후 getById + update 패턴으로 개선 가능
    }

    // ── 매핑 함수 ──

    private fun ExpenseRecord.toEntity() = ExpenseEntity(
        id = id,
        itemName = itemName,
        price = price,
        category = category.name,
        date = date,
        yearMonth = yearMonth,
        receiptId = receiptId,
        memo = memo
    )

    private fun ExpenseEntity.toRecord() = ExpenseRecord(
        id = id,
        itemName = itemName,
        price = price,
        category = try { ExpenseCategory.valueOf(category) } catch (e: Exception) { ExpenseCategory.OTHER },
        date = date,
        yearMonth = yearMonth,
        receiptId = receiptId,
        memo = memo
    )
}
