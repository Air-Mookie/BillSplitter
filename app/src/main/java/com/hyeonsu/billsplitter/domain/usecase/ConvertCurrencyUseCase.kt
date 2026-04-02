package com.hyeonsu.billsplitter.domain.usecase

import com.hyeonsu.billsplitter.domain.repository.ExchangeRateRepository
import javax.inject.Inject

/**
 * ========================================================================
 * ConvertCurrencyUseCase - 단일 금액 환율 변환 유스케이스
 * ========================================================================
 *
 * 하나의 금액을 특정 통화에서 다른 통화로 변환하는 단순 유스케이스입니다.
 *
 * [CalculateSplitUseCase와의 차이]
 * - CalculateSplitUseCase: 전체 정산 과정에서 환율 변환을 포함 (복합 로직)
 * - ConvertCurrencyUseCase: 단순히 금액 하나를 변환 (단일 책임)
 *
 * [사용 시나리오]
 * - UI에서 개별 메뉴 가격을 원화로 미리보기 할 때
 * - 사용자가 "이 메뉴가 한국 돈으로 얼마인지" 확인하고 싶을 때
 * - 정산 결과 화면에서 원본 통화와 원화를 함께 표시할 때
 *
 * [단일 책임 원칙 (SRP)]
 * - 이 UseCase는 "환율 변환"이라는 하나의 책임만 가집니다.
 * - 간단한 로직이지만 별도 UseCase로 분리하여 재사용성을 높였습니다.
 * - ViewModel에서 직접 Repository를 호출하지 않고 UseCase를 통하므로,
 *   Clean Architecture의 계층 구조를 일관되게 유지합니다.
 *
 * [발표 포인트]
 * "단순한 환율 변환도 UseCase로 분리하여
 *  Clean Architecture의 일관성을 유지했습니다.
 *  이를 통해 ViewModel은 Repository를 직접 알 필요 없이,
 *  UseCase만 호출하면 됩니다."
 *
 * @param exchangeRateRepository 환율 조회 Repository (Hilt로 주입)
 */
class ConvertCurrencyUseCase @Inject constructor(
    private val exchangeRateRepository: ExchangeRateRepository
) {

    /**
     * 금액을 지정된 통화로 변환합니다.
     *
     * operator fun invoke()를 사용하여 함수처럼 호출할 수 있습니다.
     * 예: val krwAmount = convertCurrencyUseCase(12.99, "USD", "KRW")
     *
     * [처리 흐름]
     * 1. ExchangeRateRepository에서 환율을 조회합니다.
     * 2. 입력 금액에 환율을 곱하여 변환된 금액을 반환합니다.
     *
     * [사용 예시]
     * - invoke(12.99, "USD", "KRW") → 17,536.5 (1 USD = 1,350 KRW 기준)
     * - invoke(1500.0, "JPY", "KRW") → 14,250.0 (1 JPY = 9.5 KRW 기준)
     * - invoke(8.50, "EUR", "KRW") → 12,580.0 (1 EUR = 1,480 KRW 기준)
     *
     * @param amount 변환할 금액 (원본 통화 기준)
     * @param from   원본 통화 코드 (ISO 4217, 예: "USD")
     * @param to     대상 통화 코드 (ISO 4217, 예: "KRW")
     * @return 변환된 금액 (대상 통화 기준)
     *
     * @throws Exception 환율 조회 실패 시 (네트워크 오류 등)
     */
    suspend operator fun invoke(amount: Double, from: String, to: String): Double {
        // ExchangeRateRepository에서 실시간 환율을 조회합니다.
        // (구현체에서 캐싱이 적용되어 있으므로 반복 호출 시에도 효율적입니다.)
        val rate = exchangeRateRepository.getRate(from, to)

        // 금액 * 환율 = 변환된 금액
        return amount * rate
    }
}
