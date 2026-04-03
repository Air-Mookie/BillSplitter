package com.hyeonsu.billsplitter.presentation.budget

/**
 * ========================================================================
 * BudgetScreen — 가계부 화면 (월별 지출 시각화)
 * ========================================================================
 *
 * [발표 포인트]
 * 기존 가계부 앱은 "총액"만 보여줍니다.
 * BillSplitter 가계부는 영수증 OCR → 자동 분류 → 품목 단위 시각화로
 * "편의점 음료에 월 5만원" 같은 소비 인사이트를 제공합니다.
 *
 * [화면 구성]
 * ┌─────────────────────────────┐
 * │  ◀  2026년 4월  ▶          │  ← 월 선택 네비게이션
 * │                             │
 * │  총 지출: 432,000원         │  ← 월 총액
 * │                             │
 * │  ┌─────────────────────┐   │
 * │  │   🍕 식비  42%      │   │
 * │  │   ☕ 카페  18%      │   │  ← 카테고리별 비율 바
 * │  │   🚌 교통  12%      │   │
 * │  │   ...               │   │
 * │  └─────────────────────┘   │
 * │                             │
 * │  최근 지출 내역             │
 * │  ─────────────────────     │
 * │  🍕 김치찌개      8,000원  │  ← 품목별 내역 리스트
 * │  ☕ 아메리카노    4,500원  │
 * │  ...                       │
 * └─────────────────────────────┘
 *
 * Jetpack Compose + Material3로 구현합니다.
 * MPAndroidChart 대신 Compose Canvas로 직접 그려서
 * 외부 라이브러리 의존성을 줄이고 커스터마이징 유연성을 확보합니다.
 * ========================================================================
 */

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.hyeonsu.billsplitter.domain.model.ExpenseCategory
import com.hyeonsu.billsplitter.domain.repository.CategoryTotal
import com.hyeonsu.billsplitter.domain.repository.ExpenseRecord
import java.text.NumberFormat
import java.util.Locale

/**
 * 가계부 메인 화면 Composable.
 *
 * @param onBack 뒤로가기 콜백
 * @param viewModel Hilt가 주입하는 BudgetViewModel
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetScreen(
    onBack: () -> Unit,
    viewModel: BudgetViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val numberFormat = NumberFormat.getNumberInstance(Locale.KOREA)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("가계부", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "뒤로가기")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { paddingValues ->
        if (uiState.isLoading) {
            // 로딩 중 표시
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(vertical = 16.dp)
            ) {
                // ── [1] 월 선택 네비게이션 ──
                item {
                    MonthSelector(
                        displayMonth = uiState.displayMonth,
                        onPrevious = viewModel::goToPreviousMonth,
                        onNext = viewModel::goToNextMonth
                    )
                }

                // ── [2] 월 총 지출액 카드 ──
                item {
                    TotalExpenseCard(
                        total = uiState.monthlyTotal,
                        numberFormat = numberFormat
                    )
                }

                // ── [3] 카테고리별 지출 비율 ──
                item {
                    if (uiState.categorySummary.isNotEmpty()) {
                        CategoryBreakdownCard(
                            summary = uiState.categorySummary,
                            total = uiState.monthlyTotal,
                            numberFormat = numberFormat
                        )
                    }
                }

                // ── [4] 도넛 차트 ──
                item {
                    if (uiState.categorySummary.isNotEmpty()) {
                        DonutChartCard(summary = uiState.categorySummary, total = uiState.monthlyTotal)
                    }
                }

                // ── [5] 지출 내역 리스트 헤더 ──
                item {
                    if (uiState.expenses.isNotEmpty()) {
                        Text(
                            text = "지출 내역",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    } else {
                        // 데이터 없을 때 안내 메시지
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("📋", fontSize = 48.sp)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "이 달의 지출 내역이 없습니다",
                                    fontSize = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "영수증을 스캔하면 자동으로 기록됩니다",
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                )
                            }
                        }
                    }
                }

                // ── [6] 지출 내역 아이템들 ──
                items(
                    items = uiState.expenses,
                    key = { it.id }
                ) { expense ->
                    ExpenseItem(
                        expense = expense,
                        numberFormat = numberFormat,
                        onDelete = { viewModel.deleteExpense(expense.id) }
                    )
                }
            }
        }
    }
}

// ════════════════════════════════════════════════════════════
// 하위 Composable 컴포넌트들
// ════════════════════════════════════════════════════════════

/**
 * 월 선택 네비게이션 컴포넌트.
 * ◀ 2026년 4월 ▶ 형태로 이전/다음 월 이동 가능.
 */
@Composable
private fun MonthSelector(
    displayMonth: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrevious) {
            Icon(Icons.Default.ChevronLeft, "이전 달", modifier = Modifier.size(32.dp))
        }
        Text(
            text = displayMonth,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        IconButton(onClick = onNext) {
            Icon(Icons.Default.ChevronRight, "다음 달", modifier = Modifier.size(32.dp))
        }
    }
}

/**
 * 월 총 지출액 카드.
 * 큰 금액 텍스트로 한눈에 이번 달 지출 규모를 파악할 수 있습니다.
 */
@Composable
private fun TotalExpenseCard(total: Double, numberFormat: NumberFormat) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "총 지출",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${numberFormat.format(total.toLong())}원",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

/**
 * 카테고리별 지출 비율 카드.
 *
 * [발표 포인트]
 * 각 카테고리를 가로 바(bar)로 시각화합니다.
 * fillMaxWidth(fraction)에 비율을 넣어서 바 길이를 동적으로 조절합니다.
 * LinearProgressIndicator 대신 Box + background로 더 자유로운 커스터마이징이 가능합니다.
 */
@Composable
private fun CategoryBreakdownCard(
    summary: List<CategoryTotal>,
    total: Double,
    numberFormat: NumberFormat
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "카테고리별 지출",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )

            summary.forEach { categoryTotal ->
                val category = categoryTotal.category
                val ratio = if (total > 0) (categoryTotal.total / total).toFloat() else 0f
                val percentage = (ratio * 100).toInt()
                val color = parseColor(category.colorHex)

                Column {
                    // 카테고리명 + 금액 + 퍼센트
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${category.icon} ${category.label}",
                            fontSize = 14.sp
                        )
                        Text(
                            text = "${numberFormat.format(categoryTotal.total.toLong())}원 (${percentage}%)",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // 비율 바 — Box로 직접 그려서 커스터마이징
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                            .background(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(6.dp)
                            )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction = ratio.coerceIn(0f, 1f))
                                .height(12.dp)
                                .background(
                                    color = color,
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .animateContentSize()
                        )
                    }
                }
            }
        }
    }
}

/**
 * 도넛 차트 카드.
 *
 * [발표 포인트]
 * Compose Canvas API로 직접 도넛 차트를 그립니다.
 * MPAndroidChart 같은 외부 라이브러리 없이 순수 Compose로 구현하여
 * Compose 활용 능력을 어필할 수 있습니다.
 *
 * drawArc()로 각 카테고리의 비율만큼 호(arc)를 그리고,
 * 가운데 원을 덮어씌워 도넛 형태를 만듭니다.
 */
@Composable
private fun DonutChartCard(
    summary: List<CategoryTotal>,
    total: Double
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "지출 비율 차트",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            )

            // 도넛 차트 Canvas
            val surfaceColor = MaterialTheme.colorScheme.surface

            Canvas(
                modifier = Modifier
                    .size(200.dp)
                    .padding(8.dp)
            ) {
                val canvasSize = size.minDimension
                val radius = canvasSize / 2f
                val strokeWidth = radius * 0.35f  // 도넛 두께

                var startAngle = -90f  // 12시 방향부터 시작

                summary.forEach { categoryTotal ->
                    val sweepAngle = if (total > 0) {
                        (categoryTotal.total / total * 360f).toFloat()
                    } else 0f

                    val color = parseColor(categoryTotal.category.colorHex)

                    // 호(arc) 그리기 — stroke 스타일로 도넛 형태
                    drawArc(
                        color = color,
                        startAngle = startAngle,
                        sweepAngle = sweepAngle,
                        useCenter = false,
                        topLeft = Offset(strokeWidth / 2, strokeWidth / 2),
                        size = Size(canvasSize - strokeWidth, canvasSize - strokeWidth),
                        style = Stroke(width = strokeWidth)
                    )

                    startAngle += sweepAngle
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 범례 (Legend) — 2열 그리드
            val chunkedSummary = summary.chunked(2)
            chunkedSummary.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    row.forEach { categoryTotal ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.width(140.dp)
                        ) {
                            // 색상 원
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .background(
                                        parseColor(categoryTotal.category.colorHex),
                                        CircleShape
                                    )
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${categoryTotal.category.icon} ${categoryTotal.category.label}",
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    // 홀수 개일 때 빈 공간 채우기
                    if (row.size == 1) {
                        Spacer(modifier = Modifier.width(140.dp))
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}

/**
 * 개별 지출 내역 아이템.
 * 스와이프 삭제 대신 삭제 아이콘 버튼으로 간단하게 구현합니다.
 */
@Composable
private fun ExpenseItem(
    expense: ExpenseRecord,
    numberFormat: NumberFormat,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 카테고리 이모지
            Text(
                text = expense.category.icon,
                fontSize = 28.sp,
                modifier = Modifier.padding(end = 12.dp)
            )

            // 품목명 + 날짜
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = expense.itemName,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${expense.category.label} · ${expense.date}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 금액
            Text(
                text = "${numberFormat.format(expense.price.toLong())}원",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )

            // 삭제 버튼
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "삭제",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                )
            }
        }
    }
}

// ════════════════════════════════════════════════════════════
// 유틸리티 함수
// ════════════════════════════════════════════════════════════

/**
 * 16진수 색상 코드(#FF6B6B)를 Compose Color로 변환합니다.
 */
private fun parseColor(hex: String): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (e: Exception) {
        Color.Gray
    }
}
