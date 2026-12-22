package com.debtledger.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.debtledger.app.R
import com.debtledger.app.ui.theme.AppTheme
import com.debtledger.app.ui.theme.Dimens
import com.debtledger.app.ui.theme.Spacing

/** sign > 0: عليه (أحمر) | sign < 0: له (أخضر) | 0: رمادي */
@Composable
fun balanceColor(sign: Double): Color = when {
    sign > 0 -> AppTheme.colors.debt
    sign < 0 -> AppTheme.colors.credit
    else -> AppTheme.colors.neutral
}

@Composable
fun balanceSurface(sign: Double): Color = when {
    sign > 0 -> AppTheme.colors.debtSurface
    sign < 0 -> AppTheme.colors.creditSurface
    else -> AppTheme.colors.neutralSurface
}

@Composable
fun PartyRow(
    name: String,
    badge: String,
    balanceText: String,
    balanceSign: Double,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tone = balanceColor(balanceSign)
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().height(Dimens.rowHeight).clickable(onClick = onClick)
                .padding(horizontal = Dimens.screenMargin),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.AccountCircle, null, Modifier.size(Dimens.iconBadge), tint = AppTheme.colors.info)
            Spacer(Modifier.width(Spacing.md))
            Text(
                name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Box(
                Modifier.background(AppTheme.colors.infoSurface, RoundedCornerShape(10.dp))
                    .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
            ) {
                Text(badge, style = MaterialTheme.typography.labelSmall, color = AppTheme.colors.info)
            }
            Spacer(Modifier.width(Spacing.md))
            Text(balanceText, style = MaterialTheme.typography.titleMedium, color = tone, maxLines = 1)
            Spacer(Modifier.width(Spacing.sm))
            Box(
                Modifier.size(24.dp).background(balanceSurface(balanceSign), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                val ic = when {
                    balanceSign > 0 -> Icons.Rounded.ArrowDownward
                    balanceSign < 0 -> Icons.Rounded.ArrowUpward
                    else -> Icons.Rounded.Remove
                }
                Icon(ic, null, Modifier.size(16.dp), tint = tone)
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 0.5.dp)
    }
}

@Composable
private fun RowScope.Cell(
    text: String,
    weight: Float,
    bg: Color = Color.Transparent,
    fg: Color = MaterialTheme.colorScheme.onSurface,
    align: TextAlign = TextAlign.Start,
) {
    Box(
        Modifier.weight(weight).padding(horizontal = 2.dp).background(bg, RoundedCornerShape(8.dp))
            .padding(horizontal = Spacing.xs, vertical = Spacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = fg, textAlign = align, maxLines = 3)
    }
}

@Composable
fun LedgerHeader(modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = Spacing.sm, vertical = Spacing.sm),
    ) {
        val c = MaterialTheme.colorScheme.onSurfaceVariant
        Cell(stringResource(R.string.col_date), 1.15f, fg = c, align = TextAlign.Center)
        Cell(stringResource(R.string.col_amount), 1f, fg = c, align = TextAlign.Center)
        Cell(stringResource(R.string.col_details), 1.3f, fg = c, align = TextAlign.Center)
        Cell(stringResource(R.string.col_balance), 1f, fg = c, align = TextAlign.Center)
    }
}

@Composable
fun TransactionRow(
    dateText: String,
    amountText: String,
    isDebit: Boolean,
    details: String,
    balanceText: String,
    balanceSign: Double,
    hasAttachment: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = Dimens.rowHeight).clickable(onClick = onClick)
                .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Cell(dateText, 1.15f, fg = MaterialTheme.colorScheme.onSurfaceVariant, align = TextAlign.Center)
            Cell(
                amountText, 1f,
                bg = if (isDebit) colors.debtSurface else colors.creditSurface,
                fg = if (isDebit) colors.debt else colors.credit, align = TextAlign.Center,
            )
            Box(Modifier.weight(1.3f).padding(horizontal = Spacing.xs)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hasAttachment) {
                        Icon(Icons.Rounded.AttachFile, null, Modifier.size(16.dp), tint = colors.neutral)
                    }
                    Text(details, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
            Cell(balanceText, 1f, bg = balanceSurface(balanceSign), fg = balanceColor(balanceSign), align = TextAlign.Center)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 0.5.dp)
    }
}
