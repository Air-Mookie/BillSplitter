package com.hyeonsu.billsplitter.data.local.db

/*
 * ============================================================================
 *  AppDatabase.kt — Room 데이터베이스 정의
 * ============================================================================
 *
 *  [클래스 개요]
 *  앱의 로컬 SQLite 데이터베이스를 정의하는 Room 추상 클래스이다.
 *  영수증(Receipt)과 메뉴 항목(MenuItem) 테이블을 관리한다.
 *
 *  [기술적 의미]
 *  - Room은 Android의 공식 ORM(Object-Relational Mapping) 라이브러리이다.
 *    → SQLite를 직접 다루는 대신 Kotlin 객체로 DB를 조작할 수 있다.
 *    → 컴파일 타임에 SQL 쿼리 검증이 이루어져 런타임 오류를 방지한다.
 *
 *  - @Database 어노테이션의 핵심 속성:
 *    → entities: 이 DB에 포함될 테이블 목록 (Entity 클래스 배열)
 *    → version: DB 스키마 버전 (스키마 변경 시 마이그레이션에 사용)
 *    → exportSchema: false로 설정하여 스키마 JSON 내보내기 비활성화
 *
 *  - @TypeConverters: Room이 기본 지원하지 않는 타입(List<String> 등)을
 *    저장 가능한 형태(String/JSON)로 변환하는 컨버터를 등록한다.
 *
 *  [왜 Room을 사용하는가?]
 *  1. 타입 안전성: 컴파일 시점에 SQL 오류를 잡아준다.
 *  2. LiveData/Flow 통합: DB 변경 시 UI가 자동 갱신된다.
 *  3. 코루틴 지원: suspend 함수로 비동기 DB 접근이 가능하다.
 *  4. 마이그레이션: 버전 업그레이드 시 데이터 손실 없이 스키마 변경이 가능하다.
 *
 *  [Hilt 통합]
 *  이 클래스의 인스턴스는 Hilt DI 모듈에서 Room.databaseBuilder()로 생성되며,
 *  싱글턴으로 관리된다. DAO는 이 클래스의 추상 메서드로 제공된다.
 * ============================================================================
 */

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.hyeonsu.billsplitter.data.local.db.entity.ExpenseEntity
import com.hyeonsu.billsplitter.data.local.db.entity.MenuItemEntity
import com.hyeonsu.billsplitter.data.local.db.entity.ReceiptEntity

/**
 * BillSplitter 앱의 Room 데이터베이스.
 *
 * [포함 테이블]
 * - receipts: 영수증 정보 (금액, 통화, 할인, 팁 등)
 * - menu_items: 개별 메뉴 항목 (이름, 가격, 수량, 배정된 사람)
 *
 * [버전 관리]
 * - version = 1: 초기 스키마
 * - 스키마 변경 시 version을 올리고 Migration 객체를 추가해야 한다.
 *
 * [exportSchema = false]
 * - 개발 단계에서 스키마 JSON 내보내기를 비활성화한다.
 * - 프로덕션에서는 true로 변경하여 마이그레이션 테스트에 활용할 수 있다.
 */
@Database(
    entities = [ReceiptEntity::class, MenuItemEntity::class, ExpenseEntity::class],
    version = 2,                                                // v2: expenses 테이블 추가
    exportSchema = false                                        // 스키마 JSON 파일 내보내기 비활성화
)
@TypeConverters(Converters::class)  // List<String> ↔ JSON 변환기 등록
abstract class AppDatabase : RoomDatabase() {

    /**
     * 영수증 관련 데이터 접근 객체(DAO)를 반환한다.
     *
     * Room이 컴파일 타임에 이 추상 메서드의 구현체를 자동 생성한다.
     * ReceiptDao에 정의된 모든 쿼리 메서드를 사용할 수 있다.
     *
     * @return [ReceiptDao] 영수증 및 메뉴 항목 CRUD 작업을 위한 DAO
     */
    abstract fun receiptDao(): ReceiptDao

    /**
     * 지출 기록 DAO를 반환한다.
     * 가계부 기능의 품목별 지출 CRUD 및 월별 집계 쿼리를 제공한다.
     */
    abstract fun expenseDao(): ExpenseDao
}
