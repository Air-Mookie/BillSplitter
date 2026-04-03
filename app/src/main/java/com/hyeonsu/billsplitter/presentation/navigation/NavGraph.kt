package com.hyeonsu.billsplitter.presentation.navigation

/**
 * ============================================================
 * 🧭 Navigation Graph — 화면 전환 경로 정의
 * ============================================================
 *
 * Jetpack Navigation Compose를 사용한 화면 전환 관리.
 *
 * [화면 흐름]
 *   홈 → 카메라 → OCR 결과 → 참가자+드래그앤드롭 → 최종 결과
 *                                                  ↓
 *   홈 ← ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ 히스토리 ← ─ ─ ─ ─ ┘
 *
 * [발표 포인트]
 * - Sealed class로 Route를 타입 안전하게 관리
 * - 각 화면 간 데이터 전달은 NavBackStackEntry의 arguments 활용
 * ============================================================
 */

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.hyeonsu.billsplitter.presentation.budget.BudgetScreen
import com.hyeonsu.billsplitter.presentation.camera.CameraScreen
import com.hyeonsu.billsplitter.presentation.history.HistoryScreen
import com.hyeonsu.billsplitter.presentation.home.HomeScreen
import com.hyeonsu.billsplitter.presentation.ocrresult.OcrResultScreen
import com.hyeonsu.billsplitter.presentation.result.ResultScreen
import com.hyeonsu.billsplitter.presentation.split.SplitScreen

/**
 * 앱 내 화면 경로를 정의하는 sealed class.
 * 문자열 route 대신 타입 안전한 객체로 관리하여 오타 방지.
 */
sealed class Screen(val route: String) {
    /** 홈 화면 — 새 정산 시작 or 히스토리 조회 */
    object Home : Screen("home")

    /** 카메라 화면 — 영수증 촬영 or 갤러리 선택 */
    object Camera : Screen("camera")

    /** OCR 결과 확인 — 인식된 메뉴/가격 리스트, 수동 보정 가능 */
    object OcrResult : Screen("ocr_result")

    /** 드래그 앤 드롭 배분 — 참가자에게 메뉴 할당 */
    object Split : Screen("split")

    /** 최종 결과 — 가중 분배 계산 결과 + 공유 */
    object Result : Screen("result")

    /** 가계부 — 월별 지출 시각화 + 카테고리 분석 */
    object Budget : Screen("budget")

    /** 정산 히스토리 — 과거 기록 리스트 */
    object History : Screen("history")

    /** 히스토리 상세 — 특정 정산 기록의 상세 내역 */
    object HistoryDetail : Screen("history/{receiptId}") {
        fun createRoute(receiptId: String) = "history/$receiptId"
    }
}

/**
 * 앱의 전체 Navigation Graph를 구성합니다.
 *
 * @param navController 화면 전환을 제어하는 NavController
 */
@Composable
fun BillSplitterNavGraph(navController: NavHostController) {
    NavHost(
        navController = navController,
        startDestination = Screen.Home.route  // 시작 화면: 홈
    ) {
        // ── [1] 홈 화면 ──
        composable(Screen.Home.route) {
            HomeScreen(
                onStartNewSplit = {
                    // "새 정산" 버튼 → 카메라 화면으로 이동
                    navController.navigate(Screen.Camera.route)
                },
                onViewHistory = {
                    // "정산 히스토리" → 히스토리 리스트로 이동
                    navController.navigate(Screen.History.route)
                },
                onViewBudget = {
                    // "가계부" → 월별 지출 시각화 화면으로 이동
                    navController.navigate(Screen.Budget.route)
                }
            )
        }

        // ── [2] 카메라 촬영 ──
        composable(Screen.Camera.route) {
            CameraScreen(
                onImageCaptured = {
                    // 촬영/갤러리 선택 완료 → OCR 결과 화면으로
                    navController.navigate(Screen.OcrResult.route)
                },
                onBack = { navController.popBackStack() }
            )
        }

        // ── [3] OCR 결과 확인 & 수동 보정 ──
        composable(Screen.OcrResult.route) {
            OcrResultScreen(
                onConfirm = {
                    // "정산 시작" 버튼 → 드래그앤드롭 화면으로
                    navController.navigate(Screen.Split.route)
                },
                onBack = { navController.popBackStack() }
            )
        }

        // ── [4] 참가자 설정 + 드래그 앤 드롭 배분 ──
        composable(Screen.Split.route) {
            SplitScreen(
                onCalculate = {
                    // "계산하기" 버튼 → 최종 결과 화면으로
                    navController.navigate(Screen.Result.route)
                },
                onBack = { navController.popBackStack() }
            )
        }

        // ── [5] 최종 결과 ──
        composable(Screen.Result.route) {
            ResultScreen(
                onSaveAndGoHome = {
                    // 저장 후 홈으로 (중간 화면 스택 모두 제거)
                    navController.navigate(Screen.Home.route) {
                        popUpTo(Screen.Home.route) { inclusive = true }
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }

        // ── [6] 가계부 (월별 지출 시각화) ──
        composable(Screen.Budget.route) {
            BudgetScreen(
                onBack = { navController.popBackStack() }
            )
        }

        // ── [7] 정산 히스토리 리스트 ──
        composable(Screen.History.route) {
            HistoryScreen(
                onReceiptClick = { receiptId ->
                    navController.navigate(Screen.HistoryDetail.createRoute(receiptId))
                },
                onBack = { navController.popBackStack() }
            )
        }

        // ── [8] 히스토리 상세 ──
        composable(
            route = Screen.HistoryDetail.route,
            arguments = listOf(
                navArgument("receiptId") { type = NavType.StringType }
            )
        ) {
            // TODO: HistoryDetailScreen 구현
            // val receiptId = it.arguments?.getString("receiptId")
        }
    }
}
