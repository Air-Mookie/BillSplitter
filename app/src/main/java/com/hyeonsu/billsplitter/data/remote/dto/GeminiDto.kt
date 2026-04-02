package com.hyeonsu.billsplitter.data.remote.dto

import com.squareup.moshi.JsonClass

/**
 * ========================================================================
 * Gemini API DTO (Data Transfer Object) 모음
 * ========================================================================
 *
 * [발표 포인트]
 * Gemini API의 요청/응답 JSON 구조를 Kotlin 데이터 클래스로 매핑합니다.
 * Moshi의 @JsonClass 어노테이션으로 JSON ↔ Kotlin 자동 변환을 수행합니다.
 *
 * [요청 구조]
 * {
 *   "contents": [{
 *     "parts": [{"text": "프롬프트 텍스트"}]
 *   }]
 * }
 *
 * [응답 구조]
 * {
 *   "candidates": [{
 *     "content": {
 *       "parts": [{"text": "생성된 응답 텍스트"}]
 *     }
 *   }]
 * }
 */

// ── 요청(Request) DTO ──

/** Gemini API 요청 최상위 객체 */
@JsonClass(generateAdapter = true)
data class GeminiRequest(
    val contents: List<GeminiContent>
)

/** 요청/응답의 콘텐츠 블록 (parts 배열 포함) */
@JsonClass(generateAdapter = true)
data class GeminiContent(
    val parts: List<GeminiPart>
)

/** 콘텐츠의 개별 파트 (텍스트) */
@JsonClass(generateAdapter = true)
data class GeminiPart(
    val text: String
)

// ── 응답(Response) DTO ──

/** Gemini API 응답 최상위 객체 */
@JsonClass(generateAdapter = true)
data class GeminiResponse(
    val candidates: List<GeminiCandidate>
)

/** 응답 후보 (여러 후보 중 첫 번째를 사용) */
@JsonClass(generateAdapter = true)
data class GeminiCandidate(
    val content: GeminiContent
)
