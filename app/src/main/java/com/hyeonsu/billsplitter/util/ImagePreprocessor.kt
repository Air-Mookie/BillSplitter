package com.hyeonsu.billsplitter.util

import android.graphics.Bitmap
import org.opencv.android.Utils
import org.opencv.core.*
import org.opencv.imgproc.Imgproc
import com.hyeonsu.billsplitter.util.Constants.ImageProcessing as IP
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ========================================================================
 * ImagePreprocessor — OpenCV 기반 영수증 이미지 전처리 엔진
 * ========================================================================
 *
 * ** 이 클래스는 OCR 인식률을 극대화하기 위한 컴퓨터 비전 모듈입니다. **
 *
 * [왜 전처리가 필요한가?]
 * ┌──────────────────────────────────────────────────────────────┐
 * │  전처리 없는 OCR:                                            │
 * │  → 비스듬히 찍은 영수증 → 글자가 기울어져 인식 실패           │
 * │  → 조명이 어두운 영수증 → 글자와 배경 구분 불가               │
 * │  → 노이즈가 많은 이미지 → 잡음을 글자로 오인식                │
 * │                                                              │
 * │  OpenCV 전처리 후:                                           │
 * │  → 원근 보정(Perspective Transform) → 영수증을 정면으로       │
 * │  → 적응형 이진화(Adaptive Threshold) → 선명한 흑백 이미지     │
 * │  → 노이즈 제거(Gaussian Blur) → 깨끗한 텍스트만 남김          │
 * └──────────────────────────────────────────────────────────────┘
 *
 * [전처리 파이프라인 흐름도]
 * ┌─────────┐   ┌──────────┐   ┌──────────┐   ┌──────────┐   ┌─────────┐
 * │ 원본     │→  │ 그레이   │→  │ 노이즈   │→  │ 원근     │→  │ 이진화  │
 * │ Bitmap   │   │ 스케일   │   │ 제거     │   │ 보정     │   │ 처리    │
 * └─────────┘   └──────────┘   └──────────┘   └──────────┘   └─────────┘
 *
 * [발표 포인트]
 * "OpenCV를 활용한 이미지 전처리로 OCR 인식률을 향상시켰습니다.
 *  특히 원근 보정(getPerspectiveTransform)을 통해
 *  비스듬히 찍은 영수증도 정면에서 찍은 것처럼 변환하여
 *  ML Kit OCR의 정확도를 극대화합니다."
 *
 * [기존 경험 연결]
 * "OpenCV는 이전 프로젝트에서도 사용한 경험이 있어,
 *  이번 프로젝트에서 컴퓨터 비전 기술을 자연스럽게 확장 적용했습니다."
 *
 * @constructor Hilt @Inject로 주입됩니다 (상태 없는 싱글톤)
 */
@Singleton
class ImagePreprocessor @Inject constructor() {

    /**
     * 영수증 이미지를 OCR에 최적화된 형태로 전처리합니다.
     *
     * 전처리 단계:
     * 1. Bitmap → OpenCV Mat 변환
     * 2. 그레이스케일 변환 (컬러 → 흑백)
     * 3. 가우시안 블러로 노이즈 제거
     * 4. 적응형 이진화 (Adaptive Threshold)
     * 5. 원근 보정 시도 (영수증 윤곽 감지 성공 시)
     * 6. Mat → Bitmap 변환 후 반환
     *
     * @param bitmap 카메라/갤러리에서 가져온 원본 이미지
     * @return 전처리된 이미지 (OCR 최적화)
     */
    fun preprocess(bitmap: Bitmap): Bitmap {
        // ====================================================================
        // [1단계] Bitmap → OpenCV Mat 변환
        // ====================================================================
        // - Android의 Bitmap을 OpenCV가 처리할 수 있는 Mat(행렬) 객체로 변환합니다.
        // - Mat는 이미지를 2D 행렬로 표현하는 OpenCV의 핵심 자료구조입니다.
        // - RGBA 형식(4채널)의 Mat가 생성됩니다.
        val src = Mat()
        Utils.bitmapToMat(bitmap, src)

        // ====================================================================
        // [2단계] 그레이스케일 변환
        // ====================================================================
        // - 컬러(RGBA, 4채널)를 흑백(GRAY, 1채널)으로 변환합니다.
        // - 왜? OCR은 색상 정보가 필요 없고, 밝기(명암)만으로 글자를 인식합니다.
        // - 채널 수가 줄어들어 처리 속도도 빨라집니다.
        //
        // [예시]
        // - 원본: [R=200, G=100, B=50, A=255] → 컬러 픽셀
        // - 변환 후: [Gray=130] → 밝기 값 하나로 요약
        val gray = Mat()
        Imgproc.cvtColor(src, gray, Imgproc.COLOR_RGBA2GRAY)

        // ====================================================================
        // [3단계] 가우시안 블러 — 노이즈 제거
        // ====================================================================
        // - 주변 픽셀의 가중 평균으로 이미지를 부드럽게 만듭니다.
        // - 미세한 점 노이즈(소금-후추 노이즈)를 제거하여 OCR 정확도를 높입니다.
        //
        // 파라미터 설명:
        // - Size(5.0, 5.0): 5×5 커널 크기 (홀수만 가능)
        //   → 너무 크면 글자까지 뭉개지고, 너무 작으면 노이즈가 남습니다
        //   → 5×5는 영수증 텍스트에 적합한 균형점입니다
        // - 0.0: 시그마 값 (0이면 커널 크기에서 자동 계산)
        //
        // [발표 포인트]
        // "가우시안 블러는 이미지에서 고주파 성분(노이즈)을 제거하여
        //  후속 이진화 단계에서 깨끗한 결과를 얻을 수 있게 합니다."
        val blurred = Mat()
        Imgproc.GaussianBlur(gray, blurred, Size(IP.GAUSSIAN_BLUR_KERNEL_SIZE, IP.GAUSSIAN_BLUR_KERNEL_SIZE), 0.0)

        // ====================================================================
        // [4단계] 원근 보정 시도
        // ====================================================================
        // - 영수증의 사각형 윤곽을 감지하여 정면에서 촬영한 것처럼 보정합니다.
        // - 비스듬히 찍은 영수증도 직사각형으로 변환됩니다.
        // - 윤곽 감지에 실패하면 원본 이미지를 그대로 사용합니다.
        //
        // [발표 포인트]
        // "getPerspectiveTransform은 4개의 꼭짓점 좌표를 기반으로
        //  원근 변환 행렬을 계산하여, 기울어진 영수증을 정면으로 보정합니다.
        //  이전 OpenCV 프로젝트에서 사용한 경험을 확장 적용했습니다."
        val corrected = tryPerspectiveCorrection(blurred, src) ?: blurred

        // ====================================================================
        // [5단계] 적응형 이진화 (Adaptive Threshold)
        // ====================================================================
        // - 이미지를 완전한 흑(0)과 백(255)으로 변환합니다.
        // - "적응형"인 이유: 영역별로 다른 임계값을 사용하여
        //   조명이 균일하지 않은 영수증에서도 잘 작동합니다.
        //
        // 파라미터 설명:
        // - 255: 임계값을 넘으면 이 값(백색)으로 설정
        // - ADAPTIVE_THRESH_GAUSSIAN_C: 가우시안 가중 평균으로 영역별 임계값 계산
        // - THRESH_BINARY: 이진화 타입 (흑 or 백)
        // - 15: 블록 크기 (주변 15×15 픽셀 기준으로 임계값 결정)
        //   → 영수증 글자 크기에 맞춘 값
        // - 10.0: C 상수 (가중 평균에서 뺄 값)
        //   → 값이 크면 더 많은 픽셀이 흰색이 됨
        //
        // [일반 이진화 vs 적응형 이진화]
        // 일반 이진화: 전체 이미지에 하나의 임계값 → 그림자 부분에서 글자 소실
        // 적응형 이진화: 영역별 다른 임계값 → 그림자가 있어도 글자 유지
        val binary = Mat()
        Imgproc.adaptiveThreshold(
            corrected, binary,
            IP.ADAPTIVE_THRESHOLD_MAX,
            Imgproc.ADAPTIVE_THRESH_GAUSSIAN_C,
            Imgproc.THRESH_BINARY,
            IP.ADAPTIVE_THRESHOLD_BLOCK_SIZE,
            IP.ADAPTIVE_THRESHOLD_C
        )

        // ====================================================================
        // [6단계] Mat → Bitmap 변환 후 반환
        // ====================================================================
        // - OpenCV 처리 결과(Mat)를 다시 Android Bitmap으로 변환합니다.
        // - ARGB_8888은 안드로이드 표준 비트맵 포맷 (32비트 컬러)입니다.
        // - 이 Bitmap이 ML Kit OCR에 입력됩니다.
        val resultBitmap = Bitmap.createBitmap(
            binary.cols(), binary.rows(), Bitmap.Config.ARGB_8888
        )
        Utils.matToBitmap(binary, resultBitmap)

        // 메모리 해제 — OpenCV Mat는 네이티브 메모리를 사용하므로 명시적 해제 필요
        src.release()
        gray.release()
        blurred.release()
        corrected.release()
        binary.release()

        return resultBitmap
    }

    // ========================================================================
    // 원근 보정 — 영수증 사각형 윤곽 감지 + Perspective Transform
    // ========================================================================

    /**
     * 영수증의 사각형 윤곽을 감지하고 원근 보정을 시도합니다.
     *
     * [알고리즘 흐름]
     * 1. Canny 엣지 검출 → 이미지의 윤곽선을 추출
     * 2. findContours → 윤곽선 목록을 찾기
     * 3. approxPolyDP → 다각형 근사화 (꼭짓점 수 줄이기)
     * 4. 4개의 꼭짓점을 가진 가장 큰 윤곽 → 영수증일 가능성이 높음
     * 5. getPerspectiveTransform → 원근 변환 행렬 계산
     * 6. warpPerspective → 원근 변환 적용 (직사각형으로 변환)
     *
     * [발표 포인트]
     * "Canny 엣지 + 윤곽 감지 + 원근 변환을 파이프라인으로 연결하여,
     *  비스듬히 찍은 영수증을 자동으로 보정합니다.
     *  4개의 꼭짓점이 감지되지 않으면 보정을 건너뛰어
     *  잘못된 변환으로 인한 오류를 방지합니다."
     *
     * @param gray 그레이스케일 + 블러 처리된 이미지
     * @param original 원본 컬러 이미지 (보정 적용 대상)
     * @return 보정된 그레이스케일 이미지, 실패 시 null
     */
    private fun tryPerspectiveCorrection(gray: Mat, original: Mat): Mat? {
        // Canny 엣지 검출 — 이미지에서 경계선(엣지)을 추출합니다
        // 75, 200: 하한/상한 임계값 → 이 범위의 그래디언트만 엣지로 인정
        val edges = Mat()
        Imgproc.Canny(gray, edges, IP.CANNY_LOWER_THRESHOLD, IP.CANNY_UPPER_THRESHOLD)

        // 윤곽선(Contour) 찾기
        val contours = mutableListOf<MatOfPoint>()
        val hierarchy = Mat()
        Imgproc.findContours(
            edges, contours, hierarchy,
            Imgproc.RETR_EXTERNAL,         // 최외곽 윤곽만 찾기
            Imgproc.CHAIN_APPROX_SIMPLE     // 직선 구간은 양 끝점만 저장 (메모리 절약)
        )

        // 면적 기준 내림차순 정렬 → 가장 큰 윤곽이 영수증일 가능성이 높음
        val sortedContours = contours.sortedByDescending {
            Imgproc.contourArea(it)
        }

        // 가장 큰 윤곽부터 순회하며 4각형을 찾습니다
        for (contour in sortedContours) {
            val perimeter = Imgproc.arcLength(
                MatOfPoint2f(*contour.toArray()), true
            )
            val approx = MatOfPoint2f()

            // 다각형 근사화 — 복잡한 윤곽을 단순한 다각형으로 변환
            // epsilon = 둘레의 2% → 이 정도 오차를 허용하여 꼭짓점 수를 줄임
            Imgproc.approxPolyDP(
                MatOfPoint2f(*contour.toArray()),
                approx,
                IP.CONTOUR_APPROX_EPSILON_RATIO * perimeter,
                true               // closed: 폐곡선
            )

            // 4개의 꼭짓점 = 사각형 → 영수증으로 판단
            if (approx.total() == 4L) {
                val points = approx.toArray()

                // 최소 면적 검증 — 너무 작은 사각형은 영수증이 아님
                // 전체 이미지의 10% 이상이어야 영수증으로 인정
                val area = Imgproc.contourArea(approx)
                if (area < gray.rows() * gray.cols() * IP.MIN_CONTOUR_AREA_RATIO) continue

                // 원근 변환 수행
                return applyPerspectiveTransform(gray, points)
            }
        }

        // 4각형 윤곽을 찾지 못한 경우 → 보정 없이 null 반환
        // → 호출부에서 원본 이미지를 그대로 사용합니다
        return null
    }

    /**
     * 4개의 꼭짓점을 기반으로 원근 변환을 적용합니다.
     *
     * [발표 포인트]
     * "getPerspectiveTransform은 원근 변환 행렬(3×3)을 계산하고,
     *  warpPerspective가 이 행렬을 적용하여 이미지를 변환합니다.
     *  변환 결과는 직사각형 형태의 정면 뷰가 됩니다."
     *
     * @param gray 그레이스케일 이미지
     * @param points 감지된 4개의 꼭짓점 좌표
     * @return 원근 보정된 그레이스케일 이미지
     */
    private fun applyPerspectiveTransform(gray: Mat, points: Array<Point>): Mat {
        // 꼭짓점을 시계 방향으로 정렬 (좌상 → 우상 → 우하 → 좌하)
        val sorted = orderPoints(points)

        // 변환 후 이미지의 너비/높이 계산
        val width = maxOf(
            distance(sorted[0], sorted[1]),  // 상단 변의 길이
            distance(sorted[3], sorted[2])   // 하단 변의 길이
        ).toInt()
        val height = maxOf(
            distance(sorted[0], sorted[3]),  // 좌측 변의 길이
            distance(sorted[1], sorted[2])   // 우측 변의 길이
        ).toInt()

        // 원본 좌표 (비스듬한 사각형의 꼭짓점)
        val srcPoints = MatOfPoint2f(*sorted)

        // 목표 좌표 (정면 직사각형의 꼭짓점)
        val dstPoints = MatOfPoint2f(
            Point(0.0, 0.0),                          // 좌상
            Point(width.toDouble(), 0.0),              // 우상
            Point(width.toDouble(), height.toDouble()), // 우하
            Point(0.0, height.toDouble())               // 좌하
        )

        // 3×3 원근 변환 행렬 계산
        val matrix = Imgproc.getPerspectiveTransform(srcPoints, dstPoints)

        // 원근 변환 적용 → 직사각형 정면 뷰로 변환
        val result = Mat()
        Imgproc.warpPerspective(gray, result, matrix, Size(width.toDouble(), height.toDouble()))

        return result
    }

    /**
     * 4개의 점을 시계 방향으로 정렬합니다 (좌상 → 우상 → 우하 → 좌하).
     *
     * [알고리즘]
     * - x+y 합이 가장 작은 점 = 좌상 (0,0에 가장 가까움)
     * - x+y 합이 가장 큰 점 = 우하 (가장 먼 점)
     * - x-y 차이가 가장 큰 점 = 우상 (x는 크고 y는 작음)
     * - x-y 차이가 가장 작은 점 = 좌하 (x는 작고 y는 큼)
     */
    private fun orderPoints(points: Array<Point>): Array<Point> {
        val sorted = arrayOfNulls<Point>(4)

        // x+y 합 기준으로 좌상, 우하 결정
        val sumSorted = points.sortedBy { it.x + it.y }
        sorted[0] = sumSorted.first()  // 좌상 (합이 최소)
        sorted[2] = sumSorted.last()   // 우하 (합이 최대)

        // x-y 차이 기준으로 우상, 좌하 결정
        val diffSorted = points.sortedBy { it.x - it.y }
        sorted[3] = diffSorted.first() // 좌하 (차이가 최소)
        sorted[1] = diffSorted.last()  // 우상 (차이가 최대)

        @Suppress("UNCHECKED_CAST")
        return sorted as Array<Point>
    }

    /**
     * 두 점 사이의 유클리드 거리를 계산합니다.
     * 피타고라스 정리: distance = sqrt((x2-x1)^2 + (y2-y1)^2)
     */
    private fun distance(p1: Point, p2: Point): Double {
        val dx = p2.x - p1.x
        val dy = p2.y - p1.y
        return Math.sqrt(dx * dx + dy * dy)
    }
}
