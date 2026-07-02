package com.ledgerai.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ledgerai.core.designsystem.BalanceColor
import com.ledgerai.core.designsystem.Blush
import com.ledgerai.core.designsystem.IncomeColor

@Composable
fun MonthSummaryStatsCard(
    expense: String,
    income: String,
    balance: String,
    balanceCents: Long,
    modifier: Modifier = Modifier,
    onExpenseClick: (() -> Unit)? = null,
    onIncomeClick: (() -> Unit)? = null,
    onBalanceClick: (() -> Unit)? = null,
) {
    GlassCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MonthMiniStat("支出", expense, Blush, Modifier.weight(1f), onExpenseClick)
            MonthMiniStat("收入", income, IncomeColor, Modifier.weight(1f), onIncomeClick)
            MonthMiniStat("结余", balance, balanceColor(balanceCents), Modifier.weight(1f), onBalanceClick)
        }
    }
}

@Composable
fun MonthMiniStat(
    title: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val shape = MaterialTheme.shapes.medium
    Column(
        modifier = (if (onClick == null) modifier else modifier.softClickable(shape = shape, onClick = onClick))
            .clip(shape)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        Text(
            title,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
        )
        Text(
            value,
            color = color,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
        )
    }
}

fun balanceColor(cents: Long): Color =
    if (cents >= 0L) BalanceColor else Blush
