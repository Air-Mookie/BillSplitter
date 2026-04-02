package com.hyeonsu.billsplitter.presentation.history

/**
 * ============================================================
 * 📋 정산 히스토리 화면 — 과거 기록 리스트
 * ============================================================
 *
 * Room DB에 저장된 과거 정산 기록을 리스트로 보여줍니다.
 * 각 항목을 탭하면 상세 내역으로 이동합니다.
 *
 * [Tier 1 기능] 영수증 히스토리
 * - 날짜별 그룹핑
 * - 스와이프하여 삭제 (SwipeToDismiss)
 * - 빈 상태 처리 (아직 정산 기록이 없습니다)
 *
 * [발표 포인트]
 * - Flow 기반 반응형 UI: 데이터가 변경되면 자동으로 리컴포지션
 * ============================================================
 */

import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.hyeonsu.billsplitter.domain.model.Receipt
import java.text.SimpleDateFormat
import java.util.*

/**
 * 정산 히스토리 화면 Composable.
 *
 * @param onReceiptClick 특정 정산 기록 클릭 시 콜백 (상세 이동)
 * @param onBack         뒤로 가기 콜백
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    onReceiptClick: (String) -> Unit,
    onBack: () -> Unit,
    viewModel: HistoryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("정산 히스토리") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, "뒤로 가기")
                    }
                }
            )
        }
    ) { paddingValues ->
        when {
            // ── 로딩 중 ──
            uiState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            // ── 빈 상태 ──
            uiState.isEmpty -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.Receipt,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            "아직 정산 기록이 없습니다",
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "새 정산을 시작해보세요!",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // ── 히스토리 리스트 ──
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item { Spacer(modifier = Modifier.height(8.dp)) }

                    items(uiState.receipts, key = { it.id }) { receipt ->
                        HistoryItemCard(
                            receipt = receipt,
                            onClick = { onReceiptClick(receipt.id) },
                            onDelete = { viewModel.deleteReceipt(receipt.id) }
                        )
                    }

                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }
}

/**
 * 개별 히스토리 아이템 카드.
 *
 * 날짜, 통화, 총액, 메뉴 수를 한눈에 보여줍니다.
 */
@Composable
private fun HistoryItemCard(
    receipt: Receipt,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    // 날짜 포맷팅 (2026.03.28 (금) 18:30)
    val dateFormat = remember { SimpleDateFormat("yyyy.MM.dd (E) HH:mm", Locale.KOREAN) }
    val dateString = remember(receipt.createdAt) {
        dateFormat.format(Date(receipt.createdAt))
    }

    // 삭제 확인 다이얼로그
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 통화 아이콘
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = receipt.currency.symbol,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // 정보 영역
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = dateString,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "메뉴 ${receipt.menuItems.size}개 · ${receipt.currency.symbol}${
                        String.format("%,.0f", receipt.totalAmount)
                    }",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 삭제 버튼
            IconButton(onClick = { showDeleteConfirm = true }) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "삭제",
                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }

    // 삭제 확인 다이얼로그
    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("삭제 확인") },
            text = { Text("이 정산 기록을 삭제하시겠습니까?") },
            confirmButton = {
                TextButton(onClick = {
                    onDelete()
                    showDeleteConfirm = false
                }) {
                    Text("삭제", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("취소")
                }
            }
        )
    }
}
