package com.hyeonsu.billsplitter.presentation.ocrresult

/**
 * ============================================================
 * 🔍 OCR 결과 확인 화면 — 메뉴/가격 수동 보정 UI
 * ============================================================
 *
 * OCR로 인식된 메뉴명과 가격을 리스트로 보여주고,
 * 잘못 인식된 항목을 사용자가 탭해서 수정할 수 있는 화면입니다.
 *
 * [Tier 1 핵심 기능] OCR 수동 보정 UI
 * - 각 메뉴 행을 탭하면 수정 모드로 전환
 * - 메뉴 추가/삭제 가능
 * - 통화, 세금, 할인도 수동 조정 가능
 *
 * [발표 포인트]
 * - OCR이 100% 정확할 수 없으므로, 수동 보정은 실용적 앱의 필수 요소
 * - 파싱 합계 vs 영수증 Total 불일치 시 경고 표시
 * ============================================================
 */

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.hyeonsu.billsplitter.domain.model.Currency

/**
 * OCR 결과 확인 화면 Composable.
 *
 * @param onConfirm "정산 시작" 버튼 클릭 시 콜백
 * @param onBack    뒤로 가기 콜백
 * @param viewModel Hilt로 주입되는 OcrResultViewModel
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OcrResultScreen(
    onConfirm: () -> Unit,
    onBack: () -> Unit,
    viewModel: OcrResultViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    // 메뉴 추가 다이얼로그 표시 여부
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("OCR 인식 결과") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, "뒤로 가기")
                    }
                },
                actions = {
                    // 메뉴 수동 추가 버튼
                    IconButton(onClick = { showAddDialog = true }) {
                        Icon(Icons.Default.Add, "메뉴 추가")
                    }
                }
            )
        },
        // 하단 "정산 시작" 버튼
        bottomBar = {
            Surface(
                shadowElevation = 8.dp
            ) {
                Button(
                    onClick = onConfirm,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .height(56.dp),
                    shape = RoundedCornerShape(12.dp),
                    // 메뉴가 0개면 버튼 비활성화
                    enabled = uiState.menuItems.isNotEmpty()
                ) {
                    Text(
                        text = "정산 시작 (${uiState.menuItems.size}개 메뉴)",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // ── 총액 불일치 경고 배너 ──
            if (uiState.totalMismatch) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "메뉴 합계와 영수증 총액이 5% 이상 차이납니다.\n메뉴를 확인해주세요.",
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 14.sp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            // ── 통화 선택 영역 ──
            item {
                CurrencySelector(
                    selectedCurrency = uiState.currency,
                    onCurrencySelected = { viewModel.setCurrency(it) }
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            // ── 메뉴 아이템 리스트 ──
            items(uiState.menuItems, key = { it.id }) { menuItem ->
                MenuItemCard(
                    menuItem = menuItem,
                    currencySymbol = uiState.currency.symbol,
                    onNameChanged = { viewModel.updateMenuName(menuItem.id, it) },
                    onPriceChanged = { viewModel.updateMenuPrice(menuItem.id, it) },
                    onDelete = { viewModel.removeMenuItem(menuItem.id) }
                )
            }

            // ── 세금 & 할인 영역 ──
            item {
                Spacer(modifier = Modifier.height(8.dp))
                TaxDiscountSection(
                    tax = uiState.detectedTax,
                    discount = uiState.detectedDiscount,
                    currencySymbol = uiState.currency.symbol,
                    onTaxChanged = { viewModel.updateTax(it) },
                    onDiscountChanged = { viewModel.updateDiscount(it) }
                )
            }

            // ── 요약 정보 ──
            item {
                Spacer(modifier = Modifier.height(8.dp))
                SummaryCard(
                    menuCount = uiState.menuItems.size,
                    subtotal = uiState.menuItems.sumOf { it.price },
                    tax = uiState.detectedTax,
                    discount = uiState.detectedDiscount,
                    currencySymbol = uiState.currency.symbol
                )
                Spacer(modifier = Modifier.height(80.dp)) // 하단 버튼 여백
            }
        }
    }

    // ── 메뉴 추가 다이얼로그 ──
    if (showAddDialog) {
        AddMenuDialog(
            onAdd = { name, price ->
                viewModel.addMenuItem(name, price)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }
}

// ══════════════════════════════════════════════
// 🧩 하위 Composable 컴포넌트들
// ══════════════════════════════════════════════

/**
 * 통화 선택 칩 그룹.
 * OCR이 자동 감지한 통화를 보여주고, 사용자가 수동 변경 가능.
 */
@Composable
private fun CurrencySelector(
    selectedCurrency: Currency,
    onCurrencySelected: (Currency) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("통화:", fontWeight = FontWeight.Medium)
        Currency.values().forEach { currency ->
            FilterChip(
                selected = currency == selectedCurrency,
                onClick = { onCurrencySelected(currency) },
                label = { Text("${currency.symbol} ${currency.code}") }
            )
        }
    }
}

/**
 * 개별 메뉴 아이템 카드.
 * 탭하면 수정 모드로 전환되어 메뉴명/가격을 직접 편집 가능.
 */
@Composable
private fun MenuItemCard(
    menuItem: com.hyeonsu.billsplitter.domain.model.MenuItem,
    currencySymbol: String,
    onNameChanged: (String) -> Unit,
    onPriceChanged: (Double) -> Unit,
    onDelete: () -> Unit
) {
    // 수정 모드 토글 상태
    var isEditing by remember { mutableStateOf(false) }
    var editName by remember(menuItem.name) { mutableStateOf(menuItem.name) }
    var editPrice by remember(menuItem.price) { mutableStateOf(menuItem.price.toString()) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { isEditing = !isEditing },  // 탭하면 수정 모드 토글
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            if (isEditing) {
                // ── 수정 모드: 메뉴명/가격 직접 입력 ──
                OutlinedTextField(
                    value = editName,
                    onValueChange = { editName = it },
                    label = { Text("메뉴명") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = editPrice,
                        onValueChange = { editPrice = it },
                        label = { Text("가격") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    // 수정 확인 버튼
                    IconButton(onClick = {
                        onNameChanged(editName)
                        editPrice.toDoubleOrNull()?.let { onPriceChanged(it) }
                        isEditing = false
                    }) {
                        Icon(Icons.Default.Check, "확인", tint = MaterialTheme.colorScheme.primary)
                    }
                    // 삭제 버튼
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, "삭제", tint = MaterialTheme.colorScheme.error)
                    }
                }
            } else {
                // ── 보기 모드: 메뉴명 + 가격 표시 ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = menuItem.name,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "$currencySymbol${String.format("%,.0f", menuItem.price)}",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = "수정",
                        modifier = Modifier
                            .size(16.dp)
                            .padding(start = 4.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * 세금 & 할인 수정 섹션.
 */
@Composable
private fun TaxDiscountSection(
    tax: Double,
    discount: Double,
    currencySymbol: String,
    onTaxChanged: (Double) -> Unit,
    onDiscountChanged: (Double) -> Unit
) {
    var editTax by remember(tax) { mutableStateOf(if (tax > 0) tax.toString() else "") }
    var editDiscount by remember(discount) { mutableStateOf(if (discount > 0) discount.toString() else "") }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("세금 & 할인", fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))

            // 세금 입력
            OutlinedTextField(
                value = editTax,
                onValueChange = {
                    editTax = it
                    it.toDoubleOrNull()?.let { value -> onTaxChanged(value) }
                },
                label = { Text("세금 ($currencySymbol)") },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true
            )
            Spacer(modifier = Modifier.height(8.dp))

            // 할인 입력
            OutlinedTextField(
                value = editDiscount,
                onValueChange = {
                    editDiscount = it
                    it.toDoubleOrNull()?.let { value -> onDiscountChanged(value) }
                },
                label = { Text("할인 ($currencySymbol)") },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true
            )
        }
    }
}

/**
 * 요약 카드 — 메뉴 수, 소계, 세금, 할인을 한눈에.
 */
@Composable
private fun SummaryCard(
    menuCount: Int,
    subtotal: Double,
    tax: Double,
    discount: Double,
    currencySymbol: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("요약", fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            SummaryRow("메뉴 수", "${menuCount}개")
            SummaryRow("소계", "$currencySymbol${String.format("%,.0f", subtotal)}")
            if (tax > 0) SummaryRow("세금", "$currencySymbol${String.format("%,.0f", tax)}")
            if (discount > 0) SummaryRow("할인", "-$currencySymbol${String.format("%,.0f", discount)}")
            Divider(modifier = Modifier.padding(vertical = 4.dp))
            SummaryRow(
                "합계",
                "$currencySymbol${String.format("%,.0f", subtotal + tax - discount)}",
                bold = true
            )
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 14.sp)
        Text(
            value,
            fontSize = 14.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
    }
}

/**
 * 메뉴 수동 추가 다이얼로그.
 * OCR이 인식하지 못한 항목을 사용자가 직접 입력.
 */
@Composable
private fun AddMenuDialog(
    onAdd: (name: String, price: Double) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("메뉴 추가") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("메뉴명") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = price,
                    onValueChange = { price = it },
                    label = { Text("가격") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val priceValue = price.toDoubleOrNull()
                    if (name.isNotBlank() && priceValue != null && priceValue > 0) {
                        onAdd(name, priceValue)
                    }
                },
                enabled = name.isNotBlank() && price.toDoubleOrNull() != null
            ) {
                Text("추가")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("취소") }
        }
    )
}
