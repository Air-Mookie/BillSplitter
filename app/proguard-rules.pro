# ============================================================
# BillSplitter ProGuard 규칙
# ============================================================
# 릴리즈 빌드에서 코드를 축소하고 난독화할 때 사용

# ── Moshi (JSON 파서) ──
# Moshi가 리플렉션으로 data class를 생성하므로 난독화 방지
-keep class com.hyeonsu.billsplitter.data.remote.dto.** { *; }

# ── Retrofit ──
-keepattributes Signature
-keepattributes *Annotation*

# ── Room Entity ──
-keep class com.hyeonsu.billsplitter.data.local.db.entity.** { *; }

# ── Coroutines ──
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
