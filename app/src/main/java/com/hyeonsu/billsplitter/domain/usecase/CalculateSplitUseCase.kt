package com.hyeonsu.billsplitter.domain.usecase

import com.hyeonsu.billsplitter.domain.model.*
import com.hyeonsu.billsplitter.domain.repository.ExchangeRateRepository
import javax.inject.Inject
import kotlin.math.ceil

/**
 * ========================================================================
 * CalculateSplitUseCase - 가중 분배 정산 핵심 유스케이스
 * ========================================================================
 *
 * ** 이 클래스가 BillSplitter 앱의 심장입니다. **
 *
 * 기존 N빵 앱들은 총액을 단순히 인원수로 나눕니다 (균등 분배).
 * 하지만 현실에서는 각자 다른 메뉴를 주문하고,
 * 비싼 메뉴를 먹은 사람이 더 많이 내는 것이 공정합니다.
 *
 * [N빵과의 핵심 차별점]
 * ┌──────────────────────────────────────────────────────────────┐
 * │  기존 N빵 앱:  총액 100,000원 / 4명 = 1인당 25,000원        │
 * │  → 5,000원짜리 음료만 마신 사람도 25,000원을 내야 함         │
 * │                                                              │
 * │  BillSplitter: 메뉴별 가중 분배                               │
 * │  → 스테이크(50,000원) 먹은 사람: 세금/팁도 비례하여 더 많이  │
 * │  → 음료(5,000원)만 마신 사람: 세금/팁도 비례하여 적게        │
 * │  → 피자(30,000원)를 3명이 나눠먹기: 1인당 10,000원           │
 * └──────────────────────────────────────────────────────────────┘
 *
 * [가중 분배 핵심 공식]
 * 1. 개인 소계 = SUM(배정 메뉴의 price / 해당 메뉴 분배 인원수)
 * 2. 분배 비율(myRatio) = 내 소계 / 전체 소계
 * 3. 개인 세금 = 전체 세금 * myRatio
 * 4. 개인 팁   = 전체 팁 * myRatio
 * 5. 개인 할인 = 전체 할인 * myRatio (차감)
 * 6. 원본 통화 합계 = 소계 + 세금 + 팁 - 할인
 * 7. 원화 변환 = 합계 * 환율 * (1 + 카드수수료율)
 * 8. 최종 금액 = ceil(원화 변환) → 올림 처리
 *
 * [발표 포인트]
 * "이 앱의 핵심 알고리즘은 '가중 비례 분배'입니다.
 *  비싼 메뉴를 먹은 사람이 세금과 팁도 비례하여 더 많이 부담하므로,
 *  모든 참가자가 공정하다고 느낄 수 있습니다.
 *  이것이 단순 N빵 앱과의 가장 큰 차별점입니다."
 *
 * @param exchangeRateRepository 환율 조회 Repository (Hilt로 주입)
 */
class CalculateSplitUseCase @Inject constructor(
    private val exchangeRateRepository: ExchangeRateRepository
) {

    /**
     * 가중 분배 정산을 수행하여 참가자별 최종 금액을 계산합니다.
     *
     * @param receipt      영수증 정보 (세금, 할인, 통화 등)
     * @param participants 참가자 리스트
     * @param menuItems    메뉴 아이템 리스트 (assignedTo가 설정된 상태)
     * @param tipPercent   팁 비율 (%, 기본값 0.0 = 팁 없음)
     * @param cardFeePercent 해외 카드 수수료 비율 (%, 기본값 0.0)
     * @param targetCurrency 최종 변환 대상 통화 (기본값: KRW 원화)
     * @return 참가자별 정산 결과 리스트 (SplitResult)
     */
    suspend operator fun invoke(
        receipt: Receipt,
        participants: List<Participant>,
        menuItems: List<MenuItem>,
        tipPercent: Double = 0.0,
        cardFeePercent: Double = 0.0,
        targetCurrency: Currency = Currency.KRW
    ): List<SplitResult> {

        // ====================================================================
        // [1단계] 각 참가자별 소계(subtotal) 계산
        // ====================================================================
        // - 각 참가자에게 배정된 메뉴를 찾아서 본인 몫의 합계를 계산합니다.
        // - 공동 메뉴인 경우: 메뉴 가격을 배정된 인원수로 나눕니다.
        //
        // [예시]
        // 참가자 A에게 배정된 메뉴:
        //   - 스테이크(50,000원, 혼자) → 50,000원
        //   - 피자(30,000원, 3명 공유) → 10,000원
        //   → A의 소계 = 60,000원
        //
        // [핵심] 이 소계가 가중 분배의 기준이 됩니다.
        //        소계가 높을수록 세금/팁도 더 많이 부담합니다.
        val participantSubtotals = participants.associate { participant ->
            participant.id to menuItems
                .filter { menu -> participant.id in menu.assignedTo }
                .sumOf { menu -> menu.price / menu.assignedTo.size }
        }

        // 전체 소계 = 모든 참가자의 소계 합산
        // - 이 값이 0이면 아무 메뉴도 배정되지 않은 상태이므로 빈 리스트를 반환합니다.
        val totalSubtotal = participantSubtotals.values.sum()
        if (totalSubtotal == 0.0) return emptyList()

        // ====================================================================
        // [2단계] 세금, 팁, 할인 총액 결정
        // ====================================================================
        // - 세금: 영수증에서 파싱된 금액을 그대로 사용합니다.
        // - 팁: 사용자가 입력한 비율(%) 또는 영수증에 포함된 금액을 사용합니다.
        //        tipPercent가 0보다 크면 비율로 계산하고,
        //        그렇지 않으면 영수증의 tipAmount를 사용합니다.
        // - 할인: 영수증에서 파싱된 할인 금액입니다 (국내 모드에서 주로 사용).
        val taxTotal = receipt.taxAmount
        val tipTotal = if (tipPercent > 0) {
            // 사용자가 팁 비율을 직접 입력한 경우: 소계 기준으로 팁 금액 계산
            totalSubtotal * (tipPercent / 100.0)
        } else {
            // 영수증에 이미 팁이 포함된 경우 또는 팁 없음
            receipt.tipAmount ?: 0.0
        }
        val discountTotal = receipt.discountAmount

        // ====================================================================
        // [3단계] 환율 조회 (해외 영수증인 경우만)
        // ====================================================================
        // - 영수증 통화와 최종 통화(KRW)가 다를 때만 환율을 조회합니다.
        // - 같은 통화(KRW → KRW)이면 환율 조회를 생략합니다 (API 호출 절약).
        //
        // [예시]
        // - USD 영수증 → KRW: exchangeRate = 1350.0
        // - KRW 영수증 → KRW: exchangeRate = null (변환 불필요)
        val exchangeRate = if (receipt.currency != targetCurrency) {
            exchangeRateRepository.getRate(receipt.currency.code, targetCurrency.code)
        } else null

        // ====================================================================
        // [4단계] 각 참가자별 최종 금액 계산 (핵심 가중 분배 로직)
        // ====================================================================
        // 여기서 "가중 비례 분배"의 마법이 일어납니다.
        // 비싼 메뉴를 먹은 사람 → 높은 myRatio → 세금/팁 더 많이 부담
        // 저렴한 메뉴를 먹은 사람 → 낮은 myRatio → 세금/팁 적게 부담
        return participants.map { participant ->

            // (a) 이 참가자의 소계
            val mySubtotal = participantSubtotals[participant.id] ?: 0.0

            // (b) 가중 분배 비율 계산
            // ────────────────────────────────────────────────────
            // myRatio = 내 소계 / 전체 소계
            //
            // [예시] 전체 소계 = 100,000원
            //   - A의 소계 60,000원 → myRatio = 0.6 (60%)
            //   - B의 소계 25,000원 → myRatio = 0.25 (25%)
            //   - C의 소계 15,000원 → myRatio = 0.15 (15%)
            //   → 합계 = 1.0 (100%) ← 항상 1이 되어야 정확합니다
            // ────────────────────────────────────────────────────
            val myRatio = mySubtotal / totalSubtotal

            // (c) 세금 가중 분배
            // 개인 세금 = 전체 세금 * 내 비율
            // 예: 전체 세금 10,000원, myRatio 0.6 → 내 세금 6,000원
            val myTaxShare = taxTotal * myRatio

            // (d) 팁 가중 분배
            // 개인 팁 = 전체 팁 * 내 비율
            // 예: 전체 팁 15,000원, myRatio 0.6 → 내 팁 9,000원
            val myTipShare = tipTotal * myRatio

            // (e) 할인 가중 분배
            // 개인 할인 = 전체 할인 * 내 비율
            // 예: 전체 할인 5,000원, myRatio 0.6 → 내 할인 3,000원
            // ※ 이 금액은 최종 합계에서 차감됩니다
            val myDiscountShare = discountTotal * myRatio

            // (f) 원본 통화 기준 최종 금액
            // ────────────────────────────────────────────────────
            // totalInOriginal = 소계 + 세금 + 팁 - 할인
            //
            // [예시] A 참가자 (myRatio = 0.6):
            //   소계 60,000 + 세금 6,000 + 팁 9,000 - 할인 3,000
            //   = 72,000원 (원본 통화)
            // ────────────────────────────────────────────────────
            val totalInOriginal = mySubtotal + myTaxShare + myTipShare - myDiscountShare

            // (g) 원화(KRW) 변환 + 카드 수수료
            // ────────────────────────────────────────────────────
            // 해외 영수증인 경우:
            //   totalInKRW = totalInOriginal * 환율 * (1 + 카드수수료율)
            //
            // [예시] USD 영수증, exchangeRate = 1350.0, cardFeePercent = 1.0:
            //   $53.33 * 1350.0 * 1.01 = ₩72,689.55 → 올림 → ₩72,690
            //
            // 국내 영수증인 경우:
            //   totalInKRW = totalInOriginal (변환 없음)
            // ────────────────────────────────────────────────────
            val totalInKRW = if (exchangeRate != null) {
                val converted = totalInOriginal * exchangeRate
                // 카드 수수료 적용 (해외 결제 시 카드사가 부과하는 수수료)
                converted * (1 + cardFeePercent / 100.0)
            } else {
                totalInOriginal
            }

            // (h) 메뉴별 상세 분배 내역 생성
            // - UI에서 "상세 보기" 시 각 메뉴의 원래 가격과 본인 몫을 보여줍니다.
            val menuBreakdown = menuItems
                .filter { participant.id in it.assignedTo }
                .map { menu ->
                    MenuCharge(
                        menuName = menu.name,
                        originalPrice = menu.price,
                        splitCount = menu.assignedTo.size,
                        myShare = menu.price / menu.assignedTo.size
                    )
                }

            // (i) 최종 SplitResult 생성
            // ────────────────────────────────────────────────────
            // totalInKRW는 ceil()로 올림 처리합니다.
            //
            // [올림 처리 이유]
            // - 한국 원화는 소수점이 없으므로 정수로 만들어야 합니다.
            // - 내림하면 전체 합산 시 부족분이 발생할 수 있어 올림을 사용합니다.
            // - 카카오톡 송금 시 "15,234원"처럼 깔끔한 정수가 필요합니다.
            //
            // [발표 포인트]
            // "올림을 사용하는 이유는, 내림하면 전체 합계가 원래 금액보다
            //  적어져서 누군가가 부족분을 부담해야 하기 때문입니다.
            //  올림하면 약간의 초과분은 있지만, 부족분은 발생하지 않아
            //  정산이 깔끔하게 마무리됩니다."
            // ────────────────────────────────────────────────────
            SplitResult(
                participantId = participant.id,
                participantName = participant.name,
                menuBreakdown = menuBreakdown,
                subtotal = mySubtotal,
                taxShare = myTaxShare,
                tipShare = myTipShare,
                discountShare = myDiscountShare,
                totalInOriginalCurrency = totalInOriginal,
                exchangeRate = exchangeRate,
                cardFeePercent = if (exchangeRate != null) cardFeePercent else null,
                // ceil()로 올림 → toLong()으로 정수화 → toDouble()로 타입 일치
                totalInKRW = ceil(totalInKRW).toLong().toDouble()
            )
        }
    }
}
