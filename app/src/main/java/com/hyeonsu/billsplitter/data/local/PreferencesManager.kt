package com.hyeonsu.billsplitter.data.local

/*
 * ============================================================================
 *  PreferencesManager.kt — SharedPreferences 기반 앱 설정 관리자
 * ============================================================================
 *
 *  [클래스 개요]
 *  앱의 사용자 설정(다크모드, 기본 통화, 팁 비율, 카드 수수료 등)을
 *  SharedPreferences에 저장하고 읽는 관리 클래스이다.
 *
 *  [기술적 의미]
 *  - SharedPreferences는 Android의 경량 Key-Value 저장소이다.
 *    → XML 파일 형태로 /data/data/패키지명/shared_prefs/ 에 저장된다.
 *    → Room DB보다 단순한 설정값 저장에 적합하다.
 *
 *  - Kotlin property delegation (get/set)을 활용하여
 *    SharedPreferences 읽기/쓰기를 프로퍼티 접근처럼 사용할 수 있다.
 *    예: preferencesManager.isDarkMode = true  // SharedPreferences에 자동 저장
 *        val mode = preferencesManager.isDarkMode  // SharedPreferences에서 자동 읽기
 *
 *  [왜 SharedPreferences를 선택했는가?]
 *  1. 설정값은 단순한 원시 타입(Boolean, String, Float)이다.
 *     → Room DB를 사용하면 과도한 설계(over-engineering)가 된다.
 *  2. 즉시 읽기/쓰기가 가능하다 (코루틴 불필요).
 *  3. 앱 시작 시 빠르게 설정을 로드할 수 있다.
 *
 *  [DataStore와의 비교]
 *  Jetpack DataStore가 더 현대적인 대안이지만,
 *  이 프로젝트에서는 학습 목적으로 SharedPreferences를 사용한다.
 *  프로덕션에서는 DataStore(Proto/Preferences) 마이그레이션을 고려할 수 있다.
 *
 *  [Hilt 통합]
 *  - @Singleton: 앱 전체에서 하나의 인스턴스만 생성된다.
 *  - @ApplicationContext: Application 레벨의 Context를 주입받는다.
 *    → Activity Context를 사용하면 메모리 누수 위험이 있으므로 반드시 Application Context를 사용한다.
 * ============================================================================
 */

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 앱 설정을 SharedPreferences로 관리하는 싱글턴 클래스.
 *
 * Hilt가 Application Context를 주입하여 인스턴스를 생성한다.
 * 각 설정값은 Kotlin 프로퍼티로 노출되어 getter/setter로 자연스럽게 접근 가능하다.
 *
 * @param context Application Context (Hilt @ApplicationContext로 주입)
 */
@Singleton  // 앱 전체에서 하나의 인스턴스만 존재 (설정 일관성 보장)
class PreferencesManager @Inject constructor(
    @ApplicationContext context: Context  // Activity가 아닌 Application Context 사용 (메모리 누수 방지)
) {

    /**
     * SharedPreferences 인스턴스.
     *
     * "billsplitter_prefs" 이름의 XML 파일로 저장된다.
     * MODE_PRIVATE: 이 앱에서만 접근 가능 (다른 앱은 읽을 수 없음).
     */
    private val prefs: SharedPreferences =
        context.getSharedPreferences(com.hyeonsu.billsplitter.util.Constants.Storage.PREFERENCES_NAME, Context.MODE_PRIVATE)

    // ── 다크 모드 설정 ─────────────────────────────────────────────────────

    /**
     * 다크 모드 활성화 여부.
     *
     * [동작]
     * - get: SharedPreferences에서 "dark_mode" 키의 Boolean 값을 읽는다. 기본값: false
     * - set: SharedPreferences에 "dark_mode" 키로 Boolean 값을 저장한다.
     *   → apply()를 사용하여 비동기로 디스크에 기록한다 (UI 차단 없음).
     *   → commit()과 달리 apply()는 메인 스레드에서 호출해도 안전하다.
     *
     * [사용 예시]
     * preferencesManager.isDarkMode = true  // 다크 모드 활성화
     * if (preferencesManager.isDarkMode) { ... }  // 다크 모드 확인
     */
    var isDarkMode: Boolean
        get() = prefs.getBoolean(KEY_DARK_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_DARK_MODE, value).apply()

    // ── 기본 통화 설정 ─────────────────────────────────────────────────────

    /**
     * 기본 통화 코드 (ISO 4217).
     *
     * 새 영수증 생성 시 자동으로 설정되는 통화이다.
     * 기본값: "KRW" (한국 원화)
     *
     * [사용 시나리오]
     * 사용자가 주로 사용하는 통화를 설정하면,
     * 매번 영수증 스캔 시 통화를 선택하지 않아도 된다.
     * 해외 여행 시 "JPY"나 "USD"로 변경하여 사용한다.
     */
    var defaultCurrency: String
        get() = prefs.getString(KEY_DEFAULT_CURRENCY, "KRW") ?: "KRW"
        set(value) = prefs.edit().putString(KEY_DEFAULT_CURRENCY, value).apply()

    // ── 기본 팁 비율 설정 ──────────────────────────────────────────────────

    /**
     * 기본 팁 비율 (퍼센트 단위).
     *
     * 기본값: 0f (한국에서는 팁 문화가 없으므로 0%)
     * 미국 여행 시 15.0f 또는 20.0f로 설정하면 편리하다.
     *
     * [정산 계산에서의 역할]
     * 총 결제 금액 = 소계 + 세금 - 할인 + (소계 * tipPercent / 100)
     */
    var defaultTipPercent: Float
        get() = prefs.getFloat(KEY_DEFAULT_TIP, 0f)
        set(value) = prefs.edit().putFloat(KEY_DEFAULT_TIP, value).apply()

    // ── 기본 카드 수수료 설정 ──────────────────────────────────────────────

    /**
     * 기본 해외 카드 결제 수수료 비율 (퍼센트 단위).
     *
     * 기본값: 1.2f (대부분의 한국 카드사 해외 결제 수수료가 약 1.0~1.5%)
     *
     * [기술적 의미]
     * 해외에서 카드 결제 시 카드사가 부과하는 수수료를 반영하여
     * 실제 부담 금액을 더 정확하게 계산한다.
     * 예: 100 USD 결제 시 실제 청구 금액 = 100 * (1 + 1.2/100) = 101.2 USD 상당
     *
     * [사용 시나리오]
     * 정산 시 "실제 카드 청구 예상 금액"을 함께 표시하여
     * 참여자 간 정확한 정산이 가능하도록 한다.
     */
    var defaultCardFeePercent: Float
        get() = prefs.getFloat(KEY_DEFAULT_CARD_FEE, 1.2f)
        set(value) = prefs.edit().putFloat(KEY_DEFAULT_CARD_FEE, value).apply()

    /**
     * SharedPreferences 키 상수 모음.
     *
     * [왜 companion object에 상수를 모아두는가?]
     * 1. 키 문자열 오타를 방지한다 (한 곳에서 관리).
     * 2. 키를 변경할 때 한 곳만 수정하면 된다.
     * 3. const val은 컴파일 타임 상수이므로 런타임 오버헤드가 없다.
     */
    companion object {
        private const val KEY_DARK_MODE = "dark_mode"                  // 다크 모드 키
        private const val KEY_DEFAULT_CURRENCY = "default_currency"    // 기본 통화 키
        private const val KEY_DEFAULT_TIP = "default_tip_percent"      // 기본 팁 비율 키
        private const val KEY_DEFAULT_CARD_FEE = "default_card_fee_percent"  // 기본 카드 수수료 키
    }
}
