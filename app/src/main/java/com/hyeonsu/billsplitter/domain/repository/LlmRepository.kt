package com.hyeonsu.billsplitter.domain.repository

/**
 * ========================================================================
 * LlmRepository — LLM(대규모 언어 모델) 파싱 보정 인터페이스
 * ========================================================================
 *
 * [발표 포인트]
 * 이 인터페이스는 생성형 AI(LLM)를 활용한 영수증 파싱 보정 기능을
 * 추상화합니다. 정규표현식(Regex)으로 파싱이 실패하거나 불확실한 경우
 * LLM에게 OCR 텍스트를 전달하여 메뉴-가격 매칭을 보정받습니다.
 *
 * [Clean Architecture에서의 위치]
 * - Domain 계층에 인터페이스가 위치 → UseCase는 구현을 모름
 * - Data 계층에 LlmRepositoryImpl이 위치 → 실제 API 호출
 * - DI(Hilt)가 인터페이스와 구현체를 연결
 *
 * [왜 인터페이스로 분리하는가?]
 * → LLM 제공자를 쉽게 교체 가능 (Claude API ↔ Gemini ↔ GPT)
 * → 테스트 시 FakeLlmRepository를 만들어 API 호출 없이 테스트 가능
 * → UseCase는 "LLM이 보정해준다"는 사실만 알면 되고, 어떤 LLM인지는 모름
 */
interface LlmRepository {

    /**
     * OCR 텍스트를 LLM에게 전달하여 구조화된 파싱 결과를 받습니다.
     *
     * [호출 흐름]
     * SmartParseReceiptUseCase → LlmRepository.parseReceipt()
     *     → LlmRepositoryImpl → Gemini/Claude API 호출
     *     → JSON 응답 파싱 → LlmParseResult 반환
     *
     * @param ocrText OCR로 인식된 전체 영수증 텍스트 (줄바꿈으로 구분)
     * @return 구조화된 LLM 파싱 결과 (메뉴, 가격, 세금, 할인, 통화 정보)
     */
    suspend fun parseReceipt(ocrText: String): LlmParseResult
}

/**
 * LLM 파싱 결과를 담는 데이터 클래스.
 *
 * [발표 포인트]
 * LLM이 반환한 JSON을 이 데이터 클래스로 매핑합니다.
 * ReceiptParser의 ParseResult와 유사한 구조이므로
 * 두 결과를 비교하여 더 신뢰도 높은 결과를 선택할 수 있습니다.
 *
 * @property items       메뉴-가격 쌍 리스트 (예: [("아메리카노", 4500.0)])
 * @property tax         감지된 세금 금액
 * @property discount    감지된 할인 금액
 * @property total       감지된 합계 금액
 * @property currency    감지된 통화 코드 ("KRW", "USD", "JPY", "EUR")
 * @property confidence  LLM의 자체 신뢰도 (0.0~1.0, 없으면 null)
 */
data class LlmParseResult(
    val items: List<Pair<String, Double>>,
    val tax: Double?,
    val discount: Double?,
    val total: Double?,
    val currency: String,
    val confidence: Double?
)
