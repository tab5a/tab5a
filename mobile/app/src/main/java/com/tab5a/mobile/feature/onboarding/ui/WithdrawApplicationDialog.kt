package com.tab5a.mobile.feature.onboarding.ui

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.ui.theme.Tab5aOnError
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary

// vend-03 (TAB-55 / TAB-164): confirmation dialog before withdrawing a PENDING application
@Composable
fun WithdrawApplicationDialog(
    kitchenName: String,
    isWithdrawing: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isWithdrawing) onDismiss() },
        containerColor = Color.White,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = "Withdraw Application?",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = Tab5aTextPrimary
            )
        },
        text = {
            Text(
                text = "Are you sure you want to withdraw your vendor application for \"$kitchenName\"? You can submit a new application anytime later.",
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = Tab5aTextSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isWithdrawing,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Tab5aOnError,
                    contentColor = Color.White
                )
            ) {
                if (isWithdrawing) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Text(
                        text = "Withdraw",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isWithdrawing
            ) {
                Text(
                    text = "Keep Pending",
                    color = Tab5aTextSecondary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
            }
        }
    )
}