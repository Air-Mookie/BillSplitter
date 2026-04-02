package com.hyeonsu.billsplitter.data.repository

/*
 * ============================================================================
 *  ReceiptRepositoryImpl.kt — 영수증 저장소 구현체
 * ============================================================================
 *
 *  [클래스 개요]
 *  Room 데이터베이스를 사용하여 영수증 데이터를 CRUD 처리하는 구현체이다.
 *  Domain 레이어의 ReceiptRepository 인터페이스를 구현한다.
 *
 *  [기술적 의미]
 *  이 클래스의 핵심 역할은 Entity ↔ Domain Model 변환이다.
 *  - Entity (ReceiptEntity, MenuItemEntity): DB 저장에 최적화된 구조
 *  - Domain Model (Receipt, MenuItem): 비즈니스 로직에 최적화된 구조
 *
 *  [왜 Entity와 Domain Model을 분리하는가?]
 *  1. DB 스키마 변경이 비즈니스 로직에 영향을 주지 않는다.
 *     예: DB 컬럼명 변경 → Entity만 수정, UseCase/ViewModel은 변경 없음
 *  2. Domain Model은 Room 어노테이션 같은 프레임워크 의존성이 없다.
 *     → 순수 Kotlin 클래스이므로 단위 테스트가 쉽다.
 *  3. 레이어 간 의존성 방향을 단방향으로 유지한다.
 *     Data → Domain (O), Domain → Data (X)
 *
 *  [아키텍처 패턴]
 *  Repository 패턴: 데이터 소스(Room DB)의 세부사항을 캡슐화하고,
 *  Domain 레이어에 깔끔한 인터페이스를 제공한다.
 *  UseCase는 이 Repository 인터페이스에만 의존하므로,
 *  나중에 DB를 Firebase로 교체해도 UseCase는 변경할 필요가 없다.
 * ============================================================================
 */

import com.hyeonsu.billsplitter.data.local.db.ReceiptDao
import com.hyeonsu.billsplitter.data.local.db.entity.MenuItemEntity
import com.hyeonsu.billsplitter.data.local.db.entity.ReceiptEntity
import com.hyeonsu.billsplitter.domain.model.Currency
import com.hyeonsu.billsplitter.domain.model.MenuItem
import com.hyeonsu.billsplitter.domain.model.Receipt
import com.hyeonsu.billsplitter.domain.repository.ReceiptRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * Room DB 기반 영수증 저장소 구현체.
 *
 * ReceiptDao를 통해 DB 작업을 수행하고,
 * Entity ↔ Domain Model 변환을 담당한다.
 *
 * @property receiptDao Room DAO (Hilt가 주입)
 */
class ReceiptRepositoryImpl @Inject constructor(
    private val receiptDao: ReceiptDao
) : ReceiptRepository {

    /**
     * 모든 영수증을 실시간 스트림(Flow)으로 조회한다.
     *
     * [동작 과정]
     * 1. ReceiptDao에서 Flow<List<ReceiptEntity>>를 가져온다.
     * 2. Flow.map으로 각 Entity를 Domain Model(Receipt)로 변환한다.
     * 3. DB에 변경이 발생할 때마다 새로운 Domain Model 리스트가 방출된다.
     *
     * [Flow의 장점]
     * - 새 영수증을 저장하면 UI 리스트가 자동으로 갱신된다.
     * - 별도의 새로고침 로직이 필요 없다 (Reactive 패턴).
     *
     * @return 영수증 목록의 Flow (최신순 정렬)
     */
    override fun getAllReceipts(): Flow<List<Receipt>> {
        return receiptDao.getAllReceipts().map { entities ->
            // 각 ReceiptEntity를 Domain Model(Receipt)로 변환
            entities.map { entity -> entity.toDomain(receiptDao) }
        }
    }

    /**
     * 특정 ID의 영수증을 단건 조회한다.
     *
     * @param id 조회할 영수증 UUID
     * @return Domain Model(Receipt) 또는 null
     */
    override suspend fun getReceiptById(id: String): Receipt? {
        return receiptDao.getReceiptById(id)?.toDomain(receiptDao)
    }

    /**
     * 영수증과 메뉴 항목을 함께 저장한다.
     *
     * [동작 과정]
     * 1. Domain Model(Receipt)을 Entity(ReceiptEntity)로 변환
     * 2. Domain Model(MenuItem 목록)을 Entity(MenuItemEntity 목록)로 변환
     * 3. DAO의 @Transaction 메서드로 원자적 저장 수행
     *    → 둘 중 하나라도 실패하면 전체 롤백
     *
     * @param receipt 저장할 영수증 Domain Model (메뉴 항목 포함)
     */
    override suspend fun insertReceipt(receipt: Receipt) {
        // Domain → Entity 변환
        val entity = receipt.toEntity()
        val menuEntities = receipt.menuItems.map { it.toEntity(receipt.id) }

        // 트랜잭션으로 영수증 + 메뉴 항목 동시 저장
        receiptDao.insertReceiptWithMenuItems(entity, menuEntities)
    }

    /**
     * 특정 ID의 영수증을 삭제한다.
     *
     * ForeignKey CASCADE 설정에 의해 관련 메뉴 항목도 자동 삭제된다.
     *
     * @param id 삭제할 영수증 UUID
     */
    override suspend fun deleteReceipt(id: String) {
        receiptDao.deleteReceipt(id)
    }

    // ========================================================================
    //  Entity ↔ Domain Model 변환 함수 (확장 함수 패턴)
    // ========================================================================
    //
    //  확장 함수(extension function)를 사용하여 변환 로직을 깔끔하게 표현한다.
    //  private으로 선언하여 이 클래스 내부에서만 사용 가능하다.
    //  외부에서는 Repository 인터페이스의 Domain Model만 보게 된다.
    // ========================================================================

    /**
     * ReceiptEntity(DB) → Receipt(Domain) 변환.
     *
     * [주의]
     * 이 함수는 suspend이다. 이유: 메뉴 항목을 별도 쿼리로 가져와야 하기 때문이다.
     * receipts 테이블과 menu_items 테이블이 분리되어 있으므로
     * 영수증 조회 후 관련 메뉴 항목을 추가 조회한다.
     *
     * [Currency 매핑]
     * currencyCode 문자열을 Currency enum으로 변환한다.
     * 매칭되는 enum이 없으면 기본값 KRW를 사용한다.
     */
    private suspend fun ReceiptEntity.toDomain(dao: ReceiptDao): Receipt {
        // 해당 영수증의 메뉴 항목들을 DB에서 조회하여 Domain Model로 변환
        val menuItems = dao.getMenuItemsByReceiptId(id).map { it.toDomain() }
        return Receipt(
            id = id,
            menuItems = menuItems,
            subtotal = subtotal,
            taxAmount = taxAmount,
            discountAmount = discountAmount,
            tipPercent = tipPercent,
            tipAmount = tipAmount,
            totalAmount = totalAmount,
            currency = Currency.values().find { it.code == currencyCode } ?: Currency.KRW,
            rawOcrLines = rawOcrLines,
            createdAt = createdAt
        )
    }

    /**
     * MenuItemEntity(DB) → MenuItem(Domain) 변환.
     *
     * Entity의 모든 필드를 Domain Model의 필드로 1:1 매핑한다.
     * receiptId는 Domain Model에 포함되지 않는다.
     * (관계 정보는 Receipt가 menuItems 리스트로 직접 보유)
     */
    private fun MenuItemEntity.toDomain(): MenuItem = MenuItem(
        id = id,
        name = name,
        price = price,
        quantity = quantity,
        assignedTo = assignedTo
    )

    /**
     * Receipt(Domain) → ReceiptEntity(DB) 변환.
     *
     * Domain Model의 Currency enum을 문자열 코드(예: "KRW")로 변환한다.
     * menuItems는 별도 테이블이므로 ReceiptEntity에 포함하지 않는다.
     */
    private fun Receipt.toEntity(): ReceiptEntity = ReceiptEntity(
        id = id,
        subtotal = subtotal,
        taxAmount = taxAmount,
        discountAmount = discountAmount,
        tipPercent = tipPercent,
        tipAmount = tipAmount,
        totalAmount = totalAmount,
        currencyCode = currency.code,     // Currency enum → String 코드
        createdAt = createdAt,
        rawOcrLines = rawOcrLines
    )

    /**
     * MenuItem(Domain) → MenuItemEntity(DB) 변환.
     *
     * Domain Model에는 없는 receiptId를 외부에서 전달받아 설정한다.
     * → 메뉴 항목이 어느 영수증에 속하는지 DB 외래 키를 설정하는 것이다.
     *
     * @param receiptId 이 메뉴가 소속될 영수증의 UUID
     */
    private fun MenuItem.toEntity(receiptId: String): MenuItemEntity = MenuItemEntity(
        id = id,
        receiptId = receiptId,            // 소속 영수증 ID (외래 키)
        name = name,
        price = price,
        quantity = quantity,
        assignedTo = assignedTo
    )
}
