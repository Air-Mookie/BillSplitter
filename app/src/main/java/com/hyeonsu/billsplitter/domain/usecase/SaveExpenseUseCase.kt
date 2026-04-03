package com.hyeonsu.billsplitter.domain.usecase

import com.hyeonsu.billsplitter.domain.model.MenuItem
import com.hyeonsu.billsplitter.domain.model.Receipt
import com.hyeonsu.billsplitter.domain.repository.ExpenseRecord
import com.hyeonsu.billsplitter.domain.repository.ExpenseRepository
import com.hyeonsu.billsplitter.util.AutoCategorizer
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject

/**
 * ========================================================================
 * SaveExpenseUseCase — 정산 완료 → 가계부 자동 저장
 * ========================================================================
 *
 * [발표 포인트]
 * 정산이 완료되면 영수증의 개별 메뉴 항목을 자동으로 가계부에 저장합니다.
 * AutoCategorizer가 품목명을 분석하여 카테고리를 자동 분류합니다.
 *
 * [파이프라인]
 * 정산 완료 → Receipt의 menuItems 추출 → 품목별 카테고리 자동 분류
 *           → ExpenseRecord 생성 → Room DB 일괄 저장
 *
 * [차별화]
 * "정산과 가계부를 하나의 앱으로 통합하여,
 *  정산하면 자동으로 지출이 기록되고 카테고리가 분류됩니다.
 *  사용자가 별도로 가계부에 입력할 필요가 없습니다."
 */
class SaveExpenseUseCase @Inject constructor(
    private val expenseRepository: ExpenseRepository,
    private val autoCategorizer: AutoCategorizer
) {

    /**
     * 영수증의 메뉴 항목들을 가계부에 자동 저장합니다.
     *
     * @param receipt    파싱된 영수증 데이터
     * @param receiptId  저장된 영수증의 DB ID (히스토리 연결용, nullable)
     * @param date       지출 날짜 (기본값: 오늘)
     */
    suspend operator fun invoke(
        receipt: Receipt,
        receiptId: Long? = null,
        date: LocalDate = LocalDate.now()
    ) {
        val dateStr = date.format(DateTimeFormatter.ISO_LOCAL_DATE)    // "2026-04-03"
        val yearMonth = date.format(DateTimeFormatter.ofPattern("yyyy-MM")) // "2026-04"

        // 각 메뉴 항목 → 카테고리 자동 분류 → ExpenseRecord 생성
        val expenses = receipt.menuItems.map { item ->
            val category = autoCategorizer.categorize(item.name)

            ExpenseRecord(
                itemName = item.name,
                price = item.price * item.quantity,  // 수량 반영
                category = category,
                date = dateStr,
                yearMonth = yearMonth,
                receiptId = receiptId
            )
        }

        // Room DB에 일괄 저장
        if (expenses.isNotEmpty()) {
            expenseRepository.saveAll(expenses)
        }
    }
}
