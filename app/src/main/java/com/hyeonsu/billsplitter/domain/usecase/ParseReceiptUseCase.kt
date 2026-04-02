package com.hyeonsu.billsplitter.domain.usecase

import com.hyeonsu.billsplitter.domain.model.MenuItem
import com.hyeonsu.billsplitter.domain.model.Receipt
import com.hyeonsu.billsplitter.domain.model.Currency
import com.hyeonsu.billsplitter.domain.repository.OcrRepository
import com.hyeonsu.billsplitter.util.ReceiptParser
import javax.inject.Inject

/**
 * ========================================================================
 * ParseReceiptUseCase - 영수증 이미지 → 구조화된 데이터 변환 유스케이스
 * ========================================================================
 *
 * 카메라로 촬영한 영수증 이미지를 도메인 모델(Receipt)로 변환하는
 * 전체 파이프라인을 오케스트레이션(조율)하는 유스케이스입니다.
 *
 * [파이프라인 흐름도]
 * ┌─────────────┐     ┌───────────────┐     ┌─────────────────┐     ┌──────────┐
 * │ Bitmap 이미지 │ ──→ │ OCR (ML Kit)  │ ──→ │ 정규표현식 파싱   │ ──→ │ Receipt  │
 * │ (카메라 촬영) │     │ 텍스트 추출    │     │ (ReceiptParser) │     │ 도메인 모델│
 * └─────────────┘     └───────────────┘     └─────────────────┘     └──────────┘
 *
 * [각 단계 설명]
 * 1단계 - OCR 텍스트 추출: ML Kit Text Recognition으로 이미지에서 텍스트를 인식
 * 2단계 - 정규표현식 파싱: 인식된 텍스트에서 메뉴명, 가격, 소계, 세금 등을 추출
 * 3단계 - 도메인 모델 변환: 파싱 결과를 Receipt 객체로 구조화
 *
 * [Clean Architecture에서의 위치]
 * - UseCase는 "하나의 비즈니스 로직"을 캡슐화합니다.
 * - ViewModel은 이 UseCase만 호출하면 되고, 내부 구현을 알 필요가 없습니다.
 * - Repository(OcrRepository)와 유틸리티(ReceiptParser)를 조합하여 작업을 수행합니다.
 *
 * [발표 포인트]
 * "ParseReceiptUseCase는 OCR → 파싱 → 모델 변환의 3단계 파이프라인을
 *  하나의 invoke() 함수로 캡슐화합니다.
 *  ViewModel은 bitmap만 넘기면 완성된 Receipt 객체를 받을 수 있어
 *  관심사 분리(Separation of Concerns)가 잘 이루어져 있습니다."
 *
 * @param ocrRepository OCR 텍스트 추출을 담당하는 Repository (Hilt로 주입)
 */
class ParseReceiptUseCase @Inject constructor(
    private val ocrRepository: OcrRepository
) {

    /**
     * 영수증 이미지를 Receipt 도메인 모델로 변환합니다.
     *
     * operator fun invoke()를 사용하여 UseCase를 함수처럼 호출할 수 있습니다.
     * 예: val receipt = parseReceiptUseCase(bitmap, "ko")
     *
     * @param bitmap 영수증 이미지 비트맵 (카메라 또는 갤러리에서 획득)
     * @param language OCR 인식 언어 (기본값: "ko")
     * @return 구조화된 Receipt 도메인 모델
     */
    suspend operator fun invoke(bitmap: android.graphics.Bitmap, language: String = "ko"): Receipt {

        // ====================================================================
        // [1단계] OCR로 텍스트 추출
        // ====================================================================
        // - ML Kit Text Recognition API를 호출하여 이미지에서 텍스트를 인식합니다.
        // - 결과는 OcrLine 리스트로 반환됩니다 (텍스트 + 위치 + 신뢰도).
        // - 영수증 상단부터 하단까지 순서대로 라인이 정렬됩니다.
        val ocrLines = ocrRepository.extractText(bitmap, language)

        // ====================================================================
        // [2단계] 정규표현식 파싱 엔진으로 구조화
        // ====================================================================
        // - ReceiptParser는 OCR 텍스트에서 의미 있는 데이터를 추출하는 유틸리티입니다.
        // - 정규표현식 패턴을 사용하여 메뉴명, 가격, 소계, 세금, 할인 등을 파싱합니다.
        // - 국내/해외 영수증 형식을 모두 지원하는 다중 패턴 매칭을 수행합니다.
        //
        // [파싱 예시]
        // "치즈버거    12,900원" → MenuItem(name="치즈버거", price=12900.0)
        // "Cheeseburger  $12.99" → MenuItem(name="Cheeseburger", price=12.99)
        // "소계: 45,800원"       → detectedTotal = 45800.0
        // "부가세: 4,580원"      → detectedTax = 4580.0
        val parseResult = ReceiptParser.parse(ocrLines)

        // ====================================================================
        // [3단계] Receipt 도메인 모델로 변환
        // ====================================================================
        // - 파싱 결과를 최종 Receipt 객체로 조합합니다.
        // - 소계(subtotal)는 각 메뉴 아이템의 (가격 * 수량)을 합산하여 직접 계산합니다.
        // - 세금, 할인, 총액은 파싱에서 감지된 값을 사용하되,
        //   감지되지 않았으면 기본값(0.0)을 사용합니다.
        // - rawOcrLines에 원본 텍스트를 보존하여 디버깅과 사용자 확인에 활용합니다.
        val subtotal = parseResult.menuItems.sumOf { it.price * it.quantity }

        return Receipt(
            menuItems = parseResult.menuItems,        // 파싱된 메뉴 아이템 리스트
            subtotal = subtotal,                       // 직접 계산한 소계
            taxAmount = parseResult.detectedTax ?: 0.0,       // 감지된 세금 (없으면 0)
            discountAmount = parseResult.detectedDiscount ?: 0.0, // 감지된 할인 (없으면 0)
            totalAmount = parseResult.detectedTotal ?: subtotal,  // 감지된 총액 (없으면 소계)
            currency = parseResult.detectedCurrency,   // 감지된 통화 (₩, $, ¥, EUR)
            rawOcrLines = ocrLines.map { it.text }     // OCR 원본 텍스트 보존
        )
    }
}
