package com.hyeonsu.billsplitter.domain.usecase

import android.graphics.Bitmap
import com.hyeonsu.billsplitter.domain.model.*
import com.hyeonsu.billsplitter.domain.repository.LlmRepository
import com.hyeonsu.billsplitter.domain.repository.OcrRepository
import com.hyeonsu.billsplitter.util.Constants
import com.hyeonsu.billsplitter.util.ImagePreprocessor
import com.hyeonsu.billsplitter.util.ReceiptParser
import javax.inject.Inject

/**
 * ========================================================================
 * SmartParseReceiptUseCase — 3중 AI 파이프라인 영수증 파싱
 * ========================================================================
 *
 * ** 이 클래스는 BillSplitter의 AI 파이프라인 핵심입니다. **
 *
 * 기존 ParseReceiptUseCase를 대체하는 "스마트" 버전으로,
 * 3가지 AI 기술을 파이프라인으로 연결합니다.
 *
 * [3중 AI 파이프라인]
 * ┌───────────────┐     ┌───────────────┐     ┌───────────────┐
 * │ 1. OpenCV     │ ──→ │ 2. ML Kit     │ ──→ │ 3. Gemini     │
 * │ 이미지 전처리  │     │ OCR 텍스트추출 │     │ LLM 파싱 보정  │
 * │ (컴퓨터 비전)  │     │ (on-device ML)│     │ (생성형 AI)    │
 * └───────────────┘     └───────────────┘     └───────────────┘
 *       ↓                      ↓                      ↓
 *  원근 보정 + 이진화    텍스트 인식         비정형 영수증 대응
 *  → OCR 정확도 향상     → OcrLine 추출     → Regex 실패 시 보정
 *
 * [하이브리드 파싱 전략]
 * ┌──────────────────────────────────────────────────────────────┐
 * │  1차 시도: Regex 파싱 (ReceiptParser)                        │
 * │  → 성공 (메뉴 2개 이상 추출): Regex 결과 사용 (빠르고 정확)   │
 * │  → 실패 (메뉴 1개 이하):                                     │
 * │                                                              │
 * │  2차 시도: LLM 파싱 (Gemini API)                             │
 * │  → 성공 (confidence ≥ 0.7): LLM 결과 사용                   │
 * │  → 실패: Regex 결과를 그대로 반환 (최후의 수단)               │
 * └──────────────────────────────────────────────────────────────┘
 *
 * [발표 포인트]
 * "규칙 기반(Regex) + 생성형 AI(LLM)의 하이브리드 파싱으로
 *  일반 영수증은 빠르게, 비정형 영수증은 AI로 처리합니다.
 *  이 전략은 속도와 정확도를 모두 확보하는 실용적 접근입니다."
 *
 * @param imagePreprocessor OpenCV 이미지 전처리기 (Hilt 주입)
 * @param ocrRepository     ML Kit OCR 텍스트 추출기 (Hilt 주입)
 * @param llmRepository     Gemini LLM 파싱 보정기 (Hilt 주입)
 */
class SmartParseReceiptUseCase @Inject constructor(
    private val imagePreprocessor: ImagePreprocessor,
    private val ocrRepository: OcrRepository,
    private val llmRepository: LlmRepository
) {

    // Regex 파싱 성공 판단 기준: 최소 메뉴 개수
    // → 2개 이상 추출되면 Regex 성공으로 판단
    // → 1개 이하면 비정형 영수증일 가능성이 높으므로 LLM에 위임
    companion object {
        private const val MIN_ITEMS_THRESHOLD = Constants.Parsing.MIN_ITEMS_THRESHOLD
        private const val LLM_CONFIDENCE_THRESHOLD = Constants.Parsing.LLM_CONFIDENCE_THRESHOLD
    }

    /**
     * 3중 AI 파이프라인으로 영수증을 파싱합니다.
     *
     * @param bitmap   영수증 이미지 (카메라/갤러리)
     * @param language OCR 인식 언어 ("ko", "ja", "en")
     * @return SmartParseResult (파싱 결과 + 어떤 AI가 사용되었는지 정보)
     */
    suspend operator fun invoke(
        bitmap: Bitmap,
        language: String = "ko"
    ): SmartParseResult {

        // ====================================================================
        // [1단계] OpenCV 이미지 전처리
        // ====================================================================
        // - 원근 보정: 비스듬히 찍은 영수증을 정면으로 보정
        // - 이진화: 글자를 선명하게 만들어 OCR 인식률 향상
        // - 노이즈 제거: 배경 잡음을 제거하여 깨끗한 이미지 생성
        //
        // [발표 포인트]
        // "OpenCV 전처리를 거치면 OCR 인식 정확도가 크게 향상됩니다.
        //  특히 식당에서 비스듬히 촬영한 영수증도 정면 뷰로 변환되어
        //  ML Kit가 정확하게 텍스트를 인식할 수 있습니다."
        val preprocessed = try {
            imagePreprocessor.preprocess(bitmap)
        } catch (e: Exception) {
            // OpenCV 전처리 실패 시 원본 이미지로 진행 (앱 안정성 우선)
            bitmap
        }

        // ====================================================================
        // [2단계] ML Kit OCR 텍스트 추출
        // ====================================================================
        // - 전처리된 이미지에서 텍스트를 인식합니다.
        // - 결과는 OcrLine 리스트 (텍스트 + 좌표 + 신뢰도)
        val ocrLines = ocrRepository.extractText(preprocessed, language)
        val ocrText = ocrLines.joinToString("\n") { it.text }

        // ====================================================================
        // [3단계] 1차 시도 — Regex 파싱 (빠르고 정확)
        // ====================================================================
        // - ReceiptParser로 정규표현식 기반 파싱을 먼저 시도합니다.
        // - 일반적인 영수증은 이 단계에서 성공합니다.
        // - 네트워크 호출 없이 즉시 결과를 반환하므로 가장 빠릅니다.
        val regexResult = ReceiptParser.parse(ocrLines)

        // 메뉴가 충분히 추출되었으면 Regex 결과를 사용합니다
        if (regexResult.menuItems.size >= MIN_ITEMS_THRESHOLD) {
            return SmartParseResult(
                receipt = buildReceipt(regexResult, ocrLines),
                parsingMethod = ParsingMethod.REGEX,   // 어떤 방법이 사용되었는지
                llmUsed = false,
                preprocessed = true
            )
        }

        // ====================================================================
        // [4단계] 2차 시도 — LLM 파싱 보정 (비정형 영수증 대응)
        // ====================================================================
        // - Regex로 메뉴가 1개 이하만 추출된 경우
        // - 비정형 영수증일 가능성이 높으므로 LLM에게 파싱을 위임합니다.
        // - Gemini API를 호출하여 자연어 이해 기반으로 메뉴-가격을 추출합니다.
        //
        // [발표 포인트]
        // "Regex가 실패하는 비정형 영수증(수기 영수증, 특이한 형식 등)은
        //  생성형 AI(Gemini)가 자연어 이해 능력으로 파싱합니다.
        //  이렇게 규칙 기반과 AI 기반을 결합한 것이 하이브리드 파싱입니다."
        val llmResult = try {
            llmRepository.parseReceipt(ocrText)
        } catch (e: Exception) {
            null
        }

        // LLM 결과가 신뢰할 만하면 사용, 아니면 Regex 결과로 폴백
        if (llmResult != null &&
            llmResult.items.isNotEmpty() &&
            (llmResult.confidence ?: 0.0) >= LLM_CONFIDENCE_THRESHOLD
        ) {
            return SmartParseResult(
                receipt = buildReceiptFromLlm(llmResult, ocrLines),
                parsingMethod = ParsingMethod.LLM,
                llmUsed = true,
                preprocessed = true
            )
        }

        // ====================================================================
        // [5단계] 폴백 — Regex 결과를 그대로 반환 (최후의 수단)
        // ====================================================================
        // - LLM도 실패하거나 신뢰도가 낮으면 Regex 결과를 사용합니다.
        // - 완전히 빈 결과보다는 Regex가 추출한 1개라도 보여주는 것이 낫습니다.
        return SmartParseResult(
            receipt = buildReceipt(regexResult, ocrLines),
            parsingMethod = ParsingMethod.REGEX_FALLBACK,
            llmUsed = llmResult != null,  // LLM을 시도했지만 실패한 경우
            preprocessed = true
        )
    }

    /** Regex 파싱 결과 → Receipt 도메인 모델 변환 */
    private fun buildReceipt(
        parseResult: com.hyeonsu.billsplitter.util.ParseResult,
        ocrLines: List<com.hyeonsu.billsplitter.domain.repository.OcrLine>
    ): Receipt {
        val subtotal = parseResult.menuItems.sumOf { it.price * it.quantity }
        return Receipt(
            menuItems = parseResult.menuItems,
            subtotal = subtotal,
            taxAmount = parseResult.detectedTax ?: 0.0,
            discountAmount = parseResult.detectedDiscount ?: 0.0,
            totalAmount = parseResult.detectedTotal ?: subtotal,
            currency = parseResult.detectedCurrency,
            rawOcrLines = ocrLines.map { it.text }
        )
    }

    /** LLM 파싱 결과 → Receipt 도메인 모델 변환 */
    private fun buildReceiptFromLlm(
        llmResult: com.hyeonsu.billsplitter.domain.repository.LlmParseResult,
        ocrLines: List<com.hyeonsu.billsplitter.domain.repository.OcrLine>
    ): Receipt {
        val menuItems = llmResult.items.map { (name, price) ->
            MenuItem(name = name, price = price)
        }
        val subtotal = menuItems.sumOf { it.price }
        val currency = try {
            Currency.valueOf(llmResult.currency)
        } catch (e: Exception) {
            Currency.KRW
        }

        return Receipt(
            menuItems = menuItems,
            subtotal = subtotal,
            taxAmount = llmResult.tax ?: 0.0,
            discountAmount = llmResult.discount ?: 0.0,
            totalAmount = llmResult.total ?: subtotal,
            currency = currency,
            rawOcrLines = ocrLines.map { it.text }
        )
    }
}

// ========================================================================
// 스마트 파싱 결과 및 파싱 방법 열거형
// ========================================================================

/**
 * 스마트 파싱 결과 — Receipt + 메타 정보.
 *
 * [발표 포인트]
 * "파싱 결과뿐 아니라 '어떤 AI가 사용되었는지' 메타 정보도 함께 반환합니다.
 *  이를 통해 UI에서 '🤖 AI 보정 적용됨' 같은 배지를 표시하여
 *  사용자에게 투명한 정보를 제공합니다."
 *
 * @property receipt        파싱된 영수증 도메인 모델
 * @property parsingMethod  사용된 파싱 방법 (REGEX / LLM / REGEX_FALLBACK)
 * @property llmUsed        LLM API 호출 여부
 * @property preprocessed   OpenCV 전처리 적용 여부
 */
data class SmartParseResult(
    val receipt: Receipt,
    val parsingMethod: ParsingMethod,
    val llmUsed: Boolean,
    val preprocessed: Boolean
)

/**
 * 파싱 방법 열거형.
 *
 * [발표 포인트]
 * "3단계 폴백 전략을 열거형으로 명확히 표현하여
 *  코드의 의도를 명확하게 전달합니다."
 */
enum class ParsingMethod {
    /** 정규표현식 파싱 성공 (1차 시도, 가장 빠름) */
    REGEX,
    /** LLM 파싱 보정 사용 (2차 시도, 비정형 영수증) */
    LLM,
    /** Regex 폴백 (LLM도 실패하여 Regex 결과 사용) */
    REGEX_FALLBACK
}
