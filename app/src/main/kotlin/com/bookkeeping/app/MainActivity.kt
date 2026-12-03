package com.bookkeeping.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bookkeeping.app.theme.SkinHost
import com.bookkeeping.app.theme.skinColors

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            SkinHost {
                val colors = skinColors()
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(colors.background)
                        // 消费系统栏 insets，避免内容被状态栏/导航栏遮挡
                        .systemBarsPadding()
                        .padding(16.dp),
                ) {
                    Text("Bookkeeping 骨架已就绪", color = colors.onBackground)
                }
            }
        }
    }
}
