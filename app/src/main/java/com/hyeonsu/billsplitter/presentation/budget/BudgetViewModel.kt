package com.hyeonsu.billsplitter.presentation.budget

/**
 * ========================================================================
 * BudgetViewModel — 가계부 화면의 비즈니스 로직 담당
 * ========================================================================
 *
 * [발표 포인트]
 * MVVM 아키텍처에서 ViewModel은 UI 상태를 관리합니다.
 * 이 ViewModel은 월별 지출 데이터를 Flow로 수집하여
 * 카테고리별 합계, 최근 지출 내역, 월 총액을 관리합니다.
 *
 * [핵심 기능]
 * 1) 월 선택 (이전/다음 월 이동)
 * 2) 카테고리별 지출 합계 → 파이차트 데이터
 * 3) 해당 월 지출 내역 리스트
 * 4) 월 총 지출액 표시
 *
 * StateFlow를 사용하여 Compose UI가 상태 변경을 자동 감지합니다.
 * ========================================================================
 */

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hyeonsu.billsplitter.domain.model.ExpenseCategory
import com.hyeonsu.billsplitter.domain.repository.CategoryTotal
import com.hyeonsu.billsplitter.domain.repository.ExpenseRecord
import com.hyeonsu.billsplitter.domain.repository.ExpenseRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import javax.inject.Inject

/**
 * 가계부 화면의 UI 상태를 담는 데이터 클래스.
 *
 * @property yearMonth        현재 선택된 월 (예: "2026-04")
 * @property displayMonth     화면에 표시할 월 (예: "2026년 4월")
 * @property monthlyTotal     해당 월 총 지출액
 * @property categorySummary  카테고리별 지출 합계 (파이차트용)
 * @property expenses         해당 월 지출 내역 리스트
 * @property isLoading        데이터 로딩 중 여부
 */
data class BudgetUiState(
    val yearMonth: String = "",
    val displayMonth: String = "",
    val monthlyTotal: Double = 0.0,
    val categorySummary: List<CategoryTotal> = emptyList(),
    val expenses: List<ExpenseRecord> = emptyList(),
    val isLoading: Boolean = true
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class BudgetViewModel @Inject constructor(
    private val expenseRepository: ExpenseRepository
) : ViewModel() {

    // ── 현재 선택된 월 (이전/다음 월 이동 시 변경) ──
    private val _currentYearMonth = MutableStateFlow(YearMonth.now())

    // ── UI 상태 ──
    private val _uiState = MutableStateFlow(BudgetUiState())
    val uiState: StateFlow<BudgetUiState> = _uiState.asStateFlow()

    private val yearMonthFormatter = DateTimeFormatter.ofPattern("yyyy-MM")

    init {
        // 월이 변경될 때마다 해당 월의 데이터를 자동 로딩
        // flatMapLatest: 새 월이 선택되면 이전 Flow 구독을 취소하고 새로 구독
        viewModelScope.launch {
            _currentYearMonth.collectLatest { ym ->
                val ymString = ym.format(yearMonthFormatter)
                val displayMonth = "${ym.year}년 ${ym.monthValue}월"

                // 로딩 상태 표시
                _uiState.update { it.copy(
                    yearMonth = ymString,
                    displayMonth = displayMonth,
                    isLoading = true
                )}

                // 3개의 Flow를 combine하여 하나의 UI 상태로 합침
                // 어느 하나라도 변경되면 UI가 자동 업데이트됨
                combine(
                    expenseRepository.getMonthlyTotal(ymString),
                    expenseRepository.getCategorySummary(ymString),
                    expenseRepository.getByMonth(ymString)
                ) { total, summary, expenses ->
                    BudgetUiState(
                        yearMonth = ymString,
                        displayMonth = displayMonth,
                        monthlyTotal = total,
                        categorySummary = summary,
                        expenses = expenses,
                        isLoading = false
                    )
                }.collect { state ->
                    _uiState.value = state
                }
            }
        }
    }

    // ── 월 이동 ──

    /** 이전 월로 이동 */
    fun goToPreviousMonth() {
        _currentYearMonth.update { it.minusMonths(1) }
    }

    /** 다음 월로 이동 */
    fun goToNextMonth() {
        _currentYearMonth.update { it.plusMonths(1) }
    }

    /** 지출 기록 삭제 */
    fun deleteExpense(id: Long) {
        viewModelScope.launch {
            expenseRepository.delete(id)
        }
    }
}
