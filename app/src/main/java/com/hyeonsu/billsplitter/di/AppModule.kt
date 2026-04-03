package com.hyeonsu.billsplitter.di

import android.content.Context
import androidx.room.Room
import com.hyeonsu.billsplitter.data.local.db.AppDatabase
import com.hyeonsu.billsplitter.data.local.db.ExpenseDao
import com.hyeonsu.billsplitter.data.local.db.ReceiptDao
import com.hyeonsu.billsplitter.data.remote.ExchangeRateApi
import com.hyeonsu.billsplitter.data.remote.GeminiApi
import com.hyeonsu.billsplitter.data.repository.ExchangeRateRepositoryImpl
import com.hyeonsu.billsplitter.data.repository.ExpenseRepositoryImpl
import com.hyeonsu.billsplitter.data.repository.LlmRepositoryImpl
import com.hyeonsu.billsplitter.data.repository.OcrRepositoryImpl
import com.hyeonsu.billsplitter.data.repository.ReceiptRepositoryImpl
import com.hyeonsu.billsplitter.domain.repository.ExchangeRateRepository
import com.hyeonsu.billsplitter.domain.repository.ExpenseRepository
import com.hyeonsu.billsplitter.domain.repository.LlmRepository
import com.hyeonsu.billsplitter.domain.repository.OcrRepository
import com.hyeonsu.billsplitter.domain.repository.ReceiptRepository
import com.hyeonsu.billsplitter.util.Constants
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * AppModule — 앱 전체 의존성 주입 모듈 (DI 그래프의 루트)
 *
 * [발표 포인트]
 * 이 모듈은 Hilt 의존성 그래프의 핵심으로, Room 데이터베이스와
 * Repository 구현체들의 바인딩을 담당합니다.
 *
 * 클린 아키텍처에서의 역할:
 * → Domain 계층은 Repository 인터페이스만 알고 있습니다.
 * → Data 계층에 실제 구현체(RepositoryImpl)가 있습니다.
 * → DI 모듈(이 파일)이 인터페이스와 구현체를 연결(바인딩)합니다.
 * → 이 구조 덕분에 Domain 계층은 Data 계층에 의존하지 않습니다. (의존성 역전 원칙)
 *
 * 의존성 그래프 시각화:
 *
 *   [AppModule]
 *       │
 *       ├── AppDatabase (Room) ─── ReceiptDao
 *       │                              │
 *       ├── OcrRepository ◄───── OcrRepositoryImpl
 *       │
 *       ├── ExchangeRateRepository ◄── ExchangeRateRepositoryImpl
 *       │                                      │
 *       │                              [NetworkModule에서 주입]
 *       │                              ExchangeRateApi ◄── Retrofit
 *       │
 *       └── ReceiptRepository ◄──── ReceiptRepositoryImpl
 *                                          │
 *                                      ReceiptDao
 *
 * Hilt 어노테이션:
 * → @Module: 의존성 제공 모듈 선언
 * → @InstallIn(SingletonComponent::class): 앱 생명주기 동안 유지
 */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    // ──────────────────────────────────────────────────────────
    // Room 데이터베이스 제공
    // ──────────────────────────────────────────────────────────

    /**
     * Room 데이터베이스 인스턴스를 제공합니다.
     *
     * [발표 포인트]
     * Room은 Android의 공식 ORM(Object-Relational Mapping) 라이브러리로,
     * SQLite 데이터베이스를 Kotlin 객체로 쉽게 다룰 수 있게 해줍니다.
     *
     * Room.databaseBuilder() 설명:
     * → 첫 번째 인자: Application Context (앱 전체에서 공유하는 Context)
     * → 두 번째 인자: AppDatabase::class.java (데이터베이스 클래스)
     * → 세 번째 인자: "billsplitter_db" (데이터베이스 파일명)
     *   → 이 이름으로 기기의 내부 저장소에 SQLite 파일이 생성됩니다
     *   → 경로: /data/data/com.hyeonsu.billsplitter/databases/billsplitter_db
     *
     * @ApplicationContext: Hilt가 Application Context를 자동으로 주입해줍니다
     * → Activity Context가 아닌 Application Context를 사용하는 이유:
     *   데이터베이스는 앱 전체 생명주기 동안 유지되어야 하므로,
     *   Activity가 종료되어도 유효한 Application Context를 사용해야 합니다.
     *
     * @param context Hilt가 주입하는 Application Context
     * @return 설정된 AppDatabase 인스턴스
     */
    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(
            context,                  // Application Context
            AppDatabase::class.java,  // 데이터베이스 추상 클래스
            Constants.Storage.DATABASE_NAME
        ).build()

    // ──────────────────────────────────────────────────────────
    // DAO (Data Access Object) 제공
    // ──────────────────────────────────────────────────────────

    /**
     * ReceiptDao 인스턴스를 제공합니다.
     *
     * [발표 포인트]
     * DAO는 데이터베이스 접근 객체(Data Access Object)의 약자로,
     * SQL 쿼리를 Kotlin 함수로 추상화한 인터페이스입니다.
     *
     * AppDatabase에서 receiptDao()를 호출하면 Room이 자동으로
     * DAO 인터페이스의 구현체를 생성하여 반환합니다.
     *
     * 왜 @Singleton이 없는가?
     * → DAO는 가벼운 객체이고, AppDatabase가 이미 싱글톤이므로
     *   DAO도 사실상 동일한 인스턴스를 반환합니다.
     * → 필요할 때마다 새로 가져와도 성능 영향이 없습니다.
     *
     * @param db Hilt가 주입하는 AppDatabase 인스턴스
     * @return ReceiptDao 인스턴스
     */
    @Provides
    fun provideReceiptDao(db: AppDatabase): ReceiptDao = db.receiptDao()

    /**
     * ExpenseDao 인스턴스를 제공합니다.
     *
     * [발표 포인트]
     * 가계부 기능의 데이터 접근 객체입니다.
     * 월별 지출 조회, 카테고리별 합계 등의 쿼리를 수행합니다.
     */
    @Provides
    fun provideExpenseDao(db: AppDatabase): ExpenseDao = db.expenseDao()

    // ──────────────────────────────────────────────────────────
    // Repository 바인딩 (인터페이스 ↔ 구현체 연결)
    // ──────────────────────────────────────────────────────────

    /**
     * OcrRepository 인터페이스의 구현체를 제공합니다.
     *
     * [발표 포인트]
     * OcrRepository는 OCR(광학 문자 인식) 기능을 추상화한 인터페이스입니다.
     * OcrRepositoryImpl은 ML Kit를 사용하여 실제 OCR을 수행하는 구현체입니다.
     *
     * 의존성 역전 원칙(DIP) 적용:
     * → UseCase(Domain 계층)는 OcrRepository 인터페이스만 알고 있습니다.
     * → 실제 구현(OcrRepositoryImpl)은 Data 계층에 있습니다.
     * → 이 함수가 둘을 연결하여, UseCase가 Data 계층에 직접 의존하지 않게 합니다.
     *
     * 테스트 용이성:
     * → 테스트 시 FakeOcrRepository를 만들어 주입하면
     *   실제 카메라 없이도 UseCase를 테스트할 수 있습니다.
     *
     * @return OcrRepositoryImpl 인스턴스 (OcrRepository 타입으로 반환)
     */
    @Provides
    @Singleton
    fun provideOcrRepository(): OcrRepository = OcrRepositoryImpl()

    /**
     * ExchangeRateRepository 인터페이스의 구현체를 제공합니다.
     *
     * [발표 포인트]
     * ExchangeRateRepository는 환율 정보를 가져오는 기능을 추상화한 인터페이스입니다.
     * ExchangeRateRepositoryImpl은 open.er-api.com API를 호출하여
     * 실시간 환율을 가져오는 구현체입니다.
     *
     * 의존성 흐름:
     *   NetworkModule.provideExchangeRateApi() → ExchangeRateApi
     *       → (Hilt 자동 주입) → 이 함수의 api 파라미터
     *       → ExchangeRateRepositoryImpl(api)
     *       → ExchangeRateRepository (인터페이스 타입으로 반환)
     *
     * 이렇게 하면 ViewModel이나 UseCase는 API 호출 방식을 전혀 모른 채로
     * ExchangeRateRepository 인터페이스만 사용하여 환율을 조회할 수 있습니다.
     *
     * @param api Hilt가 NetworkModule에서 주입하는 ExchangeRateApi 인스턴스
     * @return ExchangeRateRepositoryImpl 인스턴스 (ExchangeRateRepository 타입으로 반환)
     */
    @Provides
    @Singleton
    fun provideExchangeRateRepository(api: ExchangeRateApi): ExchangeRateRepository =
        ExchangeRateRepositoryImpl(api)

    /**
     * ReceiptRepository 인터페이스의 구현체를 제공합니다.
     *
     * [발표 포인트]
     * ReceiptRepository는 영수증 데이터의 CRUD(생성, 조회, 수정, 삭제)를
     * 추상화한 인터페이스입니다.
     * ReceiptRepositoryImpl은 Room DAO를 사용하여 로컬 데이터베이스에
     * 영수증 데이터를 저장하고 조회하는 구현체입니다.
     *
     * 의존성 흐름:
     *   provideAppDatabase() → AppDatabase
     *       → provideReceiptDao() → ReceiptDao
     *       → (Hilt 자동 주입) → 이 함수의 receiptDao 파라미터
     *       → ReceiptRepositoryImpl(receiptDao)
     *       → ReceiptRepository (인터페이스 타입으로 반환)
     *
     * @param receiptDao Hilt가 주입하는 ReceiptDao 인스턴스
     * @return ReceiptRepositoryImpl 인스턴스 (ReceiptRepository 타입으로 반환)
     */
    @Provides
    @Singleton
    fun provideReceiptRepository(receiptDao: ReceiptDao): ReceiptRepository =
        ReceiptRepositoryImpl(receiptDao)

    // ──────────────────────────────────────────────────────────
    // LLM Repository 바인딩 (생성형 AI 파싱 보정)
    // ──────────────────────────────────────────────────────────

    /**
     * LlmRepository 인터페이스의 구현체를 제공합니다.
     *
     * [발표 포인트]
     * LlmRepository는 생성형 AI(Gemini)를 활용한 영수증 파싱 보정을
     * 추상화한 인터페이스입니다.
     * LlmRepositoryImpl은 Gemini API를 호출하여 비정형 영수증을
     * 파싱하는 구현체입니다.
     *
     * 의존성 흐름:
     *   NetworkModule.provideGeminiApi() → GeminiApi
     *       → (Hilt 자동 주입) → 이 함수의 api 파라미터
     *       → LlmRepositoryImpl(api)
     *       → LlmRepository (인터페이스 타입으로 반환)
     *
     * @param api Hilt가 NetworkModule에서 주입하는 GeminiApi 인스턴스
     * @return LlmRepositoryImpl 인스턴스 (LlmRepository 타입으로 반환)
     */
    @Provides
    @Singleton
    fun provideLlmRepository(api: GeminiApi): LlmRepository =
        LlmRepositoryImpl(api)

    // ──────────────────────────────────────────────────────────
    // Expense Repository 바인딩 (가계부 — 지출 기록)
    // ──────────────────────────────────────────────────────────

    /**
     * ExpenseRepository 인터페이스의 구현체를 제공합니다.
     *
     * [발표 포인트]
     * ExpenseRepository는 가계부 지출 데이터의 CRUD와
     * 월별/카테고리별 집계를 추상화한 인터페이스입니다.
     * ExpenseRepositoryImpl은 Room DAO를 사용하여 로컬 DB에
     * 지출 데이터를 저장하고 Flow로 실시간 조회합니다.
     *
     * @param expenseDao Hilt가 주입하는 ExpenseDao 인스턴스
     * @return ExpenseRepositoryImpl 인스턴스 (ExpenseRepository 타입으로 반환)
     */
    @Provides
    @Singleton
    fun provideExpenseRepository(expenseDao: ExpenseDao): ExpenseRepository =
        ExpenseRepositoryImpl(expenseDao)
}
