package com.hyeonsu.billsplitter.di

import com.hyeonsu.billsplitter.data.remote.ExchangeRateApi
import com.hyeonsu.billsplitter.data.remote.GeminiApi
import javax.inject.Named
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import com.hyeonsu.billsplitter.util.Constants
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

/**
 * NetworkModule — Retrofit + OkHttp 네트워크 의존성 모듈
 *
 * [발표 포인트]
 * 이 모듈은 Hilt 의존성 주입 프레임워크에서 네트워크 관련 객체들을
 * 제공(Provide)하는 역할을 합니다.
 *
 * 왜 DI(의존성 주입)를 사용하는가?
 * → 객체 생성 로직을 한 곳에 모아 관리할 수 있습니다.
 * → 테스트 시 Mock 객체로 쉽게 교체할 수 있습니다.
 * → 싱글톤 관리를 Hilt가 자동으로 해줍니다.
 *
 * Hilt 어노테이션 설명:
 * → @Module: 이 클래스가 Hilt에 의존성을 제공하는 모듈임을 선언합니다.
 * → @InstallIn(SingletonComponent::class): 앱 전체 생명주기 동안 유지되는
 *   싱글톤 컴포넌트에 이 모듈을 설치합니다.
 *
 * 제공하는 의존성 체인:
 *   Moshi → OkHttpClient → Retrofit → ExchangeRateApi
 *   (JSON 파서)  (HTTP 클라이언트) (REST 클라이언트) (API 인터페이스)
 *
 * 사용하는 외부 라이브러리:
 * → OkHttp: Square사의 HTTP 클라이언트 (타임아웃, 인터셉터, 캐시 지원)
 * → Retrofit: Square사의 REST API 클라이언트 (인터페이스 기반 선언적 API 호출)
 * → Moshi: Square사의 JSON 파서 (Kotlin 데이터 클래스와의 호환성 우수)
 */
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    // ──────────────────────────────────────────────────────────
    // Moshi (JSON 파서) 제공
    // ──────────────────────────────────────────────────────────

    /**
     * Moshi JSON 파서 인스턴스를 제공합니다.
     *
     * [발표 포인트]
     * Moshi는 JSON ↔ Kotlin 객체 변환을 담당하는 라이브러리입니다.
     * KotlinJsonAdapterFactory를 추가하면 Kotlin 데이터 클래스의
     * default parameter, nullable 타입 등을 올바르게 처리합니다.
     *
     * 왜 Gson 대신 Moshi인가?
     * → Moshi는 Kotlin을 네이티브로 지원합니다 (null 안전성, 기본값 등)
     * → Gson은 Java 기반이라 Kotlin과 호환 시 예상치 못한 버그가 발생할 수 있습니다
     * → Square사에서 Retrofit과 함께 사용하도록 설계했습니다
     *
     * @Singleton: 앱 전체에서 하나의 인스턴스만 생성합니다
     * @Provides: Hilt에게 이 함수가 의존성을 제공함을 알립니다
     *
     * @return 설정된 Moshi 인스턴스
     */
    @Provides
    @Singleton
    fun provideMoshi(): Moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())  // Kotlin 데이터 클래스 지원 어댑터 추가
        .build()

    // ──────────────────────────────────────────────────────────
    // OkHttpClient (HTTP 클라이언트) 제공
    // ──────────────────────────────────────────────────────────

    /**
     * OkHttpClient 인스턴스를 제공합니다.
     *
     * [발표 포인트]
     * OkHttpClient는 실제 HTTP 요청을 보내는 클라이언트입니다.
     * Retrofit은 내부적으로 OkHttpClient를 사용하여 네트워크 통신을 합니다.
     *
     * 타임아웃 설정 (10초):
     * → connectTimeout: 서버에 연결하기까지 최대 10초 대기
     *   (네트워크가 느리거나 서버가 응답하지 않는 경우 방지)
     * → readTimeout: 데이터를 읽기까지 최대 10초 대기
     *   (서버가 응답은 했지만 데이터 전송이 느린 경우 방지)
     *
     * 확장 가능성:
     * → 추후 로깅 인터셉터(HttpLoggingInterceptor)를 추가하여
     *   디버그 시 네트워크 요청/응답을 로그로 확인할 수 있습니다
     * → 캐시 설정을 추가하여 동일한 요청에 대해 캐시된 응답을 반환할 수 있습니다
     *
     * @return 설정된 OkHttpClient 인스턴스
     */
    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(Constants.Network.CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(Constants.Network.READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    // ──────────────────────────────────────────────────────────
    // Retrofit (REST API 클라이언트) 제공
    // ──────────────────────────────────────────────────────────

    /**
     * Retrofit 인스턴스를 제공합니다.
     *
     * [발표 포인트]
     * Retrofit은 REST API 호출을 Kotlin 인터페이스로 선언적으로 정의할 수 있게 해줍니다.
     * 내부적으로 OkHttpClient를 사용하여 HTTP 요청을 보내고,
     * Moshi를 사용하여 JSON 응답을 Kotlin 객체로 변환합니다.
     *
     * baseUrl 설명:
     * → "https://open.er-api.com/"은 무료 환율 API 서비스입니다
     * → 이 URL을 기본으로 하고, 엔드포인트 경로는 ExchangeRateApi 인터페이스에서 지정합니다
     * → 예: baseUrl + "v6/latest/USD" → "https://open.er-api.com/v6/latest/USD"
     *
     * 의존성 주입의 장점이 드러나는 부분:
     * → provideRetrofit() 함수의 파라미터로 okHttpClient와 moshi를 받습니다
     * → Hilt가 자동으로 위에서 정의한 provideOkHttpClient()와 provideMoshi()의
     *   반환값을 주입해줍니다 (개발자가 직접 연결할 필요 없음)
     *
     * @param okHttpClient Hilt가 주입하는 OkHttpClient 인스턴스
     * @param moshi Hilt가 주입하는 Moshi 인스턴스
     * @return 설정된 Retrofit 인스턴스
     */
    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient, moshi: Moshi): Retrofit = Retrofit.Builder()
        .baseUrl(Constants.Network.EXCHANGE_RATE_BASE_URL)
        .client(okHttpClient)                                    // HTTP 클라이언트 설정
        .addConverterFactory(MoshiConverterFactory.create(moshi)) // JSON 변환기 설정
        .build()

    // ──────────────────────────────────────────────────────────
    // ExchangeRateApi (API 인터페이스 구현체) 제공
    // ──────────────────────────────────────────────────────────

    /**
     * ExchangeRateApi 인터페이스의 구현체를 제공합니다.
     *
     * [발표 포인트]
     * Retrofit의 create() 메서드는 동적 프록시(Dynamic Proxy) 패턴을 사용하여
     * 인터페이스의 구현체를 런타임에 자동 생성합니다.
     *
     * 개발자는 ExchangeRateApi 인터페이스만 정의하면 되고,
     * 실제 HTTP 요청 코드는 Retrofit이 자동으로 만들어줍니다.
     * → 이것이 Retrofit의 핵심 장점이자 선언적 API 호출의 의미입니다.
     *
     * 의존성 체인의 최종 단계:
     *   Moshi + OkHttpClient → Retrofit → ExchangeRateApi
     *   이 ExchangeRateApi를 Repository에서 주입받아 사용합니다.
     *
     * @param retrofit Hilt가 주입하는 Retrofit 인스턴스
     * @return ExchangeRateApi 인터페이스의 구현체
     */
    @Provides
    @Singleton
    fun provideExchangeRateApi(retrofit: Retrofit): ExchangeRateApi =
        retrofit.create(ExchangeRateApi::class.java)

    // ──────────────────────────────────────────────────────────
    // Gemini API (생성형 AI) 제공
    // ──────────────────────────────────────────────────────────

    /**
     * Gemini API용 별도 Retrofit 인스턴스를 제공합니다.
     *
     * [발표 포인트]
     * 환율 API와 Gemini API는 baseUrl이 다르므로
     * @Named 어노테이션으로 구분하여 별도의 Retrofit 인스턴스를 생성합니다.
     *
     * Gemini API baseUrl: https://generativelanguage.googleapis.com/
     * 환율 API baseUrl: https://open.er-api.com/
     *
     * @Named("gemini"): 같은 타입(Retrofit)의 여러 인스턴스를 구분하는 Hilt 어노테이션
     */
    @Provides
    @Singleton
    @Named("gemini")
    fun provideGeminiRetrofit(okHttpClient: OkHttpClient, moshi: Moshi): Retrofit =
        Retrofit.Builder()
            .baseUrl(Constants.Network.GEMINI_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()

    /**
     * GeminiApi 인터페이스의 구현체를 제공합니다.
     *
     * [발표 포인트]
     * Gemini 2.0 Flash 모델을 사용하여 빠르고 가벼운 파싱 보정을 수행합니다.
     * API 키는 BuildConfig에서 관리하여 소스코드 노출을 방지합니다.
     */
    @Provides
    @Singleton
    fun provideGeminiApi(@Named("gemini") retrofit: Retrofit): GeminiApi =
        retrofit.create(GeminiApi::class.java)
}
