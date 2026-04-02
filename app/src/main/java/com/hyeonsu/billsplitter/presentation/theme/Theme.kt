package com.hyeonsu.billsplitter.presentation.theme

/**
 * ============================================================
 * 🎨 BillSplitter 테마 설정
 * ============================================================
 *
 * Material3 Dynamic Color를 활용한 라이트/다크 테마 구성.
 * [발표 포인트]
 * - Material3의 Dynamic Color는 Android 12+ 에서 사용자 배경화면에
 *   맞춰 자동으로 색상 팔레트를 생성해줍니다.
 * - 다크 모드는 2026년 기준 앱 완성도의 필수 요소입니다.
 * ============================================================
 */

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// ── 커스텀 색상 정의 ──
// 라이트 테마: 밝고 깔끔한 정산 앱 느낌
private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF1A73E8),        // 구글 블루 — 신뢰감
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3E3FD),
    secondary = Color(0xFF00897B),       // 틸 — 금액 강조
    tertiary = Color(0xFFE94560),        // 레드 — 최종 금액 포인트
    background = Color(0xFFF8F9FA),
    surface = Color.White,
    surfaceVariant = Color(0xFFF1F3F4),
    error = Color(0xFFDC3545)
)

// 다크 테마: 눈 편한 어두운 배경
private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF8AB4F8),
    onPrimary = Color(0xFF003B73),
    primaryContainer = Color(0xFF004A8F),
    secondary = Color(0xFF4DB6AC),
    tertiary = Color(0xFFF06292),
    background = Color(0xFF121212),
    surface = Color(0xFF1E1E1E),
    surfaceVariant = Color(0xFF2D2D2D),
    error = Color(0xFFCF6679)
)

/**
 * BillSplitter 앱의 메인 테마.
 *
 * @param darkTheme    다크 모드 여부 (기본값: 시스템 설정 따름)
 * @param dynamicColor Android 12+ Dynamic Color 사용 여부
 * @param content      테마 안에 렌더링될 UI 콘텐츠
 */
@Composable
fun BillSplitterTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    // Step 1: 색상 스킴 결정
    // - Android 12 이상이고 dynamicColor가 true면 → 시스템 Dynamic Color 사용
    // - 아니면 → 우리가 정의한 커스텀 색상 사용
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context)
            else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    // Step 2: 상태바 색상을 테마에 맞춤 (몰입감 있는 UI)
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.primary.toArgb()
            WindowCompat.getInsetsController(window, view)
                .isAppearanceLightStatusBars = !darkTheme
        }
    }

    // Step 3: MaterialTheme 적용
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography(),  // 기본 Material3 타이포그래피 사용
        content = content
    )
}
