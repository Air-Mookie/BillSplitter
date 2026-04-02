package com.hyeonsu.billsplitter.data.repository

/*
 * ============================================================================
 *  ExchangeRateRepositoryImpl.kt — 환율 저장소 구현체
 * ============================================================================
 *
 *  [클래스 개요]
 *  환율 API를 호출하고, 결과를 메모리 캐시에 저장하며,
 *  오프라인 상황에서는 하드코딩된 대략적 환율(fallback)을 제공하는 구현체이다.
 *
 *  [기술적 의미]
 *  이 클래스는 3단계 환율 조회 전략을 구현한다:
 *  1순위: 메모리 캐시 (30분 이내의 캐시된 환율)
 *  2순위: API 호출 (네트워크를 통한 실시간 환율)
 *  3순위: Fallback 하드코딩 환율 (오프라인/API 장애 시 최후의 수단)
 *
 *  [왜 캐시가 필요한가?]
 *  같은 정산 세션에서 환율 API를 반복 호출하면 비효율적이다.
 *  예: 10개 메뉴를 JPY→KRW로 환산할 때 10번 API 호출 대신
 *      1번 호출 후 30분간 캐시를 재사용하면 응답 속도와 API 쿼터를 절약한다.
 *
 *  [Fallback 환율은 최후의 수단]
 *  하드코딩 환율은 실제 시세와 차이가 있을 수 있다.
 *  Fallback이 사용되면 사용자에게 "대략적 환율" 경고를 표시해야 한다.
 *  ViewModel에서 이를 감지하여 UI에 알림을 띄운다.
 *
 *  [아키텍처 패턴]
 *  Domain 레이어의 ExchangeRateRepository 인터페이스를 구현한다.
 *  Hilt를 통해 ExchangeRateApi가 생성자로 주입된다.
 * ============================================================================
 */

import com.hyeonsu.billsplitter.data.remote.ExchangeRateApi
import com.hyeonsu.billsplitter.domain.repository.ExchangeRateRepository
import javax.inject.Inject

/**
 * 환율 조회 저장소 구현체.
 *
 * 실시간 환율 API 호출, 메모리 캐시, 오프라인 fallback을 조합하여
 * 어떤 상황에서도 환율 값을 반환할 수 있도록 설계되었다.
 *
 * @property api Retrofit 기반 환율 API 클라이언트 (Hilt가 주입)
 */
class ExchangeRateRepositoryImpl @Inject constructor(
    private val api: ExchangeRateApi
) : ExchangeRateRepository {

    // ── 메모리 캐시 ─────────────────────────────────────────────────────────
    // Key: "USD_KRW" 형태의 통화 쌍 문자열
    // Value: Pair<캐시 저장 시각(밀리초), 환율 값>
    // → 캐시 유효 시간이 지나면 API를 다시 호출한다.
    private val cache = mutableMapOf<String, Pair<Long, Double>>()

    /**
     * 캐시 유효 시간: 30분 (밀리초 단위).
     * 30분이 지나면 캐시를 무효화하고 새로운 환율을 가져온다.
     * 30분은 일반적인 식사 정산 시간을 고려한 적절한 간격이다.
     */
    private val CACHE_DURATION = 30 * 60 * 1000L  // 30분 = 1,800,000ms

    /**
     * 두 통화 간 환율을 조회한다.
     *
     * [처리 과정 - 3단계 조회 전략]
     *
     * 1단계: 캐시 확인
     *   - "from_to" 형태의 키로 캐시를 검색한다.
     *   - 캐시가 존재하고 30분 이내이면 캐시된 값을 즉시 반환한다.
     *   - 네트워크 호출 없이 밀리초 단위로 응답하므로 매우 빠르다.
     *
     * 2단계: API 호출
     *   - 캐시가 없거나 만료되었으면 open.er-api.com API를 호출한다.
     *   - 응답에서 목표 통화(to)의 환율을 추출한다.
     *   - 성공하면 결과를 캐시에 저장하고 반환한다.
     *
     * 3단계: Fallback (오프라인/에러)
     *   - API 호출이 실패하면 하드코딩된 대략적 환율을 반환한다.
     *   - 비행기 모드, 네트워크 장애, API 서버 다운 등의 상황에 대비한다.
     *
     * @param from 원본 통화 코드 (예: "JPY")
     * @param to 목표 통화 코드 (예: "KRW")
     * @return 환율 값 (예: 9.2 → 1 JPY = 9.2 KRW)
     */
    override suspend fun getRate(from: String, to: String): Double {
        // 캐시 키 생성 (예: "JPY_KRW")
        val key = "${from}_$to"

        // 1단계: 캐시 확인 — 유효 기간 내의 캐시가 있으면 바로 반환
        val cached = cache[key]
        if (cached != null && System.currentTimeMillis() - cached.first < CACHE_DURATION) {
            return cached.second
        }

        // 2단계: API 호출 시도
        return try {
            // open.er-api.com에서 기준 통화(from)의 모든 환율을 가져옴
            val response = api.getLatestRates(from)

            // 응답에서 목표 통화(to)의 환율을 추출
            val rate = response.rates[to] ?: throw Exception("Rate not found for $to")

            // 성공한 환율을 캐시에 저장 (현재 시각과 함께)
            cache[key] = System.currentTimeMillis() to rate

            rate
        } catch (e: Exception) {
            // 3단계: 네트워크 에러 시 하드코딩 fallback 환율 사용
            // → 사용자에게 "대략적 환율 사용 중" 경고를 표시해야 함
            getFallbackRate(from, to)
        }
    }

    /**
     * 오프라인 시 사용할 하드코딩 fallback 환율을 반환한다.
     *
     * [주의사항]
     * - 이 환율은 대략적인 값이며 실제 시세와 차이가 있을 수 있다.
     * - 사용자에게 반드시 "대략적 환율" 경고를 표시해야 한다.
     * - 주요 통화 → KRW 변환만 지원하며, 그 외는 1:1로 처리한다.
     *
     * [환율 계산 로직]
     * - to가 KRW인 경우: toKRW 맵에서 직접 조회
     * - from이 KRW인 경우: toKRW의 역수를 계산
     * - 그 외: 지원하지 않는 통화 쌍이므로 1.0 반환
     *
     * @param from 원본 통화 코드
     * @param to 목표 통화 코드
     * @return 대략적 환율 값
     */
    private fun getFallbackRate(from: String, to: String): Double {
        // 주요 통화 → KRW 대략적 환율 (2024년 기준 근사값)
        val toKRW = mapOf(
            "USD" to 1380.0,   // 1 USD ≈ 1,380 KRW
            "JPY" to 9.2,      // 1 JPY ≈ 9.2 KRW
            "EUR" to 1500.0    // 1 EUR ≈ 1,500 KRW
        )

        return when {
            // 목표가 KRW인 경우: 직접 매핑 (예: USD → KRW = 1380.0)
            to == "KRW" -> toKRW[from] ?: 1.0

            // 원본이 KRW인 경우: 역수 계산 (예: KRW → USD = 1/1380.0)
            from == "KRW" -> 1.0 / (toKRW[to] ?: 1.0)

            // 지원하지 않는 통화 쌍: 1:1 비율로 반환
            else -> 1.0
        }
    }
}
