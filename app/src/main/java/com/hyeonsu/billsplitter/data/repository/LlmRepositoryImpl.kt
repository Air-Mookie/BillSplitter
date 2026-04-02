package com.hyeonsu.billsplitter.data.repository

import com.hyeonsu.billsplitter.data.remote.GeminiApi
import com.hyeonsu.billsplitter.data.remote.dto.GeminiRequest
import com.hyeonsu.billsplitter.data.remote.dto.GeminiContent
import com.hyeonsu.billsplitter.data.remote.dto.GeminiPart
import com.hyeonsu.billsplitter.domain.repository.LlmParseResult
import com.hyeonsu.billsplitter.domain.repository.LlmRepository
import org.json.JSONObject
import javax.inject.Inject

/**
 * ========================================================================
 * LlmRepositoryImpl — Gemini API를 활용한 LLM 파싱 보정 구현체
 * ========================================================================
 *
 * [발표 포인트]
 * 이 클래스는 Google Gemini API를 호출하여 OCR 텍스트에서
 * 메뉴-가격 정보를 추출합니다. 정규표현식이 실패하는
 * 비정형 영수증에서 생성형 AI의 자연어 이해 능력을 활용합니다.
 *
 * [왜 Gemini를 선택했는가?]
 * ┌──────────────────────────────────────────────────────────────┐
 * │  Claude API: 파싱 정확도 높지만, Android에서 직접 호출 시     │
 * │              API 키 노출 위험 (서버 경유 필요)                │
 * │                                                              │
 * │  Gemini API: Google AI Studio에서 무료 API 키 발급 가능      │
 * │              Android에서 직접 호출 가능 (Firebase 연동)       │
 * │              한국어 영수증 이해도 우수                         │
 * │              → 캡스톤 프로젝트에 가장 적합                    │
 * └──────────────────────────────────────────────────────────────┘
 *
 * [프롬프트 엔지니어링]
 * LLM에게 영수증 텍스트를 보내면서 JSON 형태로 응답하도록 지시합니다.
 * 구조화된 출력(Structured Output)을 통해 파싱 결과를 안정적으로 받습니다.
 *
 * @property api Gemini API 클라이언트 (Retrofit, Hilt가 주입)
 */
class LlmRepositoryImpl @Inject constructor(
    private val api: GeminiApi
) : LlmRepository {

    /**
     * OCR 텍스트를 Gemini에 보내 구조화된 파싱 결과를 받습니다.
     *
     * [처리 흐름]
     * 1. 프롬프트 생성 (시스템 프롬프트 + OCR 텍스트)
     * 2. Gemini API 호출 (generateContent)
     * 3. JSON 응답 파싱 → LlmParseResult 변환
     * 4. 파싱 실패 시 빈 결과 반환 (앱 크래시 방지)
     *
     * [프롬프트 설계 원칙]
     * - 역할 부여: "너는 영수증 분석 전문가야"
     * - 출력 형식 지정: JSON 스키마를 명확히 제시
     * - 언어 힌트: 한국어/영어/일본어 영수증 모두 처리 가능하도록
     * - 예외 처리: "확신이 없으면 confidence를 낮게 설정해"
     *
     * @param ocrText OCR로 인식된 영수증 텍스트 (줄바꿈 구분)
     * @return 구조화된 파싱 결과 (LlmParseResult)
     */
    override suspend fun parseReceipt(ocrText: String): LlmParseResult {
        // ====================================================================
        // [1단계] 프롬프트 생성
        // ====================================================================
        // - 시스템 프롬프트: LLM에게 역할과 출력 형식을 지시
        // - 사용자 프롬프트: 실제 OCR 텍스트를 전달
        //
        // [발표 포인트]
        // "프롬프트 엔지니어링을 통해 LLM이 항상 JSON 형태로 응답하도록
        //  설계했습니다. 이렇게 하면 응답을 프로그래밍적으로 파싱할 수 있어
        //  앱과 LLM의 연동이 안정적입니다."
        val prompt = buildPrompt(ocrText)

        return try {
            // ====================================================================
            // [2단계] Gemini API 호출
            // ====================================================================
            // - GeminiRequest 객체를 생성하여 API에 전달합니다.
            // - contents 배열에 사용자 메시지를 담습니다.
            val request = GeminiRequest(
                contents = listOf(
                    GeminiContent(
                        parts = listOf(GeminiPart(text = prompt))
                    )
                )
            )
            val response = api.generateContent(request)

            // ====================================================================
            // [3단계] 응답에서 JSON 추출 및 파싱
            // ====================================================================
            // - Gemini 응답 구조: candidates[0].content.parts[0].text
            // - 응답 텍스트에서 JSON 부분만 추출하여 파싱합니다.
            val responseText = response.candidates
                .firstOrNull()?.content?.parts
                ?.firstOrNull()?.text ?: ""

            parseJsonResponse(responseText)

        } catch (e: Exception) {
            // API 호출 실패 시 빈 결과 반환 — 앱이 크래시되지 않도록
            // → 호출부(SmartParseReceiptUseCase)에서 Regex 결과를 사용하게 됨
            LlmParseResult(
                items = emptyList(),
                tax = null,
                discount = null,
                total = null,
                currency = "KRW",
                confidence = null
            )
        }
    }

    /**
     * 영수증 파싱용 프롬프트를 생성합니다.
     *
     * [프롬프트 구조]
     * 1. 역할 부여 — "영수증 분석 전문가"
     * 2. 작업 지시 — OCR 텍스트에서 메뉴와 가격 추출
     * 3. 출력 형식 — JSON 스키마 명시
     * 4. 주의사항 — 확신 없으면 confidence 낮게
     *
     * [발표 포인트]
     * "프롬프트에 JSON 스키마를 명시적으로 포함하여
     *  LLM이 일관된 형태로 응답하도록 유도했습니다.
     *  이것을 '구조화된 출력(Structured Output)'이라고 합니다."
     */
    private fun buildPrompt(ocrText: String): String {
        return """
            |너는 영수증 분석 전문가야. 아래 OCR 텍스트에서 정보를 추출해줘.
            |
            |반드시 아래 JSON 형식으로만 응답해. 다른 텍스트는 포함하지 마.
            |
            |```json
            |{
            |  "items": [{"name": "메뉴명", "price": 숫자}],
            |  "tax": 세금(숫자 또는 null),
            |  "discount": 할인(숫자 또는 null),
            |  "total": 합계(숫자 또는 null),
            |  "currency": "KRW" 또는 "USD" 또는 "JPY" 또는 "EUR",
            |  "confidence": 0.0~1.0 (너의 확신도)
            |}
            |```
            |
            |주의사항:
            |- 메뉴 항목과 세금/합계/할인을 명확히 구분해
            |- 가격에서 콤마는 제거하고 숫자만 넣어
            |- 통화 기호($, ¥, €, ₩)로 통화를 판별해
            |- 확신이 없는 항목은 confidence를 낮게 설정해
            |
            |OCR 텍스트:
            |$ocrText
        """.trimMargin()
    }

    /**
     * Gemini 응답 텍스트에서 JSON을 추출하여 LlmParseResult로 변환합니다.
     *
     * [발표 포인트]
     * "LLM 응답은 때때로 JSON 외에 설명 텍스트가 포함될 수 있어,
     *  정규표현식으로 JSON 블록만 추출하는 안전장치를 두었습니다."
     */
    private fun parseJsonResponse(responseText: String): LlmParseResult {
        // JSON 블록 추출 (```json ... ``` 또는 { ... } 형태)
        val jsonStr = extractJson(responseText)
        val json = JSONObject(jsonStr)

        // items 배열 파싱 → List<Pair<String, Double>>
        val itemsArray = json.optJSONArray("items") ?: return emptyResult()
        val items = (0 until itemsArray.length()).map { i ->
            val item = itemsArray.getJSONObject(i)
            item.getString("name") to item.getDouble("price")
        }

        return LlmParseResult(
            items = items,
            tax = json.optDoubleOrNull("tax"),
            discount = json.optDoubleOrNull("discount"),
            total = json.optDoubleOrNull("total"),
            currency = json.optString("currency", "KRW"),
            confidence = json.optDoubleOrNull("confidence")
        )
    }

    /**
     * 응답 텍스트에서 JSON 부분만 추출합니다.
     * LLM이 ```json ... ``` 블록으로 감싸는 경우와
     * 바로 { ... }를 반환하는 경우 모두 처리합니다.
     */
    private fun extractJson(text: String): String {
        // ```json ... ``` 블록에서 추출 시도
        val codeBlockRegex = Regex("""```(?:json)?\s*\n?(.*?)\n?```""", RegexOption.DOT_MATCHES_ALL)
        codeBlockRegex.find(text)?.let { return it.groupValues[1].trim() }

        // { ... } 직접 추출 시도
        val braceStart = text.indexOf('{')
        val braceEnd = text.lastIndexOf('}')
        if (braceStart >= 0 && braceEnd > braceStart) {
            return text.substring(braceStart, braceEnd + 1)
        }

        return text.trim()
    }

    /** JSONObject에서 Double 값을 안전하게 추출 (null 지원) */
    private fun JSONObject.optDoubleOrNull(key: String): Double? {
        return if (has(key) && !isNull(key)) getDouble(key) else null
    }

    /** 빈 파싱 결과 반환 (JSON 파싱 실패 시) */
    private fun emptyResult() = LlmParseResult(
        items = emptyList(), tax = null, discount = null,
        total = null, currency = "KRW", confidence = null
    )
}
