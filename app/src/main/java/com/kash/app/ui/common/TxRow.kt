package com.kash.app.ui.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import com.kash.app.ui.tint
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kash.app.data.TxItem
import com.kash.app.ui.components.IconDot
import com.kash.app.ui.display
import com.kash.app.ui.icon
import com.kash.app.ui.icons.Lucide
import com.kash.app.ui.shortTime
import com.kash.app.ui.spoken
import com.kash.app.ui.theme.AmountStyle
import com.kash.app.ui.theme.Kash
import com.kash.app.ui.theme.Space

/**
 * One transaction. The title wraps to two lines and the amount never gets squeezed:
 * the text column takes the remaining width (weight), so large fonts don't overlap.
 */
@Composable
fun TxRow(tx: TxItem, hidden: Boolean, modifier: Modifier = Modifier) {
    val c = Kash.colors
    val categoryLabel = tx.category?.label ?: "Not sorted yet"
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(vertical = Space.s)
            .clearAndSetSemantics {
                contentDescription = "${tx.title}, " + (tx.lineName?.let { "$it, " } ?: "") + "$categoryLabel, ${tx.amount.spoken(hidden, tx.incoming)}" +
                    (if (tx.fee.isPositive) ", plus ${tx.fee.spoken(hidden)} transaction cost" else "") + ", ${tx.at.shortTime()}"
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Each category in its own colour (an unsorted payment in the accent), on a soft tile.
        val tint = tx.category?.tint(c.isDark) ?: c.accentText
        androidx.compose.foundation.layout.Box(
            Modifier
                .size(36.dp)
                .background(tint.copy(alpha = if (c.isDark) 0.18f else 0.10f), androidx.compose.foundation.shape.RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) { Icon(tx.category?.icon() ?: Lucide.CircleHelp, null, Modifier.size(18.dp), tint = tint) }
        Spacer(Modifier.width(Space.m))
        Column(Modifier.weight(1f)) {
            Text(tx.title, style = MaterialTheme.typography.bodyLarge, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            // Two M-Pesa lines: a small tag in each line's own colour.
            if (tx.lineIndex != null && tx.lineName != null) {
                val lc = lineColor(tx.lineIndex, c.isDark)
                Row(
                    Modifier
                        .padding(vertical = 2.dp)
                        .background(lc.copy(alpha = if (c.isDark) 0.20f else 0.12f), androidx.compose.foundation.shape.RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.foundation.layout.Box(Modifier.size(6.dp).background(lc, androidx.compose.foundation.shape.CircleShape))
                    Spacer(Modifier.width(4.dp))
                    Text(tx.lineName, style = MaterialTheme.typography.labelSmall, color = lc, maxLines = 1)
                }
            }
            Text(
                "$categoryLabel · ${tx.at.shortTime()}" +
                    (if (tx.fee.isPositive) " · ${tx.fee.display(hidden)} cost" else "") +
                    (if (tx.pending) " · Processing" else ""),
                style = MaterialTheme.typography.bodySmall,
                color = c.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(Space.s))
        Text(
            tx.amount.display(hidden, sign = true, incoming = tx.incoming),
            style = AmountStyle,
            color = if (tx.incoming) c.positive else c.text,
            maxLines = 1,
        )
    }
}


/** Each M-Pesa line's colour: teal for the first, violet for the second (lifted in dark mode). */
fun lineColor(index: Int, dark: Boolean): androidx.compose.ui.graphics.Color {
    val c = androidx.compose.ui.graphics.Color(if (index % 2 == 0) 0xFF0E7490 else 0xFF7C3AED)
    return if (dark) androidx.compose.ui.graphics.lerp(c, androidx.compose.ui.graphics.Color.White, 0.45f) else c
}
