package com.hyeonsu.billsplitter.domain.repository

import android.graphics.Bitmap

/**
 * ========================================================================
 * OcrRepository - OCR(광학 문자 인식) 추상화 인터페이스
 * ========================================================================
 *
 * ML Kit Text Recognition을 추상화하는 Repository 인터페이스입니다.
 *
 * [Clean Architecture 설계 원칙]
 * - Domain 레이어는 구체적인 구현(ML Kit, Tesseract 등)을 알지 못합니다.
 * - 이 인터페이스만 정의하고, 실제 구현은 Data 레이어에서 합니다.
 * - 이를 통해 OCR 엔진을 교체해도 Domain/Presentation 레이어는 변경이 없습니다.
 *
 * [의존성 역전 원칙 (DIP)]
 * - 상위 모듈(Domain)이 하위 모듈(Data)에 의존하지 않고,
 *   추상화(인터페이스)에 의존합니다.
 * - Hilt(DI)를 통해 런타임에 구현체가 주입됩니다.
 *
 * [구현체 위치]
 * - data/repository/OcrRepositoryImpl.kt (ML Kit 사용)
 *
 * [발표 포인트]
 * "Domain 레이어에서 인터페이스만 정의하고,
 *  Data 레이어에서 ML Kit으로 구현합니다.
 *  만약 나중에 Tesseract로 교체하더라도
 *  이 인터페이스를 구현하는 새 클래스만 만들면 됩니다.
 *  이것이 Clean Architecture의 핵심인 '의존성 역전 원칙'입니다."
 */
interface OcrRepository {

    /**
     * 비트맵 이미지에서 텍스트를 추출합니다.
     *
     * [처리 흐름]
     * 1. 카메라 또는 갤러리에서 가져온 Bitmap을 입력받습니다.
     * 2. ML Kit Text Recognition API를 호출하여 텍스트를 인식합니다.
     * 3. 인식된 각 텍스트 라인을 OcrLine 객체로 변환하여 반환합니다.
     *
     * @param bitmap 영수증 이미지 비트맵
     * @param language 인식 언어 (기본값: "ko" 한국어)
     *                 - "ko": 한국어 (국내 영수증)
     *                 - "en": 영어 (해외 영수증)
     *                 - "ja": 일본어 (일본 영수증)
     * @return 인식된 텍스트 라인 리스트 (위에서 아래 순서)
     *
     * [suspend 함수인 이유]
     * - ML Kit OCR 처리는 비동기 작업이므로 코루틴을 사용합니다.
     * - UI 스레드를 차단하지 않고 백그라운드에서 처리합니다.
     */
    suspend fun extractText(bitmap: Bitmap, language: String = "ko"): List<OcrLine>
}

/**
 * ========================================================================
 * OcrLine - OCR로 인식된 텍스트 한 줄의 정보
 * ========================================================================
 *
 * ML Kit에서 반환하는 텍스트 블록의 각 라인을 표현합니다.
 * 텍스트 내용뿐만 아니라 위치 정보와 신뢰도도 포함합니다.
 *
 * [활용 예시]
 * - text = "치즈버거    12,900원"
 * - boundingBox = Rect(10, 200, 350, 230) → 영수증에서의 위치
 * - confidence = 0.95f → 95% 신뢰도
 */
data class OcrLine(

    /**
     * 인식된 텍스트 내용
     * - 영수증의 한 줄에 해당하는 텍스트입니다.
     * - 정규표현식 파싱 엔진(ReceiptParser)의 입력으로 사용됩니다.
     * - 예: "치즈버거    12,900원", "소계: 45,800원"
     */
    val text: String,

    /**
     * 텍스트의 이미지 내 위치 (경계 상자)
     * - 영수증 이미지에서 이 텍스트가 어디에 있는지를 나타냅니다.
     * - null일 수 있습니다 (위치 정보가 없는 경우).
     * - 향후 UI에서 영수증 이미지 위에 인식 결과를 오버레이할 때 사용할 수 있습니다.
     */
    val boundingBox: android.graphics.Rect? = null,

    /**
     * OCR 인식 신뢰도 (0.0 ~ 1.0)
     * - ML Kit이 반환하는 텍스트 인식 정확도입니다.
     * - 1.0에 가까울수록 정확하게 인식된 것입니다.
     * - 낮은 신뢰도의 라인은 사용자에게 확인을 요청할 수 있습니다.
     * - 예: 0.3 이하면 "이 부분을 확인해주세요" 경고 표시
     */
    val confidence: Float
)
