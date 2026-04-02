package com.hyeonsu.billsplitter.presentation.split

/**
 * ============================================================
 * 🎯 드래그 앤 드롭 배분 화면
 * ============================================================
 *
 * 인식된 메뉴 블록을 참가자 프로필로 할당하는 핵심 인터랙션 화면.
 *
 * [화면 구성]
 * - 상단: 참가자 추가/관리 영역
 * - 중단: 메뉴 블록 리스트 (탭하여 참가자 배정)
 * - 하단: 각 참가자별 실시간 소계 대시보드 + "계산하기" 버튼
 *
 * [발표 포인트]
 * - 드래그 앤 드롭은 Compose에서 Modifier.pointerInput으로 구현 가능하지만,
 *   실용성을 위해 "탭하여 배정" 방식도 병행 제공
 * - 공동 메뉴(long-press)는 여러 참가자를 선택하여 자동 n등분
 * ============================================================
 */

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.hyeonsu.billsplitter.domain.model.MenuItem
import com.hyeonsu.billsplitter.domain.model.Participant

/**
 * 드래그 앤 드롭 배분 화면 Composable.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SplitScreen(
    onCalculate: () -> Unit,
    onBack: () -> Unit,
    viewModel: SplitViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    // 참가자 추가 다이얼로그
    var showAddParticipant by remember { mutableStateOf(false) }
    // 현재 배정 중인 메뉴 ID (메뉴를 탭하면 참가자 선택 모드)
    var selectedMenuId by remember { mutableStateOf<String?>(null) }

    // 참가자별 실시간 소계
    val subtotals = remember(uiState.menuItems) {
        viewModel.getParticipantSubtotals()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("메뉴 배분") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, "뒤로 가기")
                    }
                }
            )
        },
        bottomBar = {
            // ── 하단: 계산하기 버튼 ──
            Surface(shadowElevation = 8.dp) {
                Column(modifier = Modifier.padding(16.dp)) {
                    // 배정 안 된 메뉴가 있으면 경고
                    if (uiState.unassignedCount > 0) {
                        Text(
                            text = "⚠️ 배정되지 않은 메뉴가 ${uiState.unassignedCount}개 있습니다",
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }

                    Button(
                        onClick = onCalculate,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = RoundedCornerShape(12.dp),
                        // 참가자 2명 이상 + 모든 메뉴 배정 완료 시 활성화
                        enabled = uiState.isAllAssigned && uiState.participants.size >= 2
                    ) {
                        Text(
                            "계산하기",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ══════════════════════════════════════
            // 👥 참가자 영역
            // ══════════════════════════════════════
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "참가자 (${uiState.participants.size}명)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    // 참가자 추가 버튼
                    IconButton(onClick = { showAddParticipant = true }) {
                        Icon(Icons.Default.PersonAdd, "참가자 추가")
                    }
                }
            }

            // 참가자 칩 목록 (가로 스크롤)
            item {
                if (uiState.participants.isEmpty()) {
                    Text(
                        "참가자를 추가해주세요",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(uiState.participants) { participant ->
                            ParticipantChip(
                                participant = participant,
                                subtotal = subtotals[participant.id] ?: 0.0,
                                currencySymbol = uiState.receipt?.currency?.symbol ?: "₩",
                                isSelected = false,
                                onDelete = { viewModel.removeParticipant(participant.id) }
                            )
                        }
                    }
                }
            }

            // ══════════════════════════════════════
            // 🍔 메뉴 배분 영역
            // ══════════════════════════════════════
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "메뉴 배분",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Text(
                    "메뉴를 탭하고 참가자를 선택하세요. 여러 명 선택 시 공동 메뉴로 n등분됩니다.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 메뉴 아이템 리스트
            items(uiState.menuItems, key = { it.id }) { menuItem ->
                MenuAssignCard(
                    menuItem = menuItem,
                    participants = uiState.participants,
                    currencySymbol = uiState.receipt?.currency?.symbol ?: "₩",
                    isExpanded = selectedMenuId == menuItem.id,
                    onMenuTap = {
                        // 메뉴 탭 → 참가자 선택 모드 토글
                        selectedMenuId = if (selectedMenuId == menuItem.id) null else menuItem.id
                    },
                    onParticipantToggle = { participantId ->
                        viewModel.assignMenuToParticipant(menuItem.id, participantId)
                    }
                )
            }

            // 하단 여백
            item { Spacer(modifier = Modifier.height(80.dp)) }
        }
    }

    // ── 참가자 추가 다이얼로그 ──
    if (showAddParticipant) {
        AddParticipantDialog(
            onAdd = { name ->
                viewModel.addParticipant(name)
                showAddParticipant = false
            },
            onDismiss = { showAddParticipant = false }
        )
    }
}

// ══════════════════════════════════════════════
// 🧩 하위 Composable 컴포넌트들
// ══════════════════════════════════════════════

/**
 * 참가자 칩 — 이름 + 프로필 색상 + 현재 소계.
 * 실시간으로 소계가 업데이트됩니다.
 */
@Composable
private fun ParticipantChip(
    participant: Participant,
    subtotal: Double,
    currencySymbol: String,
    isSelected: Boolean,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected)
                MaterialTheme.colorScheme.primaryContainer
            else
                MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 프로필 색상 원형
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color(participant.profileColor)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = participant.name.first().toString(),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }

            Column {
                Text(participant.name, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                // 실시간 소계 표시
                Text(
                    text = "$currencySymbol${String.format("%,.0f", subtotal)}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // 삭제 버튼
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(20.dp)
            ) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "삭제",
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

/**
 * 메뉴 배정 카드.
 * 탭하면 참가자 선택 영역이 펼쳐집니다 (Expandable).
 * 배정된 참가자의 색상이 카드 왼쪽에 표시됩니다.
 */
@Composable
private fun MenuAssignCard(
    menuItem: MenuItem,
    participants: List<Participant>,
    currencySymbol: String,
    isExpanded: Boolean,
    onMenuTap: () -> Unit,
    onParticipantToggle: (String) -> Unit
) {
    val assignedParticipants = participants.filter { it.id in menuItem.assignedTo }
    val isAssigned = menuItem.assignedTo.isNotEmpty()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onMenuTap() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isAssigned)
                MaterialTheme.colorScheme.surface
            else
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
        ),
        border = if (!isAssigned) {
            androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
        } else null
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // ── 메뉴 정보 행 ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 배정된 참가자 색상 점들
                Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) {
                    assignedParticipants.forEach { participant ->
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(Color(participant.profileColor))
                                .border(1.dp, Color.White, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                participant.name.first().toString(),
                                color = Color.White,
                                fontSize = 10.sp
                            )
                        }
                    }
                    if (!isAssigned) {
                        Text("미배정", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // 메뉴명
                Text(
                    text = menuItem.name,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )

                // 가격 (공동 메뉴면 분할 가격도 표시)
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "$currencySymbol${String.format("%,.0f", menuItem.price)}",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (menuItem.assignedTo.size > 1) {
                        Text(
                            "÷${menuItem.assignedTo.size} = $currencySymbol${
                                String.format("%,.0f", menuItem.price / menuItem.assignedTo.size)
                            }",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 펼침/접힘 아이콘
                Icon(
                    if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            }

            // ── 참가자 선택 영역 (펼쳐졌을 때) ──
            if (isExpanded) {
                Spacer(modifier = Modifier.height(8.dp))
                Divider()
                Spacer(modifier = Modifier.height(8.dp))
                Text("참가자를 선택하세요:", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(4.dp))

                // 참가자 토글 버튼들
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(participants) { participant ->
                        val isThisAssigned = participant.id in menuItem.assignedTo
                        FilterChip(
                            selected = isThisAssigned,
                            onClick = { onParticipantToggle(participant.id) },
                            label = { Text(participant.name) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(Color(participant.profileColor))
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * 참가자 추가 다이얼로그.
 */
@Composable
private fun AddParticipantDialog(
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("참가자 추가") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("이름") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onAdd(name) },
                enabled = name.isNotBlank()
            ) { Text("추가") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("취소") }
        }
    )
}
