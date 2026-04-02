package com.hyeonsu.billsplitter.data.repository

/*
 * ============================================================================
 *  OcrRepositoryImpl.kt — ML Kit 기반 OCR 구현체
 * ============================================================================
 *
 *  [클래스 개요]
 *  영수증 이미지를 텍스트로 변환하는 핵심 구현체이다.
 *  Google ML Kit Text Recognition 라이브러리를 사용하여
 *  on-device OCR(기기 내 광학 문자 인식)을 수행한다.
 *
 *  [기술적 의미]
 *  - on-device OCR이므로 네트워크 없이 동작한다.
 *    → 해외 여행 중 데이터 로밍이 없어도 영수증 스캔이 가능하다.
 *    → 사용자의 영수증 이미지가 외부 서버로 전송되지 않아 개인정보가 보호된다.
 *  - 한국어(Korean), 일본어(Japanese), 영어(Latin) 인식기 3종을 지원한다.
 *    → 여행용 더치페이 앱의 핵심 요구사항: 다국어 영수증 처리
 *
 *  [언어별 인식기를 분리한 이유]
 *  ML Kit은 스크립트(문자 체계)별로 모델이 다르다.
 *  - Latin(영어/프랑스어 등): 기본 내장 모델
 *  - Korean(한글): 별도 한국어 모델 (com.google.mlkit:text-recognition-korean)
 *  - Japanese(일본어/한자 혼합): 별도 일본어 모델 (com.google.mlkit:text-recognition-japanese)
 *  각 모델은 해당 문자 체계에 최적화된 신경망을 사용하므로
 *  정확도를 극대화하려면 적절한 인식기를 선택해야 한다.
 *
 *  [아키텍처 패턴]
 *  Domain 레이어의 OcrRepository 인터페이스를 구현한다.
 *  Hilt @Inject를 통해 의존성 주입이 이루어지며,
 *  ViewModel에서는 인터페이스에만 의존하므로 테스트 시 Mock 교체가 가능하다.
 * ============================================================================
 */

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizerOptions
import com.hyeonsu.billsplitter.domain.repository.OcrLine
import com.hyeonsu.billsplitter.domain.repository.OcrRepository
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/**
 * ML Kit Text Recognition을 활용한 OCR 저장소 구현체.
 *
 * 카메라 또는 갤러리에서 가져온 영수증 Bitmap 이미지를 입력받아
 * 텍스트 라인 목록([OcrLine])으로 변환한다.
 *
 * @constructor Hilt가 자동으로 인스턴스를 생성한다 (무인자 생성자).
 */
class OcrRepositoryImpl @Inject constructor() : OcrRepository {

    // ── 언어별 텍스트 인식기 초기화 ──────────────────────────────────────────
    // 각 인식기는 싱글턴으로 유지하여 반복 생성 비용을 줄인다.

    /**
     * 영어(Latin 스크립트) 인식기.
     * ML Kit 기본 옵션을 사용하며, 영어·프랑스어·독일어 등
     * 라틴 문자 기반 언어를 모두 처리할 수 있다.
     */
    private val latinRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    /**
     * 한국어 인식기.
     * 한글 자모 조합과 숫자·특수문자를 함께 인식한다.
     * 한국 음식점 영수증에 최적화된 모델이다.
     */
    private val koreanRecognizer = TextRecognition.getClient(
        com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions.Builder().build()
    )

    /**
     * 일본어 인식기.
     * 히라가나·가타카나·한자 혼합 텍스트를 인식한다.
     * 일본 여행 시 이자카야·편의점 영수증 스캔에 활용된다.
     */
    private val japaneseRecognizer = TextRecognition.getClient(
        com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions.Builder().build()
    )

    /**
     * 영수증 이미지에서 텍스트를 추출한다.
     *
     * [처리 과정 - 단계별 설명]
     * 1단계: Bitmap → InputImage 변환
     *   - ML Kit이 요구하는 InputImage 형식으로 래핑한다.
     *   - 회전 각도 0은 이미지가 이미 올바른 방향임을 의미한다.
     *
     * 2단계: 언어에 따른 인식기 선택
     *   - "ko" → 한국어, "ja" → 일본어, 그 외 → 영어(Latin)
     *   - 사용자가 설정 화면에서 선택한 언어 코드가 전달된다.
     *
     * 3단계: OCR 수행 (process → await)
     *   - ML Kit의 process()는 Task<Text>를 반환한다.
     *   - kotlinx-coroutines-play-services의 await()로 코루틴 친화적으로 대기한다.
     *   - 내부적으로 기기의 Neural Network API 또는 CPU에서 추론이 실행된다.
     *
     * 4단계: 결과 매핑 (textBlocks → lines → OcrLine)
     *   - Text 객체는 textBlocks(문단) > lines(줄) > elements(단어) 계층 구조이다.
     *   - 영수증의 각 줄(메뉴명, 가격 등)을 개별 OcrLine으로 변환한다.
     *   - boundingBox: 줄의 위치 좌표 (나중에 UI에서 하이라이트 표시에 사용)
     *   - confidence: 인식 신뢰도 (0.0 ~ 1.0, 낮으면 사용자 확인 요청)
     *
     * 5단계: 에러 처리
     *   - 이미지가 손상되었거나 인식 불가 시 빈 리스트를 반환한다.
     *   - 호출하는 쪽(ViewModel)에서 빈 리스트를 감지하고 사용자에게 재촬영을 안내한다.
     *
     * @param bitmap 영수증 이미지 (카메라/갤러리에서 획득)
     * @param language 인식 언어 코드 ("ko", "ja", "en" 등)
     * @return 인식된 텍스트 라인 목록. 실패 시 빈 리스트.
     */
    override suspend fun extractText(bitmap: Bitmap, language: String): List<OcrLine> {
        // 1단계: Bitmap을 ML Kit InputImage로 변환 (회전 각도 0 = 정방향)
        val image = InputImage.fromBitmap(bitmap, 0)

        // 2단계: 전달된 언어 코드에 맞는 인식기를 선택
        val recognizer = when (language) {
            "ko" -> koreanRecognizer   // 한국어 영수증
            "ja" -> japaneseRecognizer // 일본어 영수증
            else -> latinRecognizer    // 영어 및 기타 라틴 문자 영수증
        }

        return try {
            // 3단계: OCR 비동기 실행 후 코루틴으로 결과 대기
            val result = recognizer.process(image).await()

            // 4단계: textBlocks(문단) → lines(줄) 평탄화 후 OcrLine 도메인 모델로 변환
            result.textBlocks.flatMap { block ->
                block.lines.map { line ->
                    OcrLine(
                        text = line.text,                      // 인식된 텍스트 (예: "아메리카노 4,500")
                        boundingBox = line.boundingBox,        // 텍스트 영역의 좌표 (Rect)
                        confidence = line.confidence ?: 0f     // 신뢰도 (null이면 0으로 대체)
                    )
                }
            }
        } catch (e: Exception) {
            // 5단계: 에러 발생 시 빈 리스트 반환 → ViewModel에서 재촬영 안내
            emptyList()
        }
    }
}
