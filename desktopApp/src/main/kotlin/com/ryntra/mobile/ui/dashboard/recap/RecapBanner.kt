package com.ryntra.mobile.ui.dashboard.recap

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.ryntra.mobile.strings.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.ArrowRight
import com.composables.icons.lucide.Lucide
import com.ryntra.mobile.R
import com.ryntra.shared.model.isRecapSeason
import com.ryntra.shared.model.recapYearFor
import java.time.LocalDate

/** The year the dashboard should offer a story for today, or null outside December and January. */
internal fun currentRecapYear(): Int? {
    val today = LocalDate.now().toString()
    return if (isRecapSeason(today)) recapYearFor(today) else null
}

@Composable
internal fun RecapBanner(year: Int, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val palette = RecapPalettes.intro
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onOpen),
    ) {
        RecapBackdrop(palette, RecapScene.Burst, modifier = Modifier.matchParentSize())
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(20.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.recap_kicker).uppercase(),
                    color = palette.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp,
                )
                Text(
                    text = stringResource(R.string.recap_banner_title, year),
                    color = Color.White,
                    fontSize = 26.sp,
                    lineHeight = 30.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(top = 6.dp),
                )
                Text(
                    text = stringResource(R.string.recap_banner_subtitle),
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(start = 16.dp).size(44.dp).clip(CircleShape).background(Color.White),
            ) {
                Icon(Lucide.ArrowRight, contentDescription = null, tint = Color.Black, modifier = Modifier.size(20.dp))
            }
        }
    }
}
