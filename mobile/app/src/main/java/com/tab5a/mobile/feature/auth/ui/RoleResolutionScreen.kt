package com.tab5a.mobile.feature.auth.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.ui.components.AnimatedTab5aLogo
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.Tab5aTheme

@Composable
fun RoleResolutionScreen(
    isLoading: Boolean,
    warningMessage: String?,
    onRetry: () -> Unit,
    onLogout: () -> Unit
) {
    Tab5aTheme {
        Scaffold(containerColor = Color(0xFFFAF8F5)) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                AnimatedTab5aLogo(
                    size = 104.dp,
                    isAnimating = isLoading
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Tab5a",
                    color = HarissaRed,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(14.dp))
                if (isLoading) {
                    Text(
                        text = "Verifying your account…",
                        color = Tab5aTextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    Text(
                        text = "We couldn’t verify your account access.",
                        color = Tab5aTextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = warningMessage
                            ?: "Please check your connection and try again.",
                        color = Tab5aTextSecondary,
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.height(20.dp))
                    Button(onClick = onRetry) {
                        Text("Retry")
                    }
                }
                TextButton(onClick = onLogout) {
                    Text("Sign out", color = Tab5aTextSecondary)
                }
            }
        }
    }
}
