package com.hyeonsu.billsplitter.domain.model

/**
 * ========================================================================
 * ExpenseCategory — 지출 카테고리 열거형
 * ========================================================================
 *
 * [발표 포인트]
 * 기존 가계부 앱은 "총액"만 기록합니다.
 * BillSplitter는 영수증의 개별 품목을 자동으로 카테고리 분류하여
 * "편의점 음료에 월 5만원" 같은 품목 단위 인사이트를 제공합니다.
 *
 * [카테고리 설계 원칙]
 * - 일상 소비의 80%를 커버하는 8개 핵심 카테고리
 * - 한글 라벨 + 이모지 아이콘으로 직관적 UI
 * - 컬러 코드로 차트 시각화에 즉시 활용 가능
 *
 * @param label 한글 표시명 (UI에 직접 사용)
 * @param icon  이모지 아이콘 (차트/리스트에서 시각적 구분)
 * @param colorHex 차트 색상 코드 (MPAndroidChart 연동)
 */
enum class ExpenseCategory(
    val label: String,
    val icon: String,
    val colorHex: String
) {
    FOOD("식비", "\uD83C\uDF5A", "#FF6B6B"),           // 식당, 배달, 식료품
    CAFE("카페/음료", "\u2615", "#FFA94D"),              // 커피, 음료, 디저트
    TRANSPORT("교통", "\uD83D\uDE8C", "#51CF66"),       // 택시, 버스, 지하철, 주유
    SHOPPING("쇼핑", "\uD83D\uDECD\uFE0F", "#339AF0"),  // 의류, 잡화, 온라인
    LIVING("생활", "\uD83C\uDFE0", "#845EF7"),           // 마트, 편의점, 생필품
    ENTERTAINMENT("여가", "\uD83C\uDFAC", "#F06595"),    // 영화, 게임, 취미
    HEALTH("건강/의료", "\uD83C\uDFE5", "#20C997"),      // 병원, 약국, 헬스
    OTHER("기타", "\uD83D\uDCCB", "#868E96");            // 분류 불가 항목

    companion object {
        /** label로 카테고리를 찾습니다 (없으면 OTHER) */
        fun fromLabel(label: String): ExpenseCategory =
            entries.find { it.label == label } ?: OTHER
    }
}
