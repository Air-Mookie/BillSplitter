package com.hyeonsu.billsplitter.presentation.camera

/**
 * ============================================================
 * 카메라 ViewModel — 3중 AI 파이프라인 통합
 * ============================================================
 *
 * 카메라로 촬영하거나 갤러리에서 선택한 영수증 이미지를
 * 3중 AI 파이프라인으로 처리하는 ViewModel입니다.
 *
 * [3중 AI 파이프라인]
 * 1. OpenCV 이미지 전처리 → 원근 보정 + 이진화
 * 2. ML Kit OCR 텍스트 추출 → on-device 텍스트 인식
 * 3. Gemini LLM 파싱 보정 → 비정형 영수증 AI 보정
 *
 * [발표 포인트]
 * - SmartParseReceiptUseCase가 3가지 AI를 파이프라인으로 연결
 * - StateFlow로 UI 상태를 관리하여 Compose와 연동
 * - parsingMethod로 어떤 AI가 사용되었는지 UI에 표시 가능
 * ============================================================
 */

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hyeonsu.billsplitter.domain.model.Receipt
import com.hyeonsu.billsplitter.domain.usecase.ParsingMethod
import com.hyeonsu.billsplitter.domain.usecase.SmartParseReceiptUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 카메라 화면의 UI 상태.
 *
 * [기존 대비 추가된 필드]
 * - parsingMethod: 어떤 AI가 파싱에 사용되었는지 (REGEX / LLM / REGEX_FALLBACK)
 * - llmUsed: LLM API가 호출되었는지 여부
 *   → UI에서 "AI 보정 적용됨" 배지를 표시하는 데 사용
 *
 * @param capturedBitmap 촬영/선택된 이미지 비트맵
 * @param isProcessing   OCR 처리 중 여부 (로딩 인디케이터 표시)
 * @param receipt        OCR + 파싱 완료된 영수증 데이터
 * @param parsingMethod  사용된 파싱 방법 (null이면 아직 파싱 전)
 * @param llmUsed        LLM API 호출 여부
 * @param error          에러 메시지 (OCR 실패 시)
 */
data class CameraUiState(
    val capturedBitmap: Bitmap? = null,
    val isProcessing: Boolean = false,
    val receipt: Receipt? = null,
    val parsingMethod: ParsingMethod? = null,
    val llmUsed: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class CameraViewModel @Inject constructor(
    private val smartParseReceiptUseCase: SmartParseReceiptUseCase
) : ViewModel() {

    // ── UI 상태를 관리하는 StateFlow ──
    // MutableStateFlow는 ViewModel 내부에서만 수정 가능
    // 외부(UI)에서는 읽기 전용 StateFlow로 노출
    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    /**
     * 촬영 또는 갤러리에서 이미지를 가져왔을 때 호출됩니다.
     * 3중 AI 파이프라인(OpenCV → ML Kit → Gemini)으로 처리합니다.
     *
     * [처리 흐름]
     * 1. UI 상태 → 로딩 중
     * 2. SmartParseReceiptUseCase 호출 (3중 AI 파이프라인)
     *    a. OpenCV 이미지 전처리 (원근 보정 + 이진화)
     *    b. ML Kit OCR 텍스트 추출
     *    c. Regex 파싱 시도 → 실패 시 Gemini LLM 보정
     * 3. 결과 → UI 상태 업데이트 (파싱 방법 정보 포함)
     *
     * [발표 포인트]
     * "ViewModel은 SmartParseReceiptUseCase 하나만 호출하면 되고,
     *  3가지 AI 기술의 조합은 UseCase 내부에서 자동으로 처리됩니다.
     *  이것이 Clean Architecture의 관심사 분리(SoC)입니다."
     *
     * @param bitmap  촬영/선택된 이미지의 Bitmap
     * @param language OCR 인식 언어 ("ko", "ja", "en")
     */
    fun onImageCaptured(bitmap: Bitmap, language: String = "ko") {
        _uiState.value = _uiState.value.copy(
            capturedBitmap = bitmap,
            isProcessing = true,  // 로딩 시작
            error = null
        )

        // Coroutine으로 비동기 3중 AI 파이프라인 처리
        viewModelScope.launch {
            try {
                // SmartParseReceiptUseCase가 OpenCV → OCR → Regex/LLM 파이프라인 처리
                val result = smartParseReceiptUseCase(bitmap, language)

                _uiState.value = _uiState.value.copy(
                    isProcessing = false,           // 로딩 끝
                    receipt = result.receipt,        // 파싱된 영수증 데이터
                    parsingMethod = result.parsingMethod, // 사용된 AI 방법
                    llmUsed = result.llmUsed         // LLM 사용 여부
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isProcessing = false,
                    error = "영수증 인식에 실패했습니다: ${e.message}"
                )
            }
        }
    }

    /**
     * 에러 메시지를 사용자가 확인한 후 초기화합니다.
     */
    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}
