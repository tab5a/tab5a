package com.tab5a.mobile.feature.admin.applications.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.Tab5aOnError
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary

private val QuickRejectReasons = listOf(
    "Blurry or unreadable National ID",
    "Selfie does not match National ID",
    "Missing both sides of National ID",
    "Incomplete address details",
    "Hygiene check pending",
    "Unreachable WhatsApp number"
)

// adm-04 (TAB-61): modal dialog requiring a non-blank rejection reason (max 500 chars)
@Composable
fun RejectApplicationDialog(
    kitchenName: String,
    isSubmitting: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onConfirmReject: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var reason by rememberSaveable(kitchenName) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = Color.White,
        shape = RoundedCornerShape(22.dp),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Decline Application",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Tab5aTextPrimary
                )
                Text(
                    text = kitchenName,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = Tab5aTextSecondary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Provide a clear reason so the applicant knows what to update before re-applying.",
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = Tab5aTextSecondary
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QuickRejectReasons.forEach { preset ->
                        FilterChip(
                            selected = reason == preset,
                            onClick = {
                                reason = preset
                                onClearError()
                            },
                            shape = RoundedCornerShape(50),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = reason == preset,
                                borderColor = Color(0xFFECE6DF),
                                selectedBorderColor = HarissaRed
                            ),
                            label = {
                                Text(text = preset, fontSize = 11.5.sp)
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = reason,
                    onValueChange = {
                        if (it.length <= 500) {
                            reason = it
                            onClearError()
                        }
                    },
                    placeholder = {
                        Text(
                            text = "e.g., Please include building & apartment details for delivery pickup.",
                            fontSize = 13.sp,
                            color = Color(0xFF9C948E)
                        )
                    },
                    minLines = 3,
                    maxLines = 5,
                    isError = errorMessage != null,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFFF7F5F2),
                        unfocusedContainerColor = Color(0xFFF7F5F2),
                        focusedBorderColor = HarissaRed,
                        unfocusedBorderColor = Color(0xFFECE6DF),
                        errorBorderColor = Tab5aOnError
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = errorMessage ?: "Required (visible to applicant)",
                        fontSize = 11.5.sp,
                        color = if (errorMessage != null) Tab5aOnError else Tab5aTextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${reason.length}/500",
                        fontSize = 11.5.sp,
                        color = Tab5aTextSecondary,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmReject(reason) },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Tab5aOnError,
                    contentColor = Color.White
                )
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Text(
                        text = "Send Decline Note",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting
            ) {
                Text(
                    text = "Cancel",
                    color = Tab5aTextSecondary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
            }
        }
    )
}