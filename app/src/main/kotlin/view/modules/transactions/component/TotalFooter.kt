package view.modules.transactions.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.felipegandra.generated.resources.Res
import com.felipegandra.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import utils.formatCurrency
import utils.roundToCents
import viewModel.UserPreferences
import view.shared.TextSmall

/** With [previousBalance] (credit cards) shows the invoice breakdown, one line each; otherwise a single-line total. */
@Composable
fun TotalFooter(
    modifier: Modifier = Modifier,
    incomeBalance: Double,
    outcomeBalance: Double,
    previousBalance: Double? = null,
) {

    val corners = RoundedCornerShape(bottomEnd = 5.dp, bottomStart = 5.dp)

    Box(
        modifier.fillMaxWidth().offset(y = (-1).dp)
            .padding(end = 30.dp)
    ) {
        Box(
            Modifier
                .zIndex(1f)
                .align(Alignment.BottomEnd)
                .clip(corners)
                .border(0.5.dp, MaterialTheme.colors.onSurface, corners)
                .background(MaterialTheme.colors.background.copy(0.6f))
        ) {
            val currency = UserPreferences.currencySymbol
            val positiveColor = MaterialTheme.colors.onPrimary
            val negativeColor = MaterialTheme.colors.onError

            if (previousBalance != null) {
                val amountDue = (outcomeBalance - incomeBalance - previousBalance).roundToCents()
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FooterLine(
                        label = stringResource(Res.string.invoice_previous_balance),
                        value = formatCurrency(previousBalance, currency),
                        color = if (previousBalance >= 0.0) positiveColor else negativeColor
                    )
                    FooterLine(
                        label = stringResource(Res.string.invoice_month_credits),
                        value = formatCurrency(incomeBalance, currency),
                        color = positiveColor
                    )
                    FooterLine(
                        label = stringResource(Res.string.invoice_month_expenses),
                        value = formatCurrency(outcomeBalance, currency),
                        color = negativeColor
                    )
                    FooterLine(
                        label = stringResource(Res.string.invoice_amount_due),
                        value = formatCurrency(amountDue, currency),
                        color = if (amountDue <= 0.0) positiveColor else negativeColor,
                        weight = FontWeight.Bold
                    )
                }
            } else {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    TextSmall(text = formatCurrency(incomeBalance, currency), color = positiveColor)
                    TextSmall(text = " - ", modifier = Modifier.padding(horizontal = 5.dp))
                    TextSmall(text = formatCurrency(outcomeBalance, currency), color = negativeColor)
                    TextSmall(text = " = ", modifier = Modifier.padding(horizontal = 5.dp))
                    val total = (incomeBalance - outcomeBalance).roundToCents()
                    TextSmall(
                        text = formatCurrency(total, currency),
                        color = if (total >= 0.0) positiveColor else negativeColor
                    )
                }
            }
        }
    }
}

@Composable
private fun FooterLine(label: String, value: String, color: Color, weight: FontWeight = FontWeight.Medium) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextSmall(text = label, weight = weight, modifier = Modifier.padding(end = 5.dp))
        TextSmall(text = value, weight = weight, color = color)
    }
}
