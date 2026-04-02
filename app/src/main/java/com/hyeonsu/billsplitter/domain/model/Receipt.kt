package com.hyeonsu.billsplitter.domain.model

/**
 * ========================================================================
 * Receipt - OCR로 인식된 영수증 전체 정보를 담는 도메인 모델
 * ========================================================================
 *
 * 카메라로 촬영한 영수증을 OCR 처리한 후,
 * 파싱된 결과를 이 데이터 클래스에 구조화하여 저장합니다.
 *
 * [데이터 흐름]
 * 카메라 촬영 → Bitmap → OCR(ML Kit) → 텍스트 라인들 → 정규표현식 파싱 → Receipt 객체
 *
 * [국내/해외 모드 차이]
 * - 국내(KRW): 세금이 가격에 포함, 할인 금액 존재 가능, 팁 없음
 * - 해외(USD 등): 세금 별도, 팁 추가, 할인 거의 없음
 * - 이 모델은 두 모드를 모두 유연하게 지원합니다.
 *
 * [발표 포인트]
 * "하나의 Receipt 모델로 국내/해외 영수증을 모두 처리할 수 있도록
 *  nullable 필드와 기본값을 활용하여 설계했습니다."
 */
data class Receipt(

    /**
     * 영수증 고유 식별자
     * - UUID로 자동 생성됩니다.
     * - Room DB 저장 시 Primary Key로 사용됩니다.
     */
    val id: String = java.util.UUID.randomUUID().toString(),

    /**
     * OCR로 인식된 메뉴 아이템 리스트
     * - 영수증에 표시된 각 메뉴를 MenuItem 객체로 변환한 결과입니다.
     * - 정규표현식 파싱 엔진(ReceiptParser)이 텍스트에서 메뉴명과 가격을 추출합니다.
     */
    val menuItems: List<MenuItem>,

    /**
     * 소계 (세금/팁/할인 적용 전 메뉴 합계)
     * - menuItems의 (price * quantity)를 모두 합산한 금액입니다.
     * - 세금, 팁, 할인의 가중 분배 비율 계산의 기준이 됩니다.
     */
    val subtotal: Double,

    /**
     * 세금 금액
     * - 해외 영수증: 별도 표시된 Tax 금액 (예: Sales Tax $2.50)
     * - 국내 영수증: 부가세가 가격에 포함되어 있으므로 0.0인 경우가 많음
     * - 가중 분배 시 개인 소계 비율에 따라 분배됩니다.
     */
    val taxAmount: Double,

    /**
     * 할인 금액 (주로 국내 모드에서 사용)
     * - 쿠폰, 멤버십 할인 등으로 차감되는 금액입니다.
     * - 예: "할인 -3,000원", "쿠폰적용 -5,000원"
     * - 가중 분배 시 개인 소계 비율에 따라 차감됩니다.
     * - 기본값 0.0 (할인 없음)
     */
    val discountAmount: Double = 0.0,

    /**
     * 팁 비율 (%) - 사용자가 직접 입력하는 경우
     * - 예: 15.0 → 15% 팁
     * - null이면 비율 기반 팁 계산을 하지 않습니다.
     * - 해외 모드에서 주로 사용됩니다.
     */
    val tipPercent: Double? = null,

    /**
     * 팁 금액 (절대값) - 영수증에 이미 포함된 경우
     * - 예: "Tip: $5.00" → tipAmount = 5.0
     * - tipPercent와 tipAmount 중 하나만 사용됩니다.
     * - null이면 팁 금액이 영수증에 포함되지 않은 상태입니다.
     */
    val tipAmount: Double? = null,

    /**
     * 최종 합계 금액
     * - 영수증 하단에 표시된 최종 결제 금액입니다.
     * - 검증용으로 사용: (소계 + 세금 + 팁 - 할인)과 비교하여 파싱 정확도를 확인합니다.
     */
    val totalAmount: Double,

    /**
     * 영수증의 통화
     * - OCR에서 통화 기호(₩, $, ¥, EUR)를 감지하여 자동 설정됩니다.
     * - 환율 변환 시 "from" 통화로 사용됩니다.
     * - Currency enum 참조
     */
    val currency: Currency,

    /**
     * OCR 원본 텍스트 라인 리스트
     * - ML Kit에서 추출한 가공 전 텍스트를 보존합니다.
     * - 디버깅 및 사용자 확인용으로 활용됩니다.
     * - 사용자가 OCR 인식 결과를 확인하고 수정할 수 있는 근거 데이터입니다.
     */
    val rawOcrLines: List<String>,

    /**
     * 영수증 생성 시각 (Unix timestamp, 밀리초)
     * - 정산 이력 조회 시 시간순 정렬에 사용됩니다.
     * - 기본값은 현재 시각입니다.
     */
    val createdAt: Long = System.currentTimeMillis()
)
