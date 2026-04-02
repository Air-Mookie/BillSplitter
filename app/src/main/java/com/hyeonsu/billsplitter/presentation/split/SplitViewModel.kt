package com.hyeonsu.billsplitter.presentation.split

/**
 * ============================================================
 * 🎯 드래그 앤 드롭 배분 ViewModel
 * ============================================================
 *
 * 참가자를 관리하고, 각 메뉴 아이템을 참가자에게 할당하는
 * 로직을 담당하는 ViewModel입니다.
 *
 * [핵심 동작]
 * 1. 참가자 추가/삭제
 * 2. 메뉴를 특정 참가자에게 드래그하여 배정
 * 3. 공동 메뉴: 하나의 메뉴를 여러 참가자에게 배정
 * 4. 실시간 소계 업데이트
 *
 * [발표 포인트]
 * - 배정되지 않은 메뉴가 있으면 경고 표시 (엣지 케이스 처리)
 * - 모든 메뉴가 배정되어야 "계산하기" 버튼 활성화
 * ============================================================
 */

import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.ViewModel
import com.hyeonsu.billsplitter.domain.model.MenuItem
import com.hyeonsu.billsplitter.domain.model.Participant
import com.hyeonsu.billsplitter.domain.model.Receipt
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import javax.inject.Inject

/**
 * 드래그 앤 드롭 화면의 UI 상태.
 */
data class SplitUiState(
    val participants: List<Participant> = emptyList(),
    val menuItems: List<MenuItem> = emptyList(),
    val receipt: Receipt? = null,
    val unassignedCount: Int = 0,       // 아직 배정 안 된 메뉴 수
    val isAllAssigned: Boolean = false   // 모든 메뉴가 배정되었는지
)

// 참가자 프로필 색상 팔레트 (구분용)
private val PROFILE_COLORS = listOf(
    0xFF1A73E8.toInt(),  // 파랑
    0xFFE94560.toInt(),  // 빨강
    0xFF00897B.toInt(),  // 틸
    0xFFFF9800.toInt(),  // 주황
    0xFF9C27B0.toInt(),  // 보라
    0xFF4CAF50.toInt(),  // 초록
    0xFFFF5722.toInt(),  // 딥오렌지
    0xFF607D8B.toInt()   // 블루그레이
)

@HiltViewModel
class SplitViewModel @Inject constructor() : ViewModel() {

    private val _uiState = MutableStateFlow(SplitUiState())
    val uiState: StateFlow<SplitUiState> = _uiState.asStateFlow()

    /**
     * 이전 화면(OCR 결과)에서 전달받은 Receipt로 초기화합니다.
     */
    fun loadReceipt(receipt: Receipt) {
        _uiState.value = SplitUiState(
            menuItems = receipt.menuItems,
            receipt = receipt,
            unassignedCount = receipt.menuItems.size,
            isAllAssigned = false
        )
    }

    /**
     * 새 참가자를 추가합니다.
     *
     * @param name 참가자 이름 (예: "현수", "민지")
     */
    fun addParticipant(name: String) {
        if (name.isBlank()) return
        val currentCount = _uiState.value.participants.size
        val newParticipant = Participant(
            id = UUID.randomUUID().toString(),
            name = name,
            // 색상은 팔레트에서 순서대로 배정 (8명 초과 시 반복)
            profileColor = PROFILE_COLORS[currentCount % PROFILE_COLORS.size]
        )
        _uiState.value = _uiState.value.copy(
            participants = _uiState.value.participants + newParticipant
        )
    }

    /**
     * 참가자를 삭제합니다.
     * 해당 참가자에게 배정된 메뉴도 모두 배정 해제됩니다.
     *
     * @param participantId 삭제할 참가자 ID
     */
    fun removeParticipant(participantId: String) {
        // 해당 참가자의 메뉴 배정 해제
        val updatedMenus = _uiState.value.menuItems.map { menu ->
            if (participantId in menu.assignedTo) {
                menu.copy(assignedTo = menu.assignedTo - participantId)
            } else menu
        }

        _uiState.value = _uiState.value.copy(
            participants = _uiState.value.participants.filter { it.id != participantId },
            menuItems = updatedMenus
        )
        updateAssignmentStatus()
    }

    /**
     * 메뉴를 특정 참가자에게 배정합니다 (드래그 앤 드롭).
     *
     * [동작 규칙]
     * - 이미 배정된 참가자를 다시 배정하면 → 배정 해제
     * - 새 참가자를 배정하면 → 기존 배정에 추가 (공동 메뉴)
     *
     * @param menuId        배정할 메뉴 아이템 ID
     * @param participantId 배정 대상 참가자 ID
     */
    fun assignMenuToParticipant(menuId: String, participantId: String) {
        val updatedMenus = _uiState.value.menuItems.map { menu ->
            if (menu.id == menuId) {
                val currentAssignees = menu.assignedTo
                if (participantId in currentAssignees) {
                    // 이미 배정된 참가자 → 배정 해제 (토글)
                    menu.copy(assignedTo = currentAssignees - participantId)
                } else {
                    // 새 참가자 추가 배정 (공동 메뉴 가능)
                    menu.copy(assignedTo = currentAssignees + participantId)
                }
            } else menu
        }

        // 참가자의 assignedMenuIds도 업데이트
        val updatedParticipants = _uiState.value.participants.map { participant ->
            val assignedMenuIds = updatedMenus
                .filter { participant.id in it.assignedTo }
                .map { it.id }
            participant.copy(assignedMenuIds = assignedMenuIds)
        }

        _uiState.value = _uiState.value.copy(
            menuItems = updatedMenus,
            participants = updatedParticipants
        )
        updateAssignmentStatus()
    }

    /**
     * 메뉴를 특정 참가자 한 명에게만 단독 배정합니다.
     * 기존 배정을 모두 제거하고 새 참가자에게만 배정.
     *
     * @param menuId        배정할 메뉴 ID
     * @param participantId 단독 배정할 참가자 ID
     */
    fun assignMenuExclusively(menuId: String, participantId: String) {
        val updatedMenus = _uiState.value.menuItems.map { menu ->
            if (menu.id == menuId) {
                menu.copy(assignedTo = listOf(participantId))
            } else menu
        }

        _uiState.value = _uiState.value.copy(menuItems = updatedMenus)
        updateAssignmentStatus()
    }

    /**
     * 각 참가자별 현재 소계를 계산합니다 (실시간 대시보드용).
     *
     * @return Map<참가자ID, 소계 금액>
     */
    fun getParticipantSubtotals(): Map<String, Double> {
        return _uiState.value.participants.associate { participant ->
            participant.id to _uiState.value.menuItems
                .filter { participant.id in it.assignedTo }
                .sumOf { menu ->
                    // 공동 메뉴는 배정된 인원수로 나눔
                    menu.price / menu.assignedTo.size
                }
        }
    }

    // ── 내부 헬퍼: 배정 상태 업데이트 ──
    private fun updateAssignmentStatus() {
        val unassigned = _uiState.value.menuItems.count { it.assignedTo.isEmpty() }
        _uiState.value = _uiState.value.copy(
            unassignedCount = unassigned,
            isAllAssigned = unassigned == 0 && _uiState.value.menuItems.isNotEmpty()
        )
    }
}
