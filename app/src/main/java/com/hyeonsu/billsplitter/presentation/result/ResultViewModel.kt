package com.hyeonsu.billsplitter.presentation.result

/**
 * ============================================================
 * 💰 최종 결과 ViewModel — 가중 분배 계산 + 저장
 * ============================================================
 *
 * 이 ViewModel이 CalculateSplitUseCase를 호출하여
 * 최종 정산 금액을 계산하고, Room DB에 저장합니다.
 *
 * [발표 포인트]
 * - 이 화면이 "영수증 한 장이면 끝"의 최종 결과물
 * - 해외 모드에서는 팁 %, 카드 수수료를 사용자가 입력
 * - 계산 결과를 이미지로 렌더링하여 카카오톡 공유 가능
 * ============================================================
 */

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hyeonsu.billsplitter.domain.model.*
import com.hyeonsu.billsplitter.domain.repository.ReceiptRepository
import com.hyeonsu.billsplitter.domain.usecase.CalculateSplitUseCase
import com.hyeonsu.billsplitter.util.ImageShareHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 최종 결과 화면의 UI 상태.
 *
 * @param results         각 참가자별 정산 결과 리스트
 * @param tipPercent      적용된 팁 비율 (해외 모드)
 * @param cardFeePercent  적용된 해외카드 수수료율
 * @param isLoading       계산 중 여부
 * @param isSaved         Room DB 저장 완료 여부
 * @param shareImageUri   공유용 이미지 URI
 * @param error           에러 메시지
 */
data class ResultUiState(
    val results: List<SplitResult> = emptyList(),
    val receipt: Receipt? = null,
    val tipPercent: Double = 0.0,
    val cardFeePercent: Double = 0.0,
    val isLoading: Boolean = false,
    val isSaved: Boolean = false,
    val shareImageUri: Uri? = null,
    val error: String? = null
)

@HiltViewModel
class ResultViewModel @Inject constructor(
    private val calculateSplitUseCase: CalculateSplitUseCase,
    private val receiptRepository: ReceiptRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ResultUiState())
    val uiState: StateFlow<ResultUiState> = _uiState.asStateFlow()

    // 계산에 필요한 데이터를 임시 보관
    private var currentReceipt: Receipt? = null
    private var currentParticipants: List<Participant> = emptyList()
    private var currentMenuItems: List<MenuItem> = emptyList()

    /**
     * 이전 화면에서 전달받은 데이터로 초기화하고 계산을 시작합니다.
     *
     * @param receipt      영수증 데이터
     * @param participants 참가자 리스트
     * @param menuItems    배정 완료된 메뉴 아이템 리스트
     */
    fun initialize(
        receipt: Receipt,
        participants: List<Participant>,
        menuItems: List<MenuItem>
    ) {
        currentReceipt = receipt
        currentParticipants = participants
        currentMenuItems = menuItems
        _uiState.value = _uiState.value.copy(receipt = receipt)

        // 국내 모드(KRW)면 바로 계산, 해외 모드면 팁/수수료 입력 대기
        if (receipt.currency == Currency.KRW) {
            calculate()
        }
    }

    /**
     * 팁 비율을 설정합니다 (해외 모드).
     * 15%, 18%, 20%, 커스텀 중 선택.
     *
     * @param percent 팁 비율 (0~100)
     */
    fun setTipPercent(percent: Double) {
        _uiState.value = _uiState.value.copy(tipPercent = percent)
    }

    /**
     * 해외카드 수수료율을 설정합니다.
     * Visa/Master 1.0% + 국제브랜드 0.2% = 1.2% 기본.
     *
     * @param percent 수수료율 (0~10)
     */
    fun setCardFeePercent(percent: Double) {
        _uiState.value = _uiState.value.copy(cardFeePercent = percent)
    }

    /**
     * 가중 분배 계산을 실행합니다.
     *
     * [핵심 공식 — 이 앱의 심장]
     *   개인세금 = 전체세금 × (내 소계 / 전체 소계)
     *   개인팁   = 전체팁   × (내 소계 / 전체 소계)
     *   개인할인 = 전체할인 × (내 소계 / 전체 소계)  ← 차감
     *
     * CalculateSplitUseCase가 이 모든 계산을 수행합니다.
     */
    fun calculate() {
        val receipt = currentReceipt ?: return
        val state = _uiState.value

        _uiState.value = state.copy(isLoading = true, error = null)

        viewModelScope.launch {
            try {
                val results = calculateSplitUseCase(
                    receipt = receipt,
                    participants = currentParticipants,
                    menuItems = currentMenuItems,
                    tipPercent = state.tipPercent,
                    cardFeePercent = state.cardFeePercent
                )

                _uiState.value = _uiState.value.copy(
                    results = results,
                    isLoading = false
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = "계산 중 오류가 발생했습니다: ${e.message}"
                )
            }
        }
    }

    /**
     * 정산 결과를 Room DB에 저장합니다 (히스토리 기능).
     */
    fun saveToHistory() {
        val receipt = currentReceipt ?: return

        viewModelScope.launch {
            try {
                receiptRepository.insertReceipt(receipt)
                _uiState.value = _uiState.value.copy(isSaved = true)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "저장 실패: ${e.message}"
                )
            }
        }
    }

    /**
     * 정산 결과를 이미지로 렌더링하여 공유 준비합니다.
     * Canvas API로 카드 형태 이미지 생성 → FileProvider URI 반환.
     *
     * @param context 이미지 저장을 위한 Context
     */
    fun prepareShareImage(context: Context) {
        val results = _uiState.value.results
        if (results.isEmpty()) return

        viewModelScope.launch {
            val uri = ImageShareHelper.createShareImage(
                context = context,
                results = results,
                title = "정산 결과"
            )
            _uiState.value = _uiState.value.copy(shareImageUri = uri)
        }
    }

    /**
     * 이미지를 카카오톡 등으로 공유합니다.
     */
    fun shareResult(context: Context) {
        _uiState.value.shareImageUri?.let { uri ->
            ImageShareHelper.shareImage(context, uri)
        }
    }
}
