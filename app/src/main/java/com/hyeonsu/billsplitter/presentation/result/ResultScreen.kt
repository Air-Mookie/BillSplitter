package com.hyeonsu.billsplitter.presentation.result

/**
 * ============================================================
 * 💰 최종 결과 화면 — 가중 분배 정산 결과 표시 + 공유
 * ============================================================
 *
 * 각 참가자별 정산 금액을 카드 형태로 보여주는 화면입니다.
 *
 * [화면 구성]
 * - 해외 모드: 상단에 팁 % 선택 + 카드 수수료 입력 영역
 * - 참가자별 상세 내역 카드 (먹은 메뉴, 세금/팁 분담, 최종 금액)
 * - 하단: 카카오톡 공유 + 저장 버튼
 *
 * [발표 포인트]
 * - "개인세금 = 전체세금 × (내 소계 / 전체 소계)" 공식의 실제 결과물
 * - N빵과 비교하면 이 앱의 결과가 얼마나 공정한지 시각적으로 증명
 * ============================================================
 */

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.hyeonsu.billsplitter.domain.model.Currency
import com.hyeonsu.billsplitter.domain.model.SplitResult

/**
 * 최종 결과 화면 Composable.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultScreen(
    onSaveAndGoHome: () -> Unit,
    onBack: () -> Unit,
    viewModel: ResultViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val isOverseas = uiState.receipt?.currency != Currency.KRW

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("정산 결과") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, "뒤로 가기")
                    }
                }
            )
        },
        bottomBar = {
            Surface(shadowElevation = 8.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // ── 카카오톡 공유 버튼 ──
                    OutlinedButton(
                        onClick = {
                            viewModel.prepareShareImage(context)
                            viewModel.shareResult(context)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Share, null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("공유하기")
                    }

                    // ── 저장 + 홈으로 버튼 ──
                    Button(
                        onClick = {
                            viewModel.saveToHistory()
                            onSaveAndGoHome()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Save, null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("저장")
                    }
                }
            }
        }
    ) { paddingValues ->
        // ── 로딩 상태 ──
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ══════════════════════════════════════
            // 🌏 해외 모드: 팁 + 카드 수수료 설정
            // ══════════════════════════════════════
            if (isOverseas) {
                item {
                    TipAndFeeSection(
                        tipPercent = uiState.tipPercent,
                        cardFeePercent = uiState.cardFeePercent,
                        onTipChanged = { viewModel.setTipPercent(it) },
                        onFeeChanged = { viewModel.setCardFeePercent(it) },
                        onRecalculate = { viewModel.calculate() }
                    )
                }
            }

            // ══════════════════════════════════════
            // 👤 참가자별 정산 결과 카드
            // ══════════════════════════════════════
            items(uiState.results) { result ->
                ParticipantResultCard(
                    result = result,
                    isOverseas = isOverseas,
                    currencySymbol = uiState.receipt?.currency?.symbol ?: "₩"
                )
            }

            // ── N빵 비교 카드 (차별화 포인트 시각화) ──
            if (uiState.results.isNotEmpty()) {
                item {
                    NBbangComparisonCard(
                        results = uiState.results,
                        totalAmount = uiState.receipt?.totalAmount ?: 0.0,
                        participantCount = uiState.results.size
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(80.dp)) }
        }
    }
}

// ══════════════════════════════════════════════
// 🧩 하위 Composable 컴포넌트들
// ══════════════════════════════════════════════

/**
 * 해외 모드 전용: 팁 비율 + 카드 수수료 설정 섹션.
 *
 * [발표 포인트]
 * 미국 식당은 보통 15~20% 팁을 내는데,
 * 이 팁도 "먹은 비율" 기반으로 분배하는 것이 공정합니다.
 */
@Composable
private fun TipAndFeeSection(
    tipPercent: Double,
    cardFeePercent: Double,
    onTipChanged: (Double) -> Unit,
    onFeeChanged: (Double) -> Unit,
    onRecalculate: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("해외 모드 설정", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(modifier = Modifier.height(12.dp))

            // 팁 비율 선택 (프리셋 + 커스텀)
            Text("팁 비율", fontSize = 14.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.0, 15.0, 18.0, 20.0).forEach { percent ->
                    FilterChip(
                        selected = tipPercent == percent,
                        onClick = { onTipChanged(percent) },
                        label = {
                            Text(if (percent == 0.0) "없음" else "${percent.toInt()}%")
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 카드 수수료 (기본값 1.2%)
            Text("해외카드 수수료: ${String.format("%.1f", cardFeePercent)}%", fontSize = 14.sp)
            Slider(
                value = cardFeePercent.toFloat(),
                onValueChange = { onFeeChanged(it.toDouble()) },
                valueRange = 0f..5f,
                steps = 9
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 재계산 버튼
            Button(
                onClick = onRecalculate,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("다시 계산하기")
            }
        }
    }
}

/**
 * 개별 참가자의 정산 결과 카드.
 *
 * 먹은 메뉴 리스트 + 세금/팁/할인 분담 + 최종 금액을 표시합니다.
 * 해외 모드에서는 환율 적용 금액과 카드 수수료도 표시됩니다.
 */
@Composable
private fun ParticipantResultCard(
    result: SplitResult,
    isOverseas: Boolean,
    currencySymbol: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // 참가자 이름
            Text(
                text = "👤 ${result.participantName}",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Divider()
            Spacer(modifier = Modifier.height(8.dp))

            // ── 먹은 메뉴 리스트 ──
            result.menuBreakdown.forEach { menu ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val shareText = if (menu.splitCount > 1) " (${menu.splitCount}명)" else ""
                    Text(
                        text = "${menu.menuName}$shareText",
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "$currencySymbol${String.format("%,.0f", menu.myShare)}",
                        fontSize = 14.sp
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
            }

            Spacer(modifier = Modifier.height(4.dp))
            Divider()
            Spacer(modifier = Modifier.height(4.dp))

            // ── 소계 ──
            ResultRow("소계", "$currencySymbol${String.format("%,.0f", result.subtotal)}")

            // ── 세금 분담 ──
            if (result.taxShare > 0) {
                ResultRow("세금 분담", "+$currencySymbol${String.format("%,.0f", result.taxShare)}")
            }

            // ── 팁 분담 (해외 모드) ──
            if (result.tipShare > 0) {
                ResultRow("팁 분담", "+$currencySymbol${String.format("%,.0f", result.tipShare)}")
            }

            // ── 할인 분담 (국내 모드) ──
            if (result.discountShare > 0) {
                ResultRow(
                    "할인 적용",
                    "-$currencySymbol${String.format("%,.0f", result.discountShare)}",
                    valueColor = MaterialTheme.colorScheme.tertiary
                )
            }

            // ── 환율 적용 (해외 모드) ──
            if (isOverseas && result.exchangeRate != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Divider()
                Spacer(modifier = Modifier.height(4.dp))
                ResultRow(
                    "외화 합계",
                    "$currencySymbol${String.format("%,.2f", result.totalInOriginalCurrency)}"
                )
                ResultRow(
                    "적용 환율",
                    "1${currencySymbol} = ₩${String.format("%,.1f", result.exchangeRate)}"
                )
                if (result.cardFeePercent != null && result.cardFeePercent > 0) {
                    ResultRow(
                        "카드 수수료",
                        "+${String.format("%.1f", result.cardFeePercent)}%"
                    )
                }
            }

            // ── 최종 금액 (강조) ──
            Spacer(modifier = Modifier.height(8.dp))
            Divider(thickness = 2.dp)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "최종 금액",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(
                    "₩${String.format("%,.0f", result.totalInKRW)}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = MaterialTheme.colorScheme.tertiary  // 빨간색 포인트
                )
            }
        }
    }
}

/**
 * N빵 비교 카드 — 이 앱의 차별점을 시각적으로 증명.
 *
 * [발표 포인트]
 * "만약 N빵이었다면 1인당 X원인데, 실제 결과를 보면
 *  가장 적게 먹은 사람은 Y원, 많이 먹은 사람은 Z원입니다.
 *  이 차이가 바로 가중 분배의 공정성입니다."
 */
@Composable
private fun NBbangComparisonCard(
    results: List<SplitResult>,
    totalAmount: Double,
    participantCount: Int
) {
    val nBbangAmount = if (participantCount > 0) totalAmount / participantCount else 0.0

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "vs N빵 비교",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "N빵이었다면 1인당: ₩${String.format("%,.0f", nBbangAmount)}",
                fontSize = 14.sp
            )
            Spacer(modifier = Modifier.height(8.dp))

            results.forEach { result ->
                val diff = result.totalInKRW - nBbangAmount
                val diffText = if (diff >= 0) "+₩${String.format("%,.0f", diff)}"
                else "-₩${String.format("%,.0f", -diff)}"
                val diffColor = if (diff >= 0)
                    MaterialTheme.colorScheme.error
                else
                    MaterialTheme.colorScheme.primary

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(result.participantName, fontSize = 14.sp)
                    Row {
                        Text(
                            "₩${String.format("%,.0f", result.totalInKRW)}",
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "($diffText)",
                            fontSize = 12.sp,
                            color = diffColor
                        )
                    }
                }
            }
        }
    }
}

/**
 * 결과 행 (라벨 + 값).
 */
@Composable
private fun ResultRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 14.sp, color = valueColor)
    }
}
