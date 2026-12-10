package com.tab5a.mobile.feature.cart.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary

/**
 * Single-Kitchen Warning Modal (CART-01.3 / TAB-238).
 * Prompts the customer before clearing their active cart when adding an item from another kitchen.
 */
@Composable
fun SingleKitchenWarningDialog(
    currentKitchenName: String,
    isMutating: Boolean,
    onConfirmReplace: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isMutating) onDismiss() },
        shape = RoundedCornerShape(20.dp),
        containerColor = Color.White,
        title = {
            Text(
                text = "Start a new cart?",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = Tab5aTextPrimary
            )
        },
        text = {
            Text(
                text = "Your cart already has items from $currentKitchenName. " +
                    "You can only order from one home kitchen at a time. " +
                    "Clear your current cart and add this dish instead?",
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = Tab5aTextSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmReplace,
                enabled = !isMutating,
                colors = ButtonDefaults.buttonColors(containerColor = HarissaRed),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = if (isMutating) "Replacing..." else "Start New Cart",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isMutating
            ) {
                Text(
                    text = "Keep Current",
                    color = Tab5aTextSecondary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    )
}
