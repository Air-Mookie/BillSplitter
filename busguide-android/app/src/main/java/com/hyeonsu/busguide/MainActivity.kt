package com.hyeonsu.busguide

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Text
import com.hyeonsu.busguide.presentation.theme.BusGuideTheme
import dagger.hilt.android.AndroidEntryPoint

/** BusGuide 메인 액티비티 — Task 18에서 완성 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            BusGuideTheme {
                Text("BusGuide 로딩 중...")
            }
        }
    }
}
