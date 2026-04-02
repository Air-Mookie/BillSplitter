package com.hyeonsu.billsplitter.util

import com.hyeonsu.billsplitter.domain.model.Currency

/**
 * CurrencyDetector — 통화 기호 자동 감지 유틸리티
 *
 * [발표 포인트]
 * 이 클래스는 OCR로 인식된 텍스트에서 통화 기호를 찾아
 * Currency enum으로 변환하는 유틸리티입니다.
 *
 * 왜 필요한가?
 * → BillSplitter는 해외 영수증도 지원하므로, 영수증에 표시된 통화를
 *   자동으로 감지하여 환율 변환에 활용해야 합니다.
 * → 사용자가 직접 통화를 선택하지 않아도 OCR 결과에서 자동 감지합니다.
 *
 * 왜 object(싱글톤)인가?
 * → ReceiptParser와 마찬가지로 상태 없는 유틸리티이므로
 *   싱글톤으로 선언하여 메모리를 절약합니다.
 *
 * 감지 전략:
 * → 각 통화별로 기호 + 텍스트 패턴을 정의하고,
 *   OCR 텍스트 전체에서 각 패턴의 등장 횟수(점수)를 계산합니다.
 * → 가장 많이 등장한 통화를 결과로 반환하되,
 *   기본값은 한국 원화(KRW)입니다.
 */
object CurrencyDetector {

    // ──────────────────────────────────────────────────────────
    // 통화별 감지 패턴 정의
    // ──────────────────────────────────────────────────────────

    /**
     * 통화별 감지 패턴 맵 (currencyPatterns)
     *
     * [발표 포인트]
     * 각 Currency enum 값에 대해 해당 통화를 나타내는 기호와 텍스트를
     * 리스트로 매핑합니다.
     *
     * 예시:
     *   Currency.USD → ["$", "USD", "dollar"]
     *   → 영수증에 "$" 또는 "USD" 또는 "dollar"가 있으면 미국 달러로 판별
     *
     * Currency.JPY → ["¥", "JPY", "円", "yen"]
     *   → 일본 엔화는 기호(¥)뿐 아니라 한자(円)와 영문(yen)도 감지
     *
     * Currency.EUR → ["€", "EUR", "euro"]
     *   → 유로화 기호와 영문 표기 감지
     *
     * Currency.KRW → ["₩", "KRW", "원"]
     *   → 한국 원화 기호와 한글 '원' 감지
     */
    private val currencyPatterns = mapOf(
        Currency.USD to listOf("$", "USD", "dollar"),
        Currency.JPY to listOf("¥", "JPY", "円", "yen"),
        Currency.EUR to listOf("€", "EUR", "euro"),
        Currency.KRW to listOf("₩", "KRW", "원")
    )

    // ──────────────────────────────────────────────────────────
    // 메인 감지 함수
    // ──────────────────────────────────────────────────────────

    /**
     * OCR 텍스트 목록에서 통화를 자동 감지합니다.
     *
     * [발표 포인트]
     * 이 함수는 CurrencyDetector의 유일한 공개 함수로,
     * OCR 텍스트 목록을 받아 가장 가능성 높은 통화를 반환합니다.
     *
     * 알고리즘 설명:
     *   1) 모든 OCR 텍스트를 하나의 문자열로 합칩니다 (joinToString)
     *   2) 각 통화별로 패턴 등장 횟수를 점수(score)로 계산합니다
     *   3) KRW를 제외한 나머지 통화 중 가장 높은 점수를 가진 것을 선택합니다
     *   4) 만약 다른 통화가 하나도 감지되지 않으면 기본값 KRW를 반환합니다
     *
     * 왜 KRW를 기본값으로?
     * → 한국에서 개발된 앱이므로, 통화 정보가 명시되지 않은 영수증은
     *   한국 원화로 간주하는 것이 가장 합리적입니다.
     *
     * @param ocrTexts OCR 엔진이 반환한 텍스트 라인 목록
     * @return 감지된 Currency enum 값 (기본값: Currency.KRW)
     */
    fun detect(ocrTexts: List<String>): Currency {

        // Step 1: 모든 OCR 텍스트를 공백으로 합쳐 하나의 문자열로 만듭니다
        // → 개별 라인을 합치면 전체 영수증을 한 번에 검색할 수 있습니다
        val combined = ocrTexts.joinToString(" ")

        // Step 2: 각 통화별 점수를 계산합니다
        // → Currency.values()로 모든 통화 enum 값을 순회합니다
        // → associateWith로 각 통화를 키로, 점수를 값으로 하는 Map을 생성합니다
        // → count {}로 해당 통화의 패턴이 combined 문자열에 몇 번 등장하는지 셉니다
        // → ignoreCase = true로 대소문자를 무시합니다 ("usd" == "USD")
        val scores = Currency.values().associateWith { currency ->
            currencyPatterns[currency]?.count { pattern ->
                combined.contains(pattern, ignoreCase = true)
            } ?: 0  // 패턴이 정의되지 않은 통화는 0점
        }

        // Step 3: KRW를 제외한 통화 중 최고 점수를 가진 것을 찾습니다
        // → filter로 KRW를 제외합니다 (기본값이므로 비교 대상에서 제외)
        // → maxByOrNull로 점수가 가장 높은 통화를 선택합니다
        val nonKrwMax = scores.filter { it.key != Currency.KRW }.maxByOrNull { it.value }

        // Step 4: 최고 점수가 0보다 크면 해당 통화를, 아니면 기본값 KRW를 반환합니다
        // → nonKrwMax가 null이 아니고 점수가 0보다 크면 → 해당 통화 사용
        // → 그 외에는 → KRW (한국 원화) 반환
        return if (nonKrwMax != null && nonKrwMax.value > 0) nonKrwMax.key else Currency.KRW
    }
}
