package com.hyeonsu.billsplitter.data.remote

/*
 * ============================================================================
 *  ExchangeRateApi.kt — 환율 API Retrofit 인터페이스
 * ============================================================================
 *
 *  [클래스 개요]
 *  외부 환율 정보를 가져오기 위한 Retrofit 인터페이스이다.
 *  open.er-api.com의 무료 환율 API를 사용한다.
 *
 *  [기술적 의미]
 *  - Retrofit 인터페이스는 HTTP 요청을 Kotlin 함수처럼 선언적으로 정의한다.
 *    → 실제 HTTP 통신 코드를 직접 작성할 필요가 없다.
 *  - suspend 키워드를 사용하여 코루틴 기반 비동기 호출을 지원한다.
 *    → 네트워크 호출이 메인 스레드를 차단하지 않는다.
 *
 *  [API 엔드포인트]
 *  GET https://open.er-api.com/v6/latest/{base}
 *  - {base}: 기준 통화 코드 (예: "USD", "KRW", "JPY")
 *  - 응답: 해당 기준 통화 대비 모든 통화의 환율 정보
 *
 *  [사용 시나리오]
 *  여행 중 일본 음식점에서 JPY로 결제 후, KRW로 환산하여 정산할 때
 *  실시간 환율을 조회하여 정확한 금액을 계산한다.
 * ============================================================================
 */

import com.hyeonsu.billsplitter.data.remote.dto.ExchangeRateResponse
import retrofit2.http.GET
import retrofit2.http.Path

/**
 * 환율 조회 Retrofit API 인터페이스.
 *
 * Hilt DI 모듈에서 Retrofit.create()로 구현체가 자동 생성된다.
 * 실제 네트워크 통신은 Retrofit + OkHttp가 처리하며,
 * 이 인터페이스는 API의 계약(Contract)만 정의한다.
 */
interface ExchangeRateApi {

    /**
     * 특정 기준 통화의 최신 환율을 조회한다.
     *
     * [동작 과정]
     * 1. @GET 어노테이션: HTTP GET 요청임을 선언
     * 2. @Path("base"): URL의 {base} 자리에 실제 통화 코드를 삽입
     *    예) baseCurrency = "JPY" → GET /v6/latest/JPY
     * 3. suspend: 코루틴 내에서 비동기로 실행되며, 응답이 올 때까지 일시 중단
     * 4. 반환값: JSON 응답이 자동으로 [ExchangeRateResponse]로 역직렬화됨
     *    (Retrofit에 등록된 Moshi/Gson Converter가 처리)
     *
     * [사용 예시]
     * val response = api.getLatestRates("JPY")
     * val krwRate = response.rates["KRW"]  // 1 JPY = ? KRW
     *
     * @param baseCurrency 기준 통화 코드 (ISO 4217, 예: "USD", "KRW", "JPY")
     * @return 기준 통화 대비 모든 통화의 환율이 담긴 응답 객체
     */
    @GET("v6/latest/{base}")
    suspend fun getLatestRates(@Path("base") baseCurrency: String): ExchangeRateResponse
}
