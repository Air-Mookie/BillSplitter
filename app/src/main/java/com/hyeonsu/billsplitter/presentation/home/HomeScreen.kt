package com.hyeonsu.billsplitter.presentation.home

/**
 * ============================================================
 * 🏠 홈 화면 — 앱의 첫 진입점
 * ============================================================
 *
 * 사용자가 앱을 열면 가장 먼저 보는 화면입니다.
 * 두 가지 주요 동선을 제공합니다:
 *   1) "새 정산 시작" → 카메라 촬영으로 이동
 *   2) "정산 히스토리" → 과거 기록 조회
 *
 * [발표 포인트]
 * - Material3의 Card, Button 컴포넌트 활용
 * - 앱의 핵심 가치 "영수증 한 장이면 끝"을 시각적으로 전달
 * ============================================================
 */

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 홈 화면 Composable.
 *
 * @param onStartNewSplit "새 정산 시작" 버튼 클릭 시 콜백
 * @param onViewHistory   "정산 히스토리" 버튼 클릭 시 콜백
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onStartNewSplit: () -> Unit,
    onViewHistory: () -> Unit,
    onViewBudget: () -> Unit = {}
) {
    Scaffold(
        // 상단 앱바: 앱 이름 표시
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Bill-Splitter",
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // ── 앱 로고 & 설명 영역 ──
            Icon(
                imageVector = Icons.Default.Receipt,
                contentDescription = "영수증",
                modifier = Modifier.size(80.dp),
                tint = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "스마트 정산",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "영수증 한 장이면 끝.\n먹은 만큼만 정확하게.",
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(48.dp))

            // ── 새 정산 시작 버튼 (핵심 CTA) ──
            // 가장 큰 버튼으로 시선 유도
            Button(
                onClick = onStartNewSplit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "새 정산 시작",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // ── 가계부 버튼 (영수증 OCR 자동 분류 가계부) ──
            OutlinedButton(
                onClick = onViewBudget,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.tertiary
                )
            ) {
                Icon(
                    imageVector = Icons.Default.AccountBalanceWallet,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "가계부",
                    fontSize = 16.sp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // ── 정산 히스토리 버튼 ──
            OutlinedButton(
                onClick = onViewHistory,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "정산 히스토리",
                    fontSize = 16.sp
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            // ── 핵심 기능 안내 카드 ──
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(20.dp)
                ) {
                    Text(
                        text = "N빵은 그만! 먹은 만큼만 계산하세요",
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    // 핵심 차별점 3가지를 한눈에
                    Text(
                        text = "• 영수증 OCR 자동 인식\n" +
                               "• 세금·팁 먹은 비율로 정확 분배\n" +
                               "• 해외 영수증 환율 자동 변환\n" +
                               "• AI 자동 분류 가계부",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 22.sp
                    )
                }
            }
        }
    }
}
