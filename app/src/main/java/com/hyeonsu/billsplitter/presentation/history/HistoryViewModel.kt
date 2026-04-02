package com.hyeonsu.billsplitter.presentation.history

/**
 * ============================================================
 * 📋 정산 히스토리 ViewModel — 과거 기록 조회/삭제
 * ============================================================
 *
 * Room DB에 저장된 과거 정산 기록을 Flow로 관찰하여
 * 실시간으로 리스트를 업데이트합니다.
 *
 * [Tier 1 기능] 영수증 히스토리
 * - "지난달 도쿄에서 얼마 썼지?" 같은 질문에 답할 수 있는 기능
 * - Room + Flow로 반응형 데이터 관찰
 *
 * [발표 포인트]
 * - StateFlow vs SharedFlow: StateFlow는 항상 최신 값을 가지므로
 *   화면 재진입 시에도 즉시 데이터를 표시할 수 있습니다.
 * ============================================================
 */

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hyeonsu.billsplitter.domain.model.Receipt
import com.hyeonsu.billsplitter.domain.repository.ReceiptRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 히스토리 화면의 UI 상태.
 */
data class HistoryUiState(
    val receipts: List<Receipt> = emptyList(),
    val isLoading: Boolean = true,
    val isEmpty: Boolean = false
)

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val receiptRepository: ReceiptRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    init {
        // ViewModel 생성 시 자동으로 히스토리 로드 시작
        // Flow는 Room DB의 변경을 자동으로 감지하여 업데이트
        loadHistory()
    }

    /**
     * Room DB에서 모든 정산 기록을 Flow로 수집합니다.
     * 새로운 정산이 저장되면 자동으로 리스트가 갱신됩니다.
     */
    private fun loadHistory() {
        viewModelScope.launch {
            receiptRepository.getAllReceipts().collectLatest { receipts ->
                _uiState.value = HistoryUiState(
                    receipts = receipts,
                    isLoading = false,
                    isEmpty = receipts.isEmpty()
                )
            }
        }
    }

    /**
     * 특정 정산 기록을 삭제합니다.
     *
     * @param receiptId 삭제할 정산 기록 ID
     */
    fun deleteReceipt(receiptId: String) {
        viewModelScope.launch {
            receiptRepository.deleteReceipt(receiptId)
            // Flow가 자동으로 갱신하므로 별도 상태 업데이트 불필요
        }
    }
}
