package com.workshop.ledger.ui.tour

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workshop.ledger.ui.components.StayarCard
import com.workshop.ledger.ui.components.StayarMotion
import com.workshop.ledger.ui.icons.StayarIcons
import com.workshop.ledger.ui.theme.LocalStayarA11y
import com.workshop.ledger.ui.theme.LocalStayarColors

@Composable
fun StayarJitTip(
    tipId: String,
    text: String,
    tourActive: Boolean,
    seenTips: List<String>,
    onDismiss: (String) -> Unit,
    cardTestTag: String = "jit_tip_$tipId",
    dismissTestTag: String = "jit_tip_dismiss_$tipId",
    modifier: Modifier = Modifier
) {
    val c = LocalStayarColors.current
    val a11y = LocalStayarA11y.current
    val visible = !tourActive && tipId !in seenTips

    AnimatedVisibility(
        visible = visible,
        enter = StayarMotion.sectionEnter(a11y.reduceMotion),
        exit = StayarMotion.sectionExit(a11y.reduceMotion),
        modifier = modifier
    ) {
        StayarCard(
            isDashed = true,
            borderColor = c.lineDraft,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(cardTestTag)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = StayarIcons.Compass,
                    contentDescription = null,
                    tint = c.accent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp
                    ),
                    fontWeight = FontWeight.Medium,
                    color = c.text,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    onClick = { onDismiss(tipId) },
                    shape = RoundedCornerShape(999.dp),
                    color = c.bgElev,
                    border = BorderStroke(1.dp, c.borderStrong),
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .testTag(dismissTestTag)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = "فهمیدم",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                            fontWeight = FontWeight.Bold,
                            color = c.text
                        )
                    }
                }
            }
        }
    }
}
