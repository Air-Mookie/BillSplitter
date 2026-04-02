package com.hyeonsu.billsplitter.data.remote.dto

/*
 * ============================================================================
 *  ExchangeRateResponse.kt — 환율 API 응답 DTO (Data Transfer Object)
 * ============================================================================
 *
 *  [클래스 개요]
 *  open.er-api.com API의 JSON 응답을 Kotlin 객체로 매핑하는 DTO이다.
 *  Retrofit의 JSON 컨버터(Moshi/Gson)가 자동으로 역직렬화한다.
 *
 *  [기술적 의미]
 *  - DTO는 네트워크 응답의 구조를 그대로 반영하는 데이터 클래스이다.
 *    → Domain 모델과 분리하여 API 변경이 Domain에 영향을 주지 않도록 한다.
 *  - data class를 사용하여 equals(), hashCode(), toString(), copy()가 자동 생성된다.
 *
 *  [실제 API 응답 예시]
 *  {
 *    "result": "success",
 *    "base_code": "USD",
 *    "rates": {
 *      "KRW": 1380.45,
 *      "JPY": 149.82,
 *      "EUR": 0.92,
 *      ...
 *    }
 *  }
 *
 *  [왜 DTO를 Domain 모델과 분리하는가?]
 *  API 응답 구조가 변경되어도 (예: 필드명 변경, 새 필드 추가)
 *  DTO만 수정하면 되고, Domain/Presentation 레이어는 영향받지 않는다.
 *  이것이 Clean Architecture에서 레이어 분리의 핵심 이점이다.
 * ============================================================================
 */

/**
 * 환율 API 응답 데이터 전송 객체.
 *
 * JSON 응답의 최상위 구조를 매핑하며,
 * [rates] 필드에 모든 통화의 환율 정보가 Map 형태로 담겨 있다.
 *
 * @property result API 호출 결과 상태 ("success" 또는 "error")
 *                  → 이 값을 확인하여 정상 응답인지 판단할 수 있다.
 * @property base_code 기준 통화 코드 (요청 시 전달한 통화, 예: "USD")
 *                     → API 스네이크 케이스 필드명을 그대로 사용 (JSON 매핑 일치)
 * @property rates 기준 통화 대비 각 통화의 환율 맵
 *                 → Key: 통화 코드 (예: "KRW"), Value: 환율 (예: 1380.45)
 *                 → 1 base_code = rates[target] target 통화
 *                 → 예: base_code="USD", rates["KRW"]=1380.45 → 1 USD = 1380.45 KRW
 */
data class ExchangeRateResponse(
    val result: String,             // API 응답 상태 ("success" / "error")
    val base_code: String,          // 기준 통화 코드 (ISO 4217)
    val rates: Map<String, Double>  // 통화코드 → 환율 매핑 (예: "KRW" → 1380.45)
)
