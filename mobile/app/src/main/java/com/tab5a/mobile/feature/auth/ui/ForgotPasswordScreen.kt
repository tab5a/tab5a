package com.tab5a.mobile.feature.auth.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.R
import com.tab5a.mobile.feature.auth.AuthUiState
import com.tab5a.mobile.feature.auth.AuthViewModel
import com.tab5a.mobile.ui.theme.*

// stateful container for auth-04 password reset
@Composable
fun ForgotPasswordScreen(
    viewModel: AuthViewModel,
    onBackToLogin: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    Tab5aTheme {
        ForgotPasswordContent(
            uiState = uiState,
            onSendLink = { email -> viewModel.sendPasswordReset(email) },
            onBackToLogin = onBackToLogin
        )
    }
}

@Composable
fun ForgotPasswordContent(
    uiState: AuthUiState,
    onSendLink: (email: String) -> Unit,
    onBackToLogin: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()

    var email by rememberSaveable { mutableStateOf("") }

    val fieldShape = RoundedCornerShape(16.dp)

    Surface(modifier = Modifier.fillMaxSize(), color = HarissaRed) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_tabkha_logo),
                contentDescription = "tabخa Logo",
                modifier = Modifier.size(104.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Reset password",
                fontSize = 28.sp,
                fontWeight = FontWeight.Black,
                color = Color.White
            )
            Text(
                text = "Enter your email and we will send you a link to choose a new password",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = SteamCream,
                modifier = Modifier.padding(top = 4.dp, bottom = 28.dp)
            )

            OutlinedTextField(
                value = email,
                onValueChange = { email = it.filterNot { ch -> ch == '\r' || ch == '\n' } },
                label = { Text("Email address") },
                singleLine = true,
                enabled = !uiState.isLoading,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        // the keyboard Done key must respect the same guard as the button
                        if (!uiState.isLoading) {
                            focusManager.clearFocus()
                            onSendLink(email)
                        }
                    }
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Tab5aTextPrimary,
                    unfocusedTextColor = Tab5aTextPrimary,
                    focusedContainerColor = Tab5aSurface,
                    unfocusedContainerColor = Tab5aSurface,
                    focusedLabelColor = SteamCream,
                    unfocusedLabelColor = Tab5aTextSecondary,
                    focusedBorderColor = Tab5aSurface,
                    unfocusedBorderColor = Color.Transparent
                ),
                shape = fieldShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp)
                    .shadow(4.dp, fieldShape)
            )

            if (uiState.errorMessage != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                        .shadow(4.dp, RoundedCornerShape(12.dp))
                ) {
                    Text(
                        text = uiState.errorMessage ?: "",
                        color = HarissaRed,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            // confirmation banner (cream card, same look as the warning card)
            if (uiState.infoMessage != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SteamCream),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                        .shadow(4.dp, RoundedCornerShape(12.dp))
                ) {
                    Text(
                        text = uiState.infoMessage ?: "",
                        color = PotBrown,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            Button(
                onClick = {
                    focusManager.clearFocus()
                    onSendLink(email)
                },
                enabled = !uiState.isLoading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    disabledContainerColor = Color.White.copy(alpha = 0.6f)
                ),
                shape = fieldShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .shadow(8.dp, fieldShape)
            ) {
                if (uiState.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = HarissaRed,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = "Send reset link",
                        color = HarissaRed,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            TextButton(
                onClick = onBackToLogin,
                contentPadding = PaddingValues(0.dp)
            ) {
                Text(
                    text = "Back to login",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    textDecoration = TextDecoration.Underline
                )
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun ForgotPasswordScreenPreview() {
    Tab5aTheme {
        ForgotPasswordContent(
            uiState = AuthUiState(),
            onSendLink = {},
            onBackToLogin = {}
        )
    }
}
