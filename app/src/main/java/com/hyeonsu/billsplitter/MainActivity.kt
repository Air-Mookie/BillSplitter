package com.hyeonsu.billsplitter

/**
 * ============================================================
 * 🏠 MainActivity — 앱의 단일 Activity 진입점
 * ============================================================
 *
 * Single Activity Architecture를 사용합니다.
 * Activity는 하나만 있고, 화면 전환은 Navigation Compose가 담당합니다.
 *
 * [발표 포인트]
 * - Single Activity 패턴: Google에서 권장하는 최신 아키텍처
 * - Fragment 대신 Composable 함수로 화면을 구성
 * - @AndroidEntryPoint로 Hilt DI를 Activity에 연결
 * ============================================================
 */

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.navigation.compose.rememberNavController
import com.hyeonsu.billsplitter.presentation.navigation.BillSplitterNavGraph
import com.hyeonsu.billsplitter.presentation.theme.BillSplitterTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * 앱의 유일한 Activity.
 * Hilt DI 주입을 받고, Compose UI를 세팅합니다.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Edge-to-Edge: 상태바/네비게이션바 영역까지 콘텐츠 확장
        enableEdgeToEdge()

        // Jetpack Compose로 UI 세팅
        setContent {
            // Step 1: 앱 테마 적용 (라이트/다크 + Dynamic Color)
            BillSplitterTheme {
                // Step 2: 전체 화면을 감싸는 Surface (배경색 적용)
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    // Step 3: Navigation Controller 생성
                    val navController = rememberNavController()

                    // Step 4: Navigation Graph로 화면 전환 관리
                    // 홈 → 카메라 → OCR → 배분 → 결과 → 히스토리
                    BillSplitterNavGraph(navController = navController)
                }
            }
        }
    }
}
