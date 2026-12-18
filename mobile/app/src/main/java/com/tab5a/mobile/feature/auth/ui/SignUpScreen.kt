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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.R
import com.tab5a.mobile.feature.auth.AuthUiState
import com.tab5a.mobile.feature.auth.AuthViewModel
import com.tab5a.mobile.ui.theme.*

// stateful container for auth-01 email sign up
@Composable
fun SignUpScreen(
    viewModel: AuthViewModel,
    onBackToLogin: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    Tab5aTheme {
        SignUpContent(
            uiState = uiState,
            onSignUp = { name, email, password ->
                viewModel.signUpWithEmail(email, password, name)
            },
            onClearMessages = viewModel::clearMessages,
            onBackToLogin = onBackToLogin
        )
    }
}

@Composable
fun SignUpContent(
    uiState: AuthUiState,
    onSignUp: (name: String, email: String, pass: String) -> Unit,
    onClearMessages: () -> Unit = {},
    onBackToLogin: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()

    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    // the password is deliberately not saved: rememberSaveable would write it to the saved-state Bundle
    var password by remember { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color(0xFF1F2937),
        unfocusedTextColor = Color(0xFF1F2937),
        focusedContainerColor = Color.White,
        unfocusedContainerColor = Color.White,
        focusedLabelColor = SteamCream,
        unfocusedLabelColor = Color(0xFF6B7280),
        focusedBorderColor = Color.White,
        unfocusedBorderColor = Color.Transparent
    )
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
                contentDescription = "Tabkha Logo",
                modifier = Modifier.size(100.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Create account",
                fontSize = 28.sp,
                fontWeight = FontWeight.Black,
                color = Color.White
            )
            Text(
                text = "Join Tabkha and enjoy authentic home-cooked food",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = SteamCream,
                modifier = Modifier.padding(top = 4.dp, bottom = 28.dp)
            )

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it.filterNot { ch -> ch == '\r' || ch == '\n' }
                    if (uiState.errorMessage != null) onClearMessages()
                },
                label = { Text("Name") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                ),
                colors = fieldColors,
                shape = fieldShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp)
                    .shadow(4.dp, fieldShape)
            )

            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it.filterNot { ch -> ch == '\r' || ch == '\n' }
                    if (uiState.errorMessage != null) onClearMessages()
                },
                label = { Text("Email address") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                ),
                colors = fieldColors,
                shape = fieldShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp)
                    .shadow(4.dp, fieldShape)
            )

            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it.filterNot { ch -> ch == '\r' || ch == '\n' }
                    if (uiState.errorMessage != null) onClearMessages()
                },
                label = { Text("Password (min 6 characters)") },
                singleLine = true,
                visualTransformation =
                    if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        focusManager.clearFocus()
                        onSignUp(name, email, password)
                    }
                ),
                trailingIcon = {
                    TextButton(onClick = { passwordVisible = !passwordVisible }) {
                        Text(
                            text = if (passwordVisible) "Hide" else "Show",
                            color = HarissaRedDark,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                colors = fieldColors,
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

            // warning banner (e.g. the verification email could not be sent): cream card so it
            // reads differently from the white error card
            if (uiState.warningMessage != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SteamCream),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                        .shadow(4.dp, RoundedCornerShape(12.dp))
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

            Button(
                onClick = {
                    focusManager.clearFocus()
                    onSignUp(name, email, password)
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
                        text = "Sign Up",
                        color = HarissaRed,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Already have an account? ",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 14.sp
                )
                TextButton(
                    onClick = onBackToLogin,
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text(
                        text = "Log in",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        textDecoration = TextDecoration.Underline
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun SignUpScreenPreview() {
    Tab5aTheme {
        SignUpContent(
            uiState = AuthUiState(),
            onSignUp = { _, _, _ -> },
            onBackToLogin = {}
        )
    }
}
