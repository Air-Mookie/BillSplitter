package com.hyeonsu.billsplitter.domain.repository

import com.hyeonsu.billsplitter.domain.model.Receipt
import kotlinx.coroutines.flow.Flow

/**
 * ========================================================================
 * ReceiptRepository - 영수증 데이터 저장/조회 추상화 인터페이스
 * ========================================================================
 *
 * Room 데이터베이스를 통한 영수증 CRUD 작업을 추상화합니다.
 *
 * [역할]
 * - 영수증 데이터의 로컬 저장(Room DB) 및 조회를 담당합니다.
 * - 정산 이력 관리 기능의 기반이 됩니다.
 * - OCR로 스캔한 영수증을 저장하고, 이후 다시 불러올 수 있습니다.
 *
 * [Clean Architecture 계층 구조]
 * - Domain 레이어: 이 인터페이스 정의
 * - Data 레이어: ReceiptRepositoryImpl (Room DAO를 사용한 구현)
 * - Presentation 레이어: ViewModel에서 UseCase를 통해 간접 호출
 *
 * [Flow를 반환하는 이유]
 * - getAllReceipts()는 Flow를 반환하여 실시간 데이터 스트림을 제공합니다.
 * - 새로운 영수증이 추가/삭제되면 자동으로 UI가 업데이트됩니다.
 * - Room의 @Query가 Flow를 직접 지원하므로 자연스럽게 반응형 UI를 구현합니다.
 *
 * [발표 포인트]
 * "영수증 목록 화면에서 Flow를 사용하여,
 *  데이터가 변경되면 별도의 새로고침 없이
 *  자동으로 화면이 업데이트됩니다.
 *  이것이 반응형 프로그래밍의 장점입니다."
 */
interface ReceiptRepository {

    /**
     * 모든 영수증을 실시간 스트림(Flow)으로 조회합니다.
     *
     * [특징]
     * - Flow<List<Receipt>>를 반환하여 데이터 변경 시 자동 갱신됩니다.
     * - ViewModel에서 collectAsState()로 Compose UI와 바인딩합니다.
     * - 최신순(createdAt 내림차순)으로 정렬됩니다.
     *
     * @return 모든 영수증 리스트의 실시간 스트림
     */
    fun getAllReceipts(): Flow<List<Receipt>>

    /**
     * 특정 ID의 영수증을 조회합니다.
     *
     * [사용 시나리오]
     * - 영수증 상세 화면으로 이동할 때 ID로 조회합니다.
     * - 이전 정산 결과를 다시 불러올 때 사용합니다.
     *
     * @param id 영수증 고유 ID (UUID)
     * @return 해당 영수증 객체, 없으면 null
     */
    suspend fun getReceiptById(id: String): Receipt?

    /**
     * 새로운 영수증을 저장합니다.
     *
     * [호출 시점]
     * - OCR 스캔 → 파싱 → 사용자 확인 완료 후 저장됩니다.
     * - 저장 후 getAllReceipts()의 Flow가 자동으로 새 데이터를 emit합니다.
     *
     * @param receipt 저장할 영수증 객체
     */
    suspend fun insertReceipt(receipt: Receipt)

    /**
     * 영수증을 삭제합니다.
     *
     * [사용 시나리오]
     * - 사용자가 정산 이력에서 특정 영수증을 삭제할 때 호출됩니다.
     * - 삭제 후 getAllReceipts()의 Flow가 자동으로 갱신됩니다.
     *
     * @param id 삭제할 영수증의 고유 ID
     */
    suspend fun deleteReceipt(id: String)
}
