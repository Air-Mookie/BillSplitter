package com.hyeonsu.billsplitter.util

import android.content.Context
import android.content.Intent
import android.graphics.*
import android.net.Uri
import androidx.core.content.FileProvider
import com.hyeonsu.billsplitter.domain.model.SplitResult
import java.io.File
import java.io.FileOutputStream

/**
 * ImageShareHelper — 정산 결과 이미지 생성 및 공유 헬퍼
 *
 * [발표 포인트]
 * 이 클래스는 정산 결과를 카드 형태의 이미지로 렌더링하여
 * 카카오톡, 문자메시지 등으로 공유하는 기능을 담당합니다.
 *
 * 왜 이미지 공유인가?
 * → 정산 결과를 텍스트로 보내면 가독성이 떨어집니다.
 * → 카드 형태의 이미지로 렌더링하면 한눈에 누가 얼마를 내야 하는지 파악 가능합니다.
 * → 카카오톡 등 메신저에서 이미지 미리보기가 지원되어 UX가 좋습니다.
 *
 * 기술 스택:
 * → Android Canvas API: 2D 그래픽 렌더링 (Bitmap + Canvas + Paint)
 * → FileProvider: 앱 간 안전한 파일 공유 (content:// URI 생성)
 * → Intent.ACTION_SEND: 시스템 공유 시트(share sheet)를 통한 앱 간 공유
 *
 * 설계 특징:
 * → object 싱글톤으로 상태 없이 동작합니다
 * → createShareImage()로 이미지 생성, shareImage()로 공유를 분리하여
 *   단일 책임 원칙(SRP)을 준수합니다
 */
object ImageShareHelper {

    // ──────────────────────────────────────────────────────────
    // 카드 레이아웃 상수 정의
    // ──────────────────────────────────────────────────────────

    /**
     * 카드 이미지의 가로 너비 (픽셀)
     * → 1080px은 Full HD 해상도 기준으로 대부분의 디바이스에서 선명하게 보입니다
     */
    private const val CARD_WIDTH = 1080

    /**
     * 카드 내부 여백 (픽셀)
     * → 좌우상하 60px 여백으로 텍스트가 가장자리에 붙지 않게 합니다
     */
    private const val CARD_PADDING = 60

    /**
     * 한 줄의 높이 (픽셀)
     * → 각 텍스트 라인 사이의 간격입니다
     */
    private const val LINE_HEIGHT = 50

    // ──────────────────────────────────────────────────────────
    // 이미지 생성 함수
    // ──────────────────────────────────────────────────────────

    /**
     * 정산 결과 리스트를 카드 형태의 이미지로 렌더링하고 URI를 반환합니다.
     *
     * [발표 포인트]
     * 이 함수는 ImageShareHelper의 핵심 함수로, Android Canvas API를 사용하여
     * 정산 결과를 시각적으로 보기 좋은 카드 이미지로 변환합니다.
     *
     * 렌더링 순서:
     *   1) 카드 높이 계산 → 참여자 수와 메뉴 수에 따라 동적 조절
     *   2) 비트맵 + 캔버스 생성 → 그리기 표면 준비
     *   3) 배경 그리기 → 흰색 배경
     *   4) 제목 + 구분선 그리기
     *   5) 각 참여자별 결과 그리기 (이름, 메뉴, 세금, 팁, 합계)
     *   6) 하단 워터마크 그리기
     *   7) 파일로 저장 후 URI 반환
     *
     * @param context Android Context (파일 저장에 필요)
     * @param results 정산 결과 리스트 (각 참여자별 분담 내역)
     * @param title 카드 상단에 표시할 제목 (기본값: "정산 결과")
     * @return 생성된 이미지의 URI (실패 시 null)
     */
    fun createShareImage(
        context: Context,
        results: List<SplitResult>,
        title: String = "정산 결과"
    ): Uri? {

        // Step 1: 카드 높이를 동적으로 계산합니다
        // → 참여자 수, 메뉴 수에 따라 카드 높이가 달라집니다
        val cardHeight = calculateCardHeight(results)

        // Step 2: Bitmap과 Canvas를 생성합니다
        // → Bitmap: 픽셀 데이터를 저장하는 메모리 공간
        // → Canvas: Bitmap 위에 그림을 그리는 도구
        // → ARGB_8888: 투명도(A) + 색상(RGB) 각 8비트, 최고 품질
        val bitmap = Bitmap.createBitmap(CARD_WIDTH, cardHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Step 3: 흰색 배경을 그립니다
        canvas.drawColor(Color.WHITE)

        // Step 4: Paint 객체들을 생성합니다 (텍스트 스타일 정의)
        // → titlePaint: 제목 및 참여자 이름용 (진한 남색, 48px, 볼드)
        val titlePaint = Paint().apply {
            color = Color.parseColor("#1A1A2E")  // 진한 남색
            textSize = 48f
            typeface = Typeface.DEFAULT_BOLD       // 볼드체
            isAntiAlias = true                     // 텍스트 안티앨리어싱 (부드러운 렌더링)
        }

        // → bodyPaint: 메뉴 항목 텍스트용 (짙은 회색, 36px, 일반체)
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#333333")    // 짙은 회색
            textSize = 36f
            isAntiAlias = true
        }

        // → pricePaint: 가격 텍스트용 (빨간색 계열, 36px, 볼드, 우측 정렬)
        val pricePaint = Paint().apply {
            color = Color.parseColor("#E94560")    // 포인트 빨간색
            textSize = 36f
            typeface = Typeface.DEFAULT_BOLD
            isAntiAlias = true
            textAlign = Paint.Align.RIGHT          // 우측 정렬 (가격은 오른쪽에 표시)
        }

        // Step 5: 제목을 그립니다
        var y = CARD_PADDING + 48f
        canvas.drawText("🧾 $title", CARD_PADDING.toFloat(), y, titlePaint)
        y += LINE_HEIGHT * 1.5f

        // Step 6: 구분선을 그립니다
        // → 제목 아래에 얇은 회색 선을 그어 시각적 구분을 만듭니다
        val linePaint = Paint().apply {
            color = Color.parseColor("#E0E0E0")    // 연한 회색
            strokeWidth = 2f                        // 선 두께 2px
        }
        canvas.drawLine(
            CARD_PADDING.toFloat(), y,
            (CARD_WIDTH - CARD_PADDING).toFloat(), y,
            linePaint
        )
        y += LINE_HEIGHT.toFloat()

        // Step 7: 각 참여자별 정산 결과를 그립니다
        for (result in results) {

            // Step 7-1: 참여자 이름을 그립니다
            canvas.drawText(
                "👤 ${result.participantName}",
                CARD_PADDING.toFloat(), y,
                titlePaint.apply { textSize = 40f }
            )
            y += LINE_HEIGHT.toFloat()

            // Step 7-2: 각 메뉴 항목의 분담 내역을 그립니다
            // → splitCount가 1보다 크면 "(N명)" 표시를 추가합니다
            // → 메뉴 이름은 왼쪽, 분담 금액은 오른쪽에 표시합니다
            for (menu in result.menuBreakdown) {
                val shareText = if (menu.splitCount > 1) " (${menu.splitCount}명)" else ""
                canvas.drawText(
                    "  ${menu.menuName}$shareText",
                    CARD_PADDING.toFloat(), y, bodyPaint
                )
                canvas.drawText(
                    "₩${String.format("%,.0f", menu.myShare)}",
                    (CARD_WIDTH - CARD_PADDING).toFloat(), y, pricePaint
                )
                y += LINE_HEIGHT.toFloat()
            }

            // Step 7-3: 세금 분담이 있으면 표시합니다
            if (result.taxShare > 0) {
                canvas.drawText("  세금 분담", CARD_PADDING.toFloat(), y, bodyPaint)
                canvas.drawText(
                    "₩${String.format("%,.0f", result.taxShare)}",
                    (CARD_WIDTH - CARD_PADDING).toFloat(), y, pricePaint
                )
                y += LINE_HEIGHT.toFloat()
            }

            // Step 7-4: 팁 분담이 있으면 표시합니다
            if (result.tipShare > 0) {
                canvas.drawText("  팁 분담", CARD_PADDING.toFloat(), y, bodyPaint)
                canvas.drawText(
                    "₩${String.format("%,.0f", result.tipShare)}",
                    (CARD_WIDTH - CARD_PADDING).toFloat(), y, pricePaint
                )
                y += LINE_HEIGHT.toFloat()
            }

            // Step 7-5: 해당 참여자의 합계 금액을 그립니다
            // → 구분선으로 시각적 분리 후, 합계를 강조 표시합니다
            canvas.drawLine(
                CARD_PADDING.toFloat(), y,
                (CARD_WIDTH - CARD_PADDING).toFloat(), y,
                linePaint
            )
            y += LINE_HEIGHT * 0.8f

            // → 합계 텍스트를 빨간색으로 강조합니다
            canvas.drawText(
                "  합계",
                CARD_PADDING.toFloat(), y,
                titlePaint.apply { textSize = 40f; color = Color.parseColor("#E94560") }
            )
            canvas.drawText(
                "₩${String.format("%,.0f", result.totalInKRW)}",
                (CARD_WIDTH - CARD_PADDING).toFloat(), y,
                pricePaint.apply { textSize = 44f }
            )
            y += LINE_HEIGHT * 1.5f

            // → titlePaint 색상을 원래대로 복원합니다 (다음 참여자 렌더링을 위해)
            titlePaint.color = Color.parseColor("#1A1A2E")
        }

        // Step 8: 하단에 워터마크(앱 홍보 문구)를 그립니다
        // → 가운데 정렬로 카드 하단에 작은 글씨로 표시합니다
        val watermarkPaint = Paint().apply {
            color = Color.GRAY
            textSize = 28f
            isAntiAlias = true
            textAlign = Paint.Align.CENTER         // 가운데 정렬
        }
        canvas.drawText(
            "Bill-Splitter로 정산했습니다 🧾",
            (CARD_WIDTH / 2).toFloat(), y,
            watermarkPaint
        )

        // Step 9: 비트맵을 파일로 저장하고 URI를 반환합니다
        return saveBitmapAndGetUri(context, bitmap)
    }

    // ──────────────────────────────────────────────────────────
    // 이미지 공유 함수
    // ──────────────────────────────────────────────────────────

    /**
     * 생성된 이미지 URI를 시스템 공유 시트로 전달하여 다른 앱과 공유합니다.
     *
     * [발표 포인트]
     * 이 함수는 Android의 Intent 시스템을 사용하여 다른 앱으로 이미지를 공유합니다.
     * Intent.ACTION_SEND를 사용하면 카카오톡, 메시지, 이메일 등
     * 이미지를 받을 수 있는 모든 앱이 공유 대상에 표시됩니다.
     *
     * FLAG_GRANT_READ_URI_PERMISSION:
     * → FileProvider로 생성한 URI는 기본적으로 다른 앱에서 접근할 수 없습니다.
     * → 이 플래그를 추가하면 수신 앱에 임시 읽기 권한을 부여합니다.
     *
     * @param context Android Context (Intent 실행에 필요)
     * @param uri 공유할 이미지의 URI (createShareImage()에서 반환된 값)
     */
    fun shareImage(context: Context, uri: Uri) {
        // Step 1: 공유 Intent를 생성합니다
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"                              // MIME 타입: PNG 이미지
            putExtra(Intent.EXTRA_STREAM, uri)              // 공유할 이미지 URI를 첨부합니다
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) // 수신 앱에 읽기 권한 부여
        }

        // Step 2: 공유 시트(chooser)를 띄워 사용자가 앱을 선택하게 합니다
        // → createChooser()를 사용하면 매번 앱 선택 화면이 표시됩니다
        // → "정산 결과 공유"는 공유 시트 상단에 표시되는 제목입니다
        context.startActivity(Intent.createChooser(intent, "정산 결과 공유"))
    }

    // ──────────────────────────────────────────────────────────
    // 내부 헬퍼 함수들
    // ──────────────────────────────────────────────────────────

    /**
     * 정산 결과를 기반으로 카드 이미지의 높이를 동적으로 계산합니다.
     *
     * [발표 포인트]
     * 참여자 수와 메뉴 항목 수에 따라 카드 높이가 달라져야 합니다.
     * 고정 높이를 사용하면 내용이 잘리거나 빈 공간이 생기므로,
     * 실제 내용에 맞게 동적으로 계산합니다.
     *
     * 계산 로직:
     *   기본 라인 수 = 3 (제목 1줄 + 구분선 1줄 + 워터마크 1줄)
     *   각 참여자당 = 1 (이름) + 메뉴 수 + 3 (세금/팁/합계)
     *   총 높이 = 라인 수 * LINE_HEIGHT + 상하 패딩
     *
     * @param results 정산 결과 리스트
     * @return 계산된 카드 높이 (픽셀)
     */
    private fun calculateCardHeight(results: List<SplitResult>): Int {
        var lines = 3  // 제목 + 구분선 + 워터마크
        for (result in results) {
            lines += 1 + result.menuBreakdown.size + 3  // 이름 + 메뉴들 + 세금/팁/합계
        }
        return (lines * LINE_HEIGHT + CARD_PADDING * 2)
    }

    /**
     * Bitmap을 PNG 파일로 저장하고 FileProvider URI를 반환합니다.
     *
     * [발표 포인트]
     * 이 함수는 생성된 Bitmap을 앱의 캐시 디렉토리에 PNG 파일로 저장합니다.
     *
     * 왜 캐시 디렉토리(cacheDir)를 사용하는가?
     * → 캐시 디렉토리는 시스템이 자동으로 정리할 수 있어 저장 공간 관리에 유리합니다.
     * → 영구 보관이 필요 없는 임시 공유 이미지에 적합합니다.
     *
     * 왜 FileProvider를 사용하는가?
     * → Android 7.0(API 24) 이상에서는 file:// URI 공유가 금지됩니다.
     * → FileProvider를 사용하면 content:// URI를 생성하여 안전하게 공유 가능합니다.
     * → AndroidManifest에 FileProvider와 file_paths.xml 설정이 필요합니다.
     *
     * @param context Android Context
     * @param bitmap 저장할 Bitmap 이미지
     * @return 생성된 파일의 URI (실패 시 null)
     */
    private fun saveBitmapAndGetUri(context: Context, bitmap: Bitmap): Uri? {
        return try {
            // Step 1: 캐시 디렉토리에 고유한 파일명으로 파일을 생성합니다
            // → System.currentTimeMillis()를 파일명에 포함하여 중복을 방지합니다
            val file = File(context.cacheDir, "split_result_${System.currentTimeMillis()}.png")

            // Step 2: FileOutputStream을 사용하여 Bitmap을 PNG 형식으로 저장합니다
            // → use {} 블록은 Kotlin의 자원 관리 패턴으로, 자동으로 스트림을 닫아줍니다
            // → compress()의 두 번째 파라미터 100은 최대 품질(무손실)을 의미합니다
            FileOutputStream(file).use { outputStream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
            }

            // Step 3: FileProvider를 통해 content:// URI를 생성하여 반환합니다
            // → "${context.packageName}.fileprovider"는 AndroidManifest의 authorities와 일치해야 합니다
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } catch (e: Exception) {
            // 파일 저장 또는 URI 생성 중 오류가 발생하면 null을 반환합니다
            null
        }
    }
}
