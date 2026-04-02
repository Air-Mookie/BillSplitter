package com.hyeonsu.billsplitter.data.local.db

/*
 * ============================================================================
 *  ReceiptDao.kt — 영수증 DAO (Data Access Object)
 * ============================================================================
 *
 *  [클래스 개요]
 *  Room 데이터베이스의 영수증 및 메뉴 항목 테이블에 접근하는 DAO 인터페이스이다.
 *  SQL 쿼리를 Kotlin 함수로 매핑하여 타입 안전한 DB 접근을 제공한다.
 *
 *  [기술적 의미]
 *  - @Dao 인터페이스는 Room이 컴파일 타임에 구현체를 자동 생성한다.
 *    → 개발자가 SQL 커서 처리, 트랜잭션 관리를 직접 할 필요가 없다.
 *    → 어노테이션 프로세서(kapt/ksp)가 ReceiptDao_Impl 클래스를 생성한다.
 *
 *  - suspend 함수: 코루틴에서 비동기로 실행되어 메인 스레드를 차단하지 않는다.
 *    → Room은 suspend 함수를 자동으로 IO 디스패처에서 실행한다.
 *
 *  - Flow 반환: 데이터가 변경될 때마다 새로운 값을 방출(emit)한다.
 *    → UI가 DB 변경사항을 실시간으로 반영할 수 있다 (Reactive 패턴).
 *
 *  [왜 DAO 패턴을 사용하는가?]
 *  1. 관심사 분리: DB 접근 로직을 한 곳에 집중하여 유지보수성을 높인다.
 *  2. 테스트 용이: DAO를 Mock으로 교체하여 Repository를 단위 테스트할 수 있다.
 *  3. 추상화: SQL 세부사항을 숨기고 비즈니스 로직에 집중할 수 있다.
 * ============================================================================
 */

import androidx.room.*
import com.hyeonsu.billsplitter.data.local.db.entity.MenuItemEntity
import com.hyeonsu.billsplitter.data.local.db.entity.ReceiptEntity
import kotlinx.coroutines.flow.Flow

/**
 * 영수증 및 메뉴 항목 테이블에 대한 CRUD 작업을 정의하는 DAO.
 *
 * Room이 이 인터페이스의 구현체를 컴파일 타임에 자동 생성한다.
 * 모든 DB 작업은 코루틴(suspend) 또는 Flow로 비동기 처리된다.
 */
@Dao
interface ReceiptDao {

    // ── 조회(Read) 쿼리 ────────────────────────────────────────────────────

    /**
     * 모든 영수증을 생성 시각 기준 최신순으로 조회한다.
     *
     * [기술적 특징]
     * - Flow<List<ReceiptEntity>>를 반환하여 Reactive 패턴을 지원한다.
     *   → receipts 테이블에 INSERT/UPDATE/DELETE가 발생하면
     *     자동으로 새로운 리스트가 방출(emit)된다.
     *   → UI(Compose)에서 collectAsState()로 수집하면 자동 갱신된다.
     * - ORDER BY createdAt DESC: 가장 최근 영수증이 맨 위에 표시된다.
     *
     * @return 영수증 목록의 Flow (실시간 변경 감지)
     */
    @Query("SELECT * FROM receipts ORDER BY createdAt DESC")
    fun getAllReceipts(): Flow<List<ReceiptEntity>>

    /**
     * 특정 ID의 영수증을 단건 조회한다.
     *
     * [기술적 특징]
     * - suspend 함수: 코루틴 내에서 호출하며, IO 스레드에서 실행된다.
     * - null 반환 가능: 해당 ID의 영수증이 없으면 null을 반환한다.
     *   → 호출하는 쪽에서 null 체크가 필요하다.
     *
     * @param id 조회할 영수증의 UUID
     * @return 영수증 Entity 또는 null (존재하지 않는 경우)
     */
    @Query("SELECT * FROM receipts WHERE id = :id")
    suspend fun getReceiptById(id: String): ReceiptEntity?

    /**
     * 특정 영수증에 속한 모든 메뉴 항목을 조회한다.
     *
     * [사용 시나리오]
     * 영수증 상세 화면에서 해당 영수증의 메뉴 목록을 표시할 때 사용한다.
     * receiptId 외래 키로 필터링하여 해당 영수증의 메뉴만 가져온다.
     *
     * @param receiptId 메뉴를 조회할 영수증의 UUID
     * @return 해당 영수증의 메뉴 항목 목록
     */
    @Query("SELECT * FROM menu_items WHERE receiptId = :receiptId")
    suspend fun getMenuItemsByReceiptId(receiptId: String): List<MenuItemEntity>

    // ── 삽입(Create) 쿼리 ──────────────────────────────────────────────────

    /**
     * 영수증을 삽입하거나 업데이트한다.
     *
     * [OnConflictStrategy.REPLACE 전략]
     * - 동일한 PrimaryKey(id)가 이미 존재하면 기존 행을 덮어쓴다.
     * - 존재하지 않으면 새로운 행을 삽입한다.
     * - INSERT OR REPLACE SQL로 변환된다.
     * → 영수증 수정(편집) 기능에서도 같은 메서드를 사용할 수 있다.
     *
     * @param receipt 삽입/업데이트할 영수증 Entity
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReceipt(receipt: ReceiptEntity)

    /**
     * 메뉴 항목 목록을 일괄 삽입하거나 업데이트한다.
     *
     * [일괄 삽입의 이점]
     * - 하나의 트랜잭션 내에서 여러 행을 동시에 삽입한다.
     * - 개별 삽입보다 IO 횟수가 줄어 성능이 향상된다.
     *
     * @param items 삽입/업데이트할 메뉴 항목 Entity 목록
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMenuItems(items: List<MenuItemEntity>)

    /**
     * 영수증과 메뉴 항목을 하나의 트랜잭션으로 함께 저장한다.
     *
     * [트랜잭션(@Transaction)의 중요성]
     * - 영수증 삽입과 메뉴 항목 삽입이 원자적(atomic)으로 실행된다.
     * - 메뉴 항목 삽입 중 에러가 발생하면 영수증 삽입도 롤백된다.
     * - 데이터 정합성(consistency)을 보장한다.
     *   → 영수증만 있고 메뉴가 없는 불완전한 상태를 방지한다.
     *
     * [사용 시나리오]
     * OCR 스캔 후 파싱된 영수증 정보와 메뉴 목록을 한 번에 저장할 때 사용한다.
     *
     * @param receipt 영수증 Entity
     * @param items 해당 영수증의 메뉴 항목 Entity 목록
     */
    @Transaction
    suspend fun insertReceiptWithMenuItems(receipt: ReceiptEntity, items: List<MenuItemEntity>) {
        insertReceipt(receipt)    // 1. 영수증 저장
        insertMenuItems(items)    // 2. 메뉴 항목 일괄 저장
        // → 둘 중 하나라도 실패하면 전체 롤백
    }

    // ── 삭제(Delete) 쿼리 ──────────────────────────────────────────────────

    /**
     * 특정 ID의 영수증을 삭제한다.
     *
     * [CASCADE 효과]
     * MenuItemEntity의 ForeignKey에 onDelete = CASCADE가 설정되어 있으므로,
     * 영수증이 삭제되면 해당 영수증에 속한 모든 메뉴 항목도 자동 삭제된다.
     * → 별도로 메뉴 항목을 삭제하는 코드가 필요 없다.
     *
     * @param id 삭제할 영수증의 UUID
     */
    @Query("DELETE FROM receipts WHERE id = :id")
    suspend fun deleteReceipt(id: String)
}
