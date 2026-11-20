package com.tab5a.mobile.feature.auth.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.feature.auth.AuthViewModel
import com.tab5a.mobile.ui.theme.PotBrown
import com.tab5a.mobile.ui.theme.SteamCream

/**
 * Placeholder Role / Home Screen
 * Used for Milestone 1 TA Demo (proves role-based access AUTH-07)
 */
@Composable
fun RoleHomeScreen(viewModel: AuthViewModel, onLogout: () -> Unit) {
    val uiState by viewModel.uiState.collectAsState()

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        // warnings that appear after sign-up/login (verification email not sent, backend sync failed)
        if (uiState.warningMessage != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = SteamCream),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Text(
                    text = uiState.warningMessage ?: "",
                    color = PotBrown,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }

        // TODO: Display user role and TA demo test buttons here
        Text("Tab5a Mobile Role Screen (Placeholder)")
    }
}
