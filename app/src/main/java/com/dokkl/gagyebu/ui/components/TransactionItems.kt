package com.dokkl.gagyebu.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dokkl.gagyebu.data.local.TransactionWithCategory
import com.dokkl.gagyebu.domain.TransactionType
import com.dokkl.gagyebu.ui.theme.ExpenseColor
import com.dokkl.gagyebu.ui.theme.IncomeColor
import com.dokkl.gagyebu.util.foreignLabel
import com.dokkl.gagyebu.util.formatWon
import com.dokkl.gagyebu.util.installmentLabel
import com.dokkl.gagyebu.util.paymentMethodLabel

@Composable
fun DayHeader(title: String, list: List<TransactionWithCategory>) {
    val dayExpense = list.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amount }
    Column {
        HorizontalDivider()
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            if (dayExpense > 0) {
                Text("-${formatWon(dayExpense)}", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun TransactionRow(item: TransactionWithCategory, onClick: () -> Unit) {
    val tx = item.transaction
    val isIncome = tx.type == TransactionType.INCOME
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(12.dp).background(Color(item.category.color), CircleShape))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(tx.merchant ?: item.category.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val sub = listOfNotNull(
                item.category.name.takeIf { tx.merchant != null },
                tx.paymentMethodLabel(),
                tx.installmentLabel(),
                tx.foreignLabel(),
                tx.memo,
            )
                .joinToString(" · ")
            if (sub.isNotEmpty()) {
                Text(
                    sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            text = (if (isIncome) "+" else "-") + formatWon(tx.amount),
            color = if (isIncome) IncomeColor else ExpenseColor,
            fontWeight = FontWeight.Medium,
        )
    }
}
