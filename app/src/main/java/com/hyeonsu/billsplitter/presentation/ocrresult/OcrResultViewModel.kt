package com.hyeonsu.billsplitter.presentation.ocrresult

/**
 * ============================================================
 * 🔍 OCR 결과 ViewModel — 인식 결과 확인 & 수동 보정
 * ============================================================
 *
 * OCR로 인식된 메뉴/가격 리스트를 관리하고,
 * 사용자의 수동 보정(메뉴명 수정, 가격 수정, 항목 추가/삭제)을
 * 처리하는 ViewModel입니다.
 *
 * [발표 포인트]
 * - OCR은 100% 정확하지 않으므로 수동 보정 UI가 필수
 * - 이것이 Tier 1 기능인 "OCR 수동 보정 UI"의 핵심 로직
 * ============================================================
 */

import androidx.lifecycle.ViewModel
import com.hyeonsu.billsplitter.domain.model.Currency
import com.hyeonsu.billsplitter.domain.model.MenuItem
import com.hyeonsu.billsplitter.domain.model.Receipt
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import javax.inject.Inject

/**
 * OCR 결과 화면의 UI 상태.
 *
 * @param menuItems       인식된 메뉴 아이템 리스트 (수정 가능)
 * @param detectedTax     감지된 세금 금액
 * @param detectedDiscount 감지된 할인 금액
 * @param detectedTotal   감지된 합계 금액
 * @param currency        감지된 통화 (수동 변경 가능)
 * @param totalMismatch   파싱 합계 vs 영수증 합계 불일치 여부
 */
data class OcrResultUiState(
    val menuItems: List<MenuItem> = emptyList(),
    val detectedTax: Double = 0.0,
    val detectedDiscount: Double = 0.0,
    val detectedTotal: Double = 0.0,
    val currency: Currency = Currency.KRW,
    val totalMismatch: Boolean = false,
    val editingItemId: String? = null  // 현재 수정 중인 항목 ID
)

@HiltViewModel
class OcrResultViewModel @Inject constructor() : ViewModel() {

    private val _uiState = MutableStateFlow(OcrResultUiState())
    val uiState: StateFlow<OcrResultUiState> = _uiState.asStateFlow()

    /**
     * OCR 파싱 결과를 초기 로드합니다.
     * CameraViewModel에서 전달받은 Receipt 데이터로 상태를 초기화합니다.
     *
     * @param receipt OCR + 파싱이 완료된 영수증 데이터
     */
    fun loadReceipt(receipt: Receipt) {
        val menuSubtotal = receipt.menuItems.sumOf { it.price * it.quantity }

        // 파싱된 메뉴 합계와 영수증 Total 비교 → 5% 이상 차이면 경고
        val mismatch = receipt.totalAmount > 0 &&
            kotlin.math.abs(menuSubtotal - receipt.totalAmount) / receipt.totalAmount > 0.05

        _uiState.value = OcrResultUiState(
            menuItems = receipt.menuItems,
            detectedTax = receipt.taxAmount,
            detectedDiscount = receipt.discountAmount,
            detectedTotal = receipt.totalAmount,
            currency = receipt.currency,
            totalMismatch = mismatch
        )
    }

    /**
     * 메뉴 항목의 이름을 수정합니다.
     * OCR이 "치즈버거"를 "치즈버기"로 잘못 인식했을 때 사용자가 직접 수정.
     *
     * @param itemId  수정할 메뉴 아이템 ID
     * @param newName 수정된 메뉴명
     */
    fun updateMenuName(itemId: String, newName: String) {
        _uiState.value = _uiState.value.copy(
            menuItems = _uiState.value.menuItems.map { item ->
                if (item.id == itemId) item.copy(name = newName) else item
            }
        )
    }

    /**
     * 메뉴 항목의 가격을 수정합니다.
     * OCR이 "12,900"을 "12,000"으로 잘못 인식했을 때 사용자가 직접 수정.
     *
     * @param itemId   수정할 메뉴 아이템 ID
     * @param newPrice 수정된 가격
     */
    fun updateMenuPrice(itemId: String, newPrice: Double) {
        _uiState.value = _uiState.value.copy(
            menuItems = _uiState.value.menuItems.map { item ->
                if (item.id == itemId) item.copy(price = newPrice) else item
            }
        )
        // 가격 변경 후 합계 불일치 재검사
        recheckTotalMismatch()
    }

    /**
     * 새 메뉴 항목을 수동으로 추가합니다.
     * OCR이 특정 줄을 아예 인식하지 못했을 때 사용.
     *
     * @param name  메뉴명
     * @param price 가격
     */
    fun addMenuItem(name: String, price: Double) {
        val newItem = MenuItem(
            id = UUID.randomUUID().toString(),
            name = name,
            price = price
        )
        _uiState.value = _uiState.value.copy(
            menuItems = _uiState.value.menuItems + newItem
        )
        recheckTotalMismatch()
    }

    /**
     * 메뉴 항목을 삭제합니다.
     * OCR이 광고 문구 등을 메뉴로 잘못 인식했을 때 사용.
     *
     * @param itemId 삭제할 메뉴 아이템 ID
     */
    fun removeMenuItem(itemId: String) {
        _uiState.value = _uiState.value.copy(
            menuItems = _uiState.value.menuItems.filter { it.id != itemId }
        )
        recheckTotalMismatch()
    }

    /**
     * 통화를 수동으로 변경합니다.
     * OCR 자동 감지가 틀렸을 때 사용자가 직접 선택.
     *
     * @param currency 변경할 통화
     */
    fun setCurrency(currency: Currency) {
        _uiState.value = _uiState.value.copy(currency = currency)
    }

    /**
     * 세금 금액을 수동으로 수정합니다.
     */
    fun updateTax(tax: Double) {
        _uiState.value = _uiState.value.copy(detectedTax = tax)
    }

    /**
     * 할인 금액을 수동으로 수정합니다.
     */
    fun updateDiscount(discount: Double) {
        _uiState.value = _uiState.value.copy(detectedDiscount = discount)
    }

    /**
     * 수정이 완료된 최종 Receipt를 생성합니다.
     * "정산 시작" 버튼을 누르면 이 함수가 호출됩니다.
     */
    fun buildFinalReceipt(): Receipt {
        val state = _uiState.value
        val subtotal = state.menuItems.sumOf { it.price * it.quantity }
        return Receipt(
            menuItems = state.menuItems,
            subtotal = subtotal,
            taxAmount = state.detectedTax,
            discountAmount = state.detectedDiscount,
            totalAmount = state.detectedTotal,
            currency = state.currency,
            rawOcrLines = emptyList()  // 이 시점에서는 원본 불필요
        )
    }

    // ── 내부 헬퍼: 합계 불일치 재검사 ──
    private fun recheckTotalMismatch() {
        val state = _uiState.value
        val menuSubtotal = state.menuItems.sumOf { it.price * it.quantity }
        val mismatch = state.detectedTotal > 0 &&
            kotlin.math.abs(menuSubtotal - state.detectedTotal) / state.detectedTotal > 0.05
        _uiState.value = state.copy(totalMismatch = mismatch)
    }
}
