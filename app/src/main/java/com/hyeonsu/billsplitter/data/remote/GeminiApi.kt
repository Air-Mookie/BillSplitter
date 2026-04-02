package com.hyeonsu.billsplitter.data.remote

import com.hyeonsu.billsplitter.data.remote.dto.GeminiRequest
import com.hyeonsu.billsplitter.data.remote.dto.GeminiResponse
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query

/**
 * ========================================================================
 * GeminiApi — Google Gemini 생성형 AI API 인터페이스
 * ========================================================================
 *
 * [발표 포인트]
 * Retrofit을 사용하여 Gemini API를 Kotlin 인터페이스로 추상화했습니다.
 * 이렇게 하면 API 호출을 일반 함수 호출처럼 사용할 수 있어
 * 코드 가독성이 높아지고 유지보수가 쉬워집니다.
 *
 * [API 엔드포인트]
 * POST https://generativelanguage.googleapis.com/v1beta/
 *      models/gemini-2.0-flash:generateContent?key={API_KEY}
 *
 * → Gemini 2.0 Flash 모델: 빠르고 가벼운 모델 (영수증 파싱에 적합)
 * → API 키는 BuildConfig에서 관리 (소스코드에 하드코딩 금지)
 *
 * [보안 주의]
 * API 키를 소스코드에 직접 넣지 않고, local.properties 또는
 * BuildConfig를 통해 관리합니다.
 * → local.properties: GEMINI_API_KEY=your_key_here
 * → build.gradle: buildConfigField("String", "GEMINI_API_KEY", ...)
 */
interface GeminiApi {

    /**
     * Gemini 모델에 콘텐츠 생성을 요청합니다.
     *
     * @param request 요청 본문 (프롬프트 텍스트 포함)
     * @param apiKey  API 인증 키 (Query 파라미터로 전달)
     * @return Gemini 응답 (생성된 텍스트 포함)
     */
    @POST("v1beta/models/gemini-2.0-flash:generateContent")
    suspend fun generateContent(
        @Body request: GeminiRequest,
        @Query("key") apiKey: String = com.hyeonsu.billsplitter.BuildConfig.GEMINI_API_KEY
    ): GeminiResponse
}
