package com.hyeonsu.billsplitter.util

import com.hyeonsu.billsplitter.domain.model.Currency
import com.hyeonsu.billsplitter.domain.model.MenuItem
import com.hyeonsu.billsplitter.domain.repository.OcrLine

/**
 * ReceiptParser — 영수증 OCR 텍스트 파싱 엔진
 *
 * [발표 포인트]
 * 이 클래스는 BillSplitter의 핵심 유틸리티로, OCR로 인식된 영수증 텍스트를
 * 구조화된 MenuItem 리스트로 변환하는 역할을 합니다.
 *
 * 왜 object(싱글톤)인가?
 * → 상태를 갖지 않는 순수 파싱 로직이므로, 매번 인스턴스를 만들 필요가 없습니다.
 *   object 키워드를 사용하면 앱 전체에서 하나의 인스턴스만 사용하게 됩니다.
 *
 * 설계 원칙:
 * → 정규표현식(Regex)을 활용한 패턴 매칭으로 다양한 영수증 형식을 지원합니다.
 * → 세금, 할인, 합계 등 비(非)메뉴 항목을 자동으로 분리하여 정확한 정산을 도와줍니다.
 * → 다국어 통화 기호(₩, $, ¥, €)를 자동 감지하여 해외 영수증도 처리 가능합니다.
 */
object ReceiptParser {

    // ──────────────────────────────────────────────────────────
    // 정규표현식 및 키워드 상수 정의 영역
    // ──────────────────────────────────────────────────────────

    /**
     * 가격 추출용 정규표현식 (PRICE_REGEX)
     *
     * [발표 포인트]
     * 이 정규표현식은 다양한 형태의 가격 문자열을 매칭합니다.
     *
     * 매칭 가능한 패턴 예시:
     *   - "$12.99"    → 미국 달러 표기
     *   - "¥1,280"    → 일본 엔 표기
     *   - "₩15,000"   → 한국 원 표기
     *   - "12.99"     → 통화 기호 없는 숫자만
     *   - "15,000원"  → 한국식 뒤에 '원' 붙는 표기
     *
     * 정규표현식 분해 설명:
     *   [$¥€₩]?       → 통화 기호 (선택적, 0개 또는 1개)
     *                    참고: [] 문자 클래스 안에서 $는 리터럴이므로 이스케이프 불필요
     *   \s*            → 기호와 숫자 사이 공백 허용
     *   (\d{1,3}...)   → 실제 숫자 캡처 그룹 (천 단위 콤마/소수점 포함)
     *   (?:원|円)?     → 한국어 '원' 또는 일본어 '円' (선택적)
     */
    private val PRICE_REGEX = Regex(
        """[$¥€₩]?\s*(\d{1,3}(?:[,.]?\d{3})*(?:\.\d{1,2})?)\s*(?:원|円)?"""
    )

    /**
     * 세금/합계 관련 키워드 목록 (TAX_KEYWORDS)
     *
     * [발표 포인트]
     * 이 키워드 목록은 영수증에서 메뉴가 아닌 부가 정보 라인을 식별합니다.
     * 세금, 합계, 팁, 결제수단 등의 라인은 메뉴 항목이 아니므로
     * 정산 대상에서 제외해야 합니다.
     *
     * 다국어 지원:
     *   - 영어: "tax", "vat", "subtotal", "total", "tip", "gratuity"
     *   - 한국어: "부가세", "부가가치세", "세금", "합계", "소계", "봉사료"
     *   - 일본어: "消費税" (소비세)
     *   - 결제 관련: "cash", "card", "visa", "master", "거스름"
     */
    private val TAX_KEYWORDS = listOf(
        "tax", "vat", "부가세", "부가가치세", "세금",
        "消費税", "subtotal", "total", "합계", "소계",
        "tip", "gratuity", "service charge", "봉사료",
        "change", "거스름", "cash", "card", "visa", "master"
    )

    /**
     * 할인 관련 키워드 목록 (DISCOUNT_KEYWORDS)
     *
     * [발표 포인트]
     * 설계 문서 보완 사항으로 추가된 할인 감지 기능입니다.
     * 영수증에서 할인, 쿠폰, 적립 등의 라인을 분리하여
     * ParseResult의 detectedDiscount 필드에 누적합니다.
     *
     * 지원 키워드:
     *   - 한국어: "할인", "쿠폰", "적립", "포인트"
     *   - 영어: "discount", "coupon", "dc"
     */
    private val DISCOUNT_KEYWORDS = listOf(
        "할인", "discount", "쿠폰", "coupon", "dc", "적립", "포인트"
    )

    // ──────────────────────────────────────────────────────────
    // 메인 파싱 함수
    // ──────────────────────────────────────────────────────────

    /**
     * OCR 라인 목록을 파싱하여 구조화된 ParseResult를 반환합니다.
     *
     * [발표 포인트]
     * 이 함수는 ReceiptParser의 핵심 진입점(entry point)입니다.
     * OCR로 인식된 각 라인을 순회하면서 4단계 필터링을 거쳐
     * 메뉴 항목, 세금, 할인, 합계, 통화를 분리합니다.
     *
     * 처리 흐름 (파이프라인):
     *   OCR 라인 입력 → 빈 줄 필터링 → 통화 감지 → 할인 분리
     *   → 세금/합계 분리 → 메뉴+가격 추출 → ParseResult 반환
     *
     * @param ocrLines OCR 엔진이 반환한 라인 목록 (각 라인에 텍스트와 좌표 포함)
     * @return ParseResult 메뉴 항목, 세금, 합계, 할인, 통화 정보를 담은 결과 객체
     */
    fun parse(ocrLines: List<OcrLine>): ParseResult {

        // Step 1: 결과를 저장할 변수들을 초기화합니다
        // → menuItems: 최종적으로 추출된 메뉴 항목 리스트
        // → detectedTax: 감지된 세금 금액 (없으면 null)
        // → detectedTotal: 감지된 합계 금액 (없으면 null)
        // → detectedDiscount: 감지된 할인 금액 (없으면 null, 여러 할인이면 누적)
        // → detectedCurrency: 감지된 통화 (기본값 KRW = 한국 원화)
        val menuItems = mutableListOf<MenuItem>()
        var detectedTax: Double? = null
        var detectedTotal: Double? = null
        var detectedDiscount: Double? = null
        var detectedCurrency: Currency = Currency.KRW

        // Step 2: 각 OCR 라인을 순회하며 파싱을 수행합니다
        for (line in ocrLines) {
            // Step 2-1: 라인 텍스트를 정리하고, 빈 줄이나 너무 짧은 줄은 건너뜁니다
            // → trim()으로 앞뒤 공백을 제거합니다
            // → 2자 미만인 줄은 의미있는 정보가 아니므로 스킵합니다
            val text = line.text.trim()
            if (text.isBlank() || text.length < 2) continue

            // Step 2-2: 통화 기호를 감지합니다
            // → 라인에 포함된 통화 기호를 확인하여 detectedCurrency를 업데이트합니다
            // → when 표현식으로 우선순위에 따라 판별합니다
            // → 한국 원화(₩)는 기본값이므로 별도 감지하지 않습니다
            when {
                text.contains("$") -> detectedCurrency = Currency.USD   // 미국 달러
                text.contains("¥") || text.contains("円") -> detectedCurrency = Currency.JPY  // 일본 엔
                text.contains("€") -> detectedCurrency = Currency.EUR   // 유로
            }

            // Step 2-3: 소문자로 변환하여 키워드 비교를 대소문자 무관하게 만듭니다
            val lowerText = text.lowercase()

            // Step 2-4: 할인 라인을 분리합니다
            // → DISCOUNT_KEYWORDS에 해당하는 키워드가 포함되면 할인으로 판별합니다
            // → 할인 금액을 추출하여 detectedDiscount에 누적합니다
            // → continue로 다음 라인으로 넘어갑니다 (메뉴로 처리하지 않음)
            if (DISCOUNT_KEYWORDS.any { lowerText.contains(it) }) {
                val price = extractPrice(text)
                if (price != null) detectedDiscount = (detectedDiscount ?: 0.0) + price
                continue
            }

            // Step 2-5: 세금/합계 라인을 분리합니다
            // → TAX_KEYWORDS에 해당하는 키워드가 포함되면 세금/합계로 판별합니다
            // → "tax", "vat", "부가세" 등이 있으면 detectedTax에 저장합니다
            // → "total", "합계" 등이 있으면 detectedTotal에 저장합니다
            // → continue로 다음 라인으로 넘어갑니다 (메뉴로 처리하지 않음)
            if (TAX_KEYWORDS.any { lowerText.contains(it) }) {
                val price = extractPrice(text)
                when {
                    lowerText.containsAny("tax", "vat", "부가세", "세금", "消費税") -> detectedTax = price
                    lowerText.containsAny("total", "합계") -> detectedTotal = price
                }
                continue
            }

            // Step 2-6: 메뉴 항목 + 가격을 추출합니다
            // → 위의 필터를 모두 통과한 라인은 메뉴 항목으로 간주합니다
            // → 가격을 추출하고, 가격 부분을 제거한 나머지를 메뉴 이름으로 사용합니다
            // → 메뉴 이름이 비어있지 않고 가격이 양수일 때만 추가합니다
            val price = extractPrice(text) ?: continue
            val menuName = text.replace(PRICE_REGEX, "")  // 가격 부분을 제거합니다
                .trim()                                     // 앞뒤 공백을 제거합니다
                .trimEnd('.')                               // 끝에 붙은 점을 제거합니다
                .trim()                                     // 한 번 더 정리합니다

            if (menuName.isNotBlank() && price > 0) {
                menuItems.add(MenuItem(name = menuName, price = price))
            }
        }

        // Step 3: 파싱 결과를 ParseResult 객체로 묶어서 반환합니다
        return ParseResult(
            menuItems = menuItems,
            detectedTax = detectedTax,
            detectedTotal = detectedTotal,
            detectedDiscount = detectedDiscount,
            detectedCurrency = detectedCurrency
        )
    }

    // ──────────────────────────────────────────────────────────
    // 내부 헬퍼 함수들
    // ──────────────────────────────────────────────────────────

    /**
     * 텍스트에서 가격(숫자)을 추출합니다.
     *
     * [발표 포인트]
     * 이 함수는 PRICE_REGEX를 사용하여 문자열에서 첫 번째 가격 패턴을 찾고,
     * 캡처 그룹(groupValues[1])에서 숫자 부분만 꺼냅니다.
     * 콤마를 제거한 뒤 Double로 변환하여 반환합니다.
     *
     * 예시:
     *   "아메리카노 ₩4,500" → 4500.0
     *   "$12.99"            → 12.99
     *   "메뉴이름만"         → null (가격 패턴 없음)
     *
     * @param text 가격을 추출할 원본 텍스트
     * @return 추출된 가격 (Double), 없으면 null
     */
    private fun extractPrice(text: String): Double? {
        return PRICE_REGEX.find(text)        // 정규표현식으로 첫 번째 매칭을 찾습니다
            ?.groupValues?.get(1)            // 캡처 그룹 1번 (숫자 부분)을 가져옵니다
            ?.replace(",", "")               // 천 단위 콤마를 제거합니다 ("15,000" → "15000")
            ?.toDoubleOrNull()               // Double로 변환합니다 (실패 시 null)
    }

    /**
     * String 확장 함수: 여러 키워드 중 하나라도 포함되면 true를 반환합니다.
     *
     * [발표 포인트]
     * Kotlin의 확장 함수(Extension Function)를 활용한 유틸리티입니다.
     * vararg로 가변 인자를 받아 any {} 고차 함수로 하나라도 매칭되는지 확인합니다.
     * 대소문자를 무시(ignoreCase = true)하여 "TAX"나 "Tax"도 모두 매칭됩니다.
     *
     * 사용 예시:
     *   "Total: 15,000".lowercase().containsAny("total", "합계") → true
     *
     * @param keywords 검사할 키워드 목록 (가변 인자)
     * @return 하나라도 포함되면 true, 아니면 false
     */
    private fun String.containsAny(vararg keywords: String): Boolean =
        keywords.any { this.contains(it, ignoreCase = true) }
}

// ──────────────────────────────────────────────────────────
// 파싱 결과 데이터 클래스
// ──────────────────────────────────────────────────────────

/**
 * ParseResult — 영수증 파싱 결과를 담는 데이터 클래스
 *
 * [발표 포인트]
 * data class를 사용하면 equals(), hashCode(), toString(), copy() 등이
 * 자동 생성되어 값 객체(Value Object)로 활용하기 좋습니다.
 *
 * @property menuItems       추출된 메뉴 항목 리스트 (이름 + 가격)
 * @property detectedTax     감지된 세금 금액 (없으면 null)
 * @property detectedTotal   감지된 합계 금액 (없으면 null)
 * @property detectedDiscount 감지된 할인 금액 (없으면 null, 설계 문서 보완 사항)
 * @property detectedCurrency 감지된 통화 종류 (기본값: KRW)
 */
data class ParseResult(
    val menuItems: List<MenuItem>,
    val detectedTax: Double?,
    val detectedTotal: Double?,
    val detectedDiscount: Double?,
    val detectedCurrency: Currency
)
