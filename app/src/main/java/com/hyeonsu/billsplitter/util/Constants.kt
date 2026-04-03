package com.hyeonsu.billsplitter.util

/**
 * ========================================================================
 * Constants — 앱 전역 상수 관리
 * ========================================================================
 *
 * [발표 포인트]
 * 하드코딩된 값들을 한 곳에서 관리하면 유지보수성이 높아집니다.
 * 값을 변경할 때 여러 파일을 찾아다닐 필요 없이 이 파일만 수정하면 됩니다.
 *
 * 카테고리별로 상수를 분리하여 가독성을 높였습니다.
 */
object Constants {

    // ── 네트워크 설정 ──
    object Network {
        /** 환율 API 베이스 URL (open.er-api.com) */
        const val EXCHANGE_RATE_BASE_URL = "https://open.er-api.com/"
        /** Gemini AI API 베이스 URL */
        const val GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/"
        /** HTTP 연결 타임아웃 (초) */
        const val CONNECT_TIMEOUT_SECONDS = 10L
        /** HTTP 읽기 타임아웃 (초) */
        const val READ_TIMEOUT_SECONDS = 10L
    }

    // ── 환율 캐시 설정 ──
    object ExchangeRate {
        /** 캐시 유효 시간: 30분 (밀리초) */
        const val CACHE_DURATION_MS = 30 * 60 * 1000L
        /** 오프라인 Fallback 환율 (2024년 기준 근사값) */
        val FALLBACK_RATES_TO_KRW = mapOf(
            "USD" to 1380.0,
            "JPY" to 9.2,
            "EUR" to 1500.0
        )
    }

    // ── OpenCV 이미지 전처리 파라미터 ──
    object ImageProcessing {
        /** 가우시안 블러 커널 크기 (홀수, 영수증 텍스트에 적합한 균형점) */
        const val GAUSSIAN_BLUR_KERNEL_SIZE = 5.0
        /** Canny 엣지 검출 하한 임계값 */
        const val CANNY_LOWER_THRESHOLD = 75.0
        /** Canny 엣지 검출 상한 임계값 */
        const val CANNY_UPPER_THRESHOLD = 200.0
        /** 적응형 이진화 최대값 (백색) */
        const val ADAPTIVE_THRESHOLD_MAX = 255.0
        /** 적응형 이진화 블록 크기 (주변 픽셀 참조 범위) */
        const val ADAPTIVE_THRESHOLD_BLOCK_SIZE = 15
        /** 적응형 이진화 C 상수 (가중 평균에서 뺄 값) */
        const val ADAPTIVE_THRESHOLD_C = 10.0
        /** 윤곽 근사화 epsilon 비율 (둘레의 2%) */
        const val CONTOUR_APPROX_EPSILON_RATIO = 0.02
        /** 영수증 인식 최소 면적 비율 (이미지의 10% 이상) */
        const val MIN_CONTOUR_AREA_RATIO = 0.1
    }

    // ── AI 파싱 설정 ──
    object Parsing {
        /** Regex 파싱 성공 판단 최소 메뉴 개수 */
        const val MIN_ITEMS_THRESHOLD = 2
        /** LLM 결과 사용 최소 신뢰도 */
        const val LLM_CONFIDENCE_THRESHOLD = 0.7
        /** 합계 불일치 허용 오차 (5%) */
        const val TOTAL_MISMATCH_THRESHOLD = 0.05
    }

    // ── 로컬 저장소 ──
    object Storage {
        /** Room 데이터베이스 파일명 */
        const val DATABASE_NAME = "billsplitter_db"
        /** SharedPreferences 파일명 */
        const val PREFERENCES_NAME = "billsplitter_prefs"
    }
}
