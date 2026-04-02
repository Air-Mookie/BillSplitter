package com.hyeonsu.billsplitter

/**
 * ============================================================
 * 📱 BillSplitter Application 클래스 — Hilt 진입점
 * ============================================================
 *
 * @HiltAndroidApp 어노테이션이 붙은 Application 클래스.
 * Hilt의 의존성 주입(DI) 컨테이너를 앱 전체에서 사용할 수 있게 합니다.
 *
 * [발표 포인트]
 * - Hilt는 Dagger를 기반으로 한 Android 전용 DI 프레임워크
 * - @HiltAndroidApp이 붙은 Application 클래스가 DI의 루트 역할
 * - 이 한 줄의 어노테이션으로 앱 전체의 의존성 그래프가 자동 생성됩니다
 * ============================================================
 */

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class BillSplitterApp : Application()
