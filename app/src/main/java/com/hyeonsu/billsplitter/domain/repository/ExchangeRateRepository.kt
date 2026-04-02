package com.hyeonsu.billsplitter.domain.repository

/**
 * ========================================================================
 * ExchangeRateRepository - 환율 조회 추상화 인터페이스
 * ========================================================================
 *
 * 실시간 환율 데이터를 조회하기 위한 Repository 인터페이스입니다.
 *
 * [역할]
 * - 해외 영수증의 외화 금액을 원화(KRW)로 변환할 때 사용됩니다.
 * - Domain 레이어에서는 이 인터페이스만 알고,
 *   실제 API 호출은 Data 레이어의 구현체가 담당합니다.
 *
 * [구현체에서 사용하는 API]
 * - 한국수출입은행 환율 API 또는 Exchange Rate API 등
 * - Data 레이어의 ExchangeRateRepositoryImpl에서 Retrofit으로 호출
 *
 * [캐싱 전략]
 * - 환율은 자주 변하지 않으므로, 구현체에서 일정 시간 캐싱합니다.
 * - 예: 1시간 동안 캐시된 환율을 사용하고, 만료 시 새로 조회
 *
 * [Clean Architecture 관점]
 * - Domain 레이어는 "환율을 가져온다"는 사실만 알고,
 *   "어떤 API를 호출하는지"는 알지 못합니다.
 * - 이를 통해 API 변경 시에도 Domain/Presentation 레이어는 영향을 받지 않습니다.
 *
 * [발표 포인트]
 * "환율 API를 인터페이스로 추상화하여,
 *  나중에 다른 환율 API로 교체하더라도
 *  UseCase나 ViewModel은 전혀 수정할 필요가 없습니다."
 */
interface ExchangeRateRepository {

    /**
     * 두 통화 간의 환율을 조회합니다.
     *
     * [사용 예시]
     * - getRate("USD", "KRW") → 1350.0 (1달러 = 1,350원)
     * - getRate("JPY", "KRW") → 9.5 (1엔 = 9.5원)
     * - getRate("EUR", "KRW") → 1480.0 (1유로 = 1,480원)
     *
     * @param from 원본 통화 코드 (ISO 4217, 예: "USD")
     * @param to 변환 대상 통화 코드 (ISO 4217, 예: "KRW")
     * @return 환율 값 (from 1단위 = to 얼마인지)
     *
     * @throws Exception 네트워크 오류 또는 API 호출 실패 시
     *
     * [suspend 함수인 이유]
     * - 네트워크를 통해 외부 API를 호출하는 비동기 작업입니다.
     * - 코루틴을 사용하여 UI 스레드를 차단하지 않습니다.
     */
    suspend fun getRate(from: String, to: String): Double
}
