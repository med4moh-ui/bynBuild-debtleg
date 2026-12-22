package com.debtledger.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.debtledger.app.ui.theme.AppShapes
import com.debtledger.app.ui.theme.AppTheme
import com.debtledger.app.ui.theme.Dimens
import com.debtledger.app.ui.theme.Palette
import com.debtledger.app.ui.theme.Spacing

enum class ButtonKind { Primary, Debt, Credit, Outline }

@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val colors = AppTheme.colors
    val sized = modifier.height(Dimens.buttonHeight)
    val content: @Composable () -> Unit = {
        Row {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(Dimens.iconSm))
                Spacer(Modifier.width(Spacing.sm))
            }
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
    if (kind == ButtonKind.Outline) {
        OutlinedButton(
            onClick = onClick, modifier = sized, enabled = enabled, shape = AppShapes.Button,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
        ) { content() }
    } else {
        val bg = when (kind) {
            ButtonKind.Debt -> colors.debt
            ButtonKind.Credit -> colors.credit
            else -> Palette.PrimaryVariant
        }
        Button(
            onClick = onClick, modifier = sized, enabled = enabled, shape = AppShapes.Button,
            colors = ButtonDefaults.buttonColors(containerColor = bg, contentColor = Palette.OnPrimary),
        ) { content() }
    }
}
