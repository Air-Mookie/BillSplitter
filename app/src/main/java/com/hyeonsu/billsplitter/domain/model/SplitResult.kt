package com.hyeonsu.billsplitter.domain.model

/**
 * ========================================================================
 * SplitResult - 참가자 1인의 최종 정산 결과
 * ========================================================================
 *
 * CalculateSplitUseCase의 출력 모델로,
 * 각 참가자가 얼마를 내야 하는지에 대한 상세 내역을 담고 있습니다.
 *
 * [포함 정보]
 * - 메뉴별 상세 내역 (MenuCharge 리스트)
 * - 세금/팁/할인의 가중 분배 금액
 * - 환율 변환 정보 (해외 영수증인 경우)
 * - 카드 수수료 반영 여부
 * - 최종 원화(KRW) 금액
 *
 * [UI 활용]
 * - 결과 화면에서 각 참가자 카드에 이 데이터를 바인딩합니다.
 * - 접었다 펼 수 있는(expandable) 상세 내역으로 menuBreakdown을 표시합니다.
 * - 카카오톡 공유 시 이 데이터를 텍스트로 포맷팅합니다.
 *
 * [발표 포인트]
 * "정산 결과는 단순한 금액이 아니라,
 *  메뉴별 상세 내역 + 세금/팁/할인 분배 + 환율 변환까지
 *  투명하게 보여줍니다. 참가자가 '왜 이 금액인지' 이해할 수 있습니다."
 */
data class SplitResult(

    /**
     * 참가자 고유 ID
     * - Participant.id와 동일한 값입니다.
     * - UI에서 참가자 정보와 매칭할 때 사용합니다.
     */
    val participantId: String,

    /**
     * 참가자 이름
     * - 결과 화면에서 바로 표시할 수 있도록 이름을 포함합니다.
     * - 별도의 Participant 조회 없이 결과만으로 UI를 구성할 수 있습니다.
     */
    val participantName: String,

    /**
     * 메뉴별 상세 분배 내역
     * - 이 참가자에게 배정된 각 메뉴의 원래 가격, 분배 인원, 본인 몫을 보여줍니다.
     * - UI에서 "상세 보기"를 눌렀을 때 펼쳐지는 리스트입니다.
     */
    val menuBreakdown: List<MenuCharge>,

    /**
     * 개인 소계 (세금/팁/할인 적용 전)
     * - 이 참가자에게 배정된 메뉴들의 본인 몫 합계입니다.
     * - 가중 분배 비율(myRatio) 계산의 분자가 됩니다.
     * - 공식: subtotal = SUM(각 배정 메뉴의 price / 해당 메뉴의 분배 인원수)
     */
    val subtotal: Double,

    /**
     * 세금 분배 금액
     * - 전체 세금에서 이 참가자의 소계 비율만큼 분배된 금액입니다.
     * - 공식: taxShare = 전체세금 * (내 소계 / 전체 소계)
     */
    val taxShare: Double,

    /**
     * 팁 분배 금액
     * - 전체 팁에서 이 참가자의 소계 비율만큼 분배된 금액입니다.
     * - 공식: tipShare = 전체팁 * (내 소계 / 전체 소계)
     * - 국내 모드에서는 0.0입니다.
     */
    val tipShare: Double,

    /**
     * 할인 분배 금액
     * - 전체 할인에서 이 참가자의 소계 비율만큼 분배된 금액입니다.
     * - 공식: discountShare = 전체할인 * (내 소계 / 전체 소계)
     * - 최종 금액에서 차감(마이너스)됩니다.
     * - 기본값 0.0 (할인 없음)
     */
    val discountShare: Double = 0.0,

    /**
     * 원본 통화 기준 최종 금액
     * - 공식: totalInOriginalCurrency = subtotal + taxShare + tipShare - discountShare
     * - 영수증 통화가 KRW이면 이 값이 곧 최종 금액입니다.
     * - 해외 통화이면 여기에 환율을 곱하고 카드 수수료를 더해야 합니다.
     */
    val totalInOriginalCurrency: Double,

    /**
     * 적용된 환율 (해외 영수증인 경우)
     * - 예: USD → KRW 환율이 1,350.0이면 exchangeRate = 1350.0
     * - 국내 영수증이면 null입니다.
     * - UI에서 "적용 환율: 1 USD = ₩1,350" 형태로 표시합니다.
     */
    val exchangeRate: Double? = null,

    /**
     * 해외 카드 결제 수수료 (%, 해외 영수증인 경우)
     * - 일반적으로 1.0~1.5% 수준입니다.
     * - 환율 변환 후 이 비율만큼 추가됩니다.
     * - 국내 영수증이면 null입니다.
     * - UI에서 "카드 수수료(1%): +₩135" 형태로 표시합니다.
     */
    val cardFeePercent: Double? = null,

    /**
     * 최종 원화(KRW) 금액 (올림 처리됨)
     *
     * [계산 공식]
     * - 국내: totalInKRW = totalInOriginalCurrency (변환 없음)
     * - 해외: totalInKRW = ceil(totalInOriginalCurrency * exchangeRate * (1 + cardFeePercent/100))
     *
     * [올림 처리 이유]
     * - 한국 원화는 소수점이 없으므로 올림하여 정수로 만듭니다.
     * - 올림을 사용하는 이유: 내림하면 전체 합산 시 부족분이 발생할 수 있기 때문입니다.
     *
     * [발표 포인트]
     * "카카오톡으로 '현수야 15,234원 보내줘'라고 할 때,
     *  소수점이 있으면 불편하므로 올림 처리하여 깔끔한 정수를 제공합니다."
     */
    val totalInKRW: Double
)

/**
 * ========================================================================
 * MenuCharge - 개별 메뉴의 분배 상세 정보
 * ========================================================================
 *
 * SplitResult의 menuBreakdown에 포함되는 단위 데이터입니다.
 * "이 참가자가 특정 메뉴에 대해 얼마를 내야 하는가"를 나타냅니다.
 *
 * [예시]
 * - 피자(30,000원)를 3명이 나눠 먹은 경우:
 *   MenuCharge(menuName="피자", originalPrice=30000.0, splitCount=3, myShare=10000.0)
 * - 스테이크(25,000원)를 혼자 먹은 경우:
 *   MenuCharge(menuName="스테이크", originalPrice=25000.0, splitCount=1, myShare=25000.0)
 */
data class MenuCharge(

    /**
     * 메뉴 이름
     * - MenuItem.name과 동일한 값입니다.
     * - UI에서 상세 내역 표시 시 사용됩니다.
     */
    val menuName: String,

    /**
     * 메뉴 원래 가격
     * - 분배 전 전체 가격입니다.
     * - UI에서 "(원래 가격 / 분배 인원 = 내 몫)" 형태로 표시할 때 사용합니다.
     */
    val originalPrice: Double,

    /**
     * 이 메뉴를 나눠 먹는 총 인원수
     * - MenuItem.assignedTo.size와 동일합니다.
     * - 1이면 혼자 먹은 메뉴, 2 이상이면 공동 메뉴입니다.
     */
    val splitCount: Int,

    /**
     * 이 참가자의 실제 부담 금액
     * - 공식: myShare = originalPrice / splitCount
     * - 이 값들의 합이 SplitResult.subtotal이 됩니다.
     */
    val myShare: Double
)
