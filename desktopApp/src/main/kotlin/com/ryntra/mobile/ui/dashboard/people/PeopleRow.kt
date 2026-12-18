package com.ryntra.mobile.ui.dashboard.people

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import com.ryntra.mobile.strings.pluralStringResource
import com.ryntra.mobile.strings.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.ryntra.mobile.R
import com.ryntra.mobile.ui.components.RyntraSectionLabel
import com.ryntra.mobile.ui.theme.RyntraDesign
import com.ryntra.shared.model.Account
import com.ryntra.shared.model.PersonResult

/**
 * Opens a Modrinth user's profile. Provided once by the dashboard, so any screen that
 * shows a person (team rosters, organization members) can link to them without threading
 * a callback through every layer in between.
 */
val LocalOpenUserProfile = staticCompositionLocalOf<((Account) -> Unit)?> { null }

/** People matching a Browse query, as a strip above the projects. */
@Composable
internal fun PeopleRow(
    people: List<PersonResult>,
    onOpen: (Account) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        RyntraSectionLabel(stringResource(R.string.people_title), modifier = Modifier.padding(top = 18.dp, bottom = 10.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(end = 4.dp),
        ) {
            items(people, key = { it.account.id }) { person -> PersonCard(person, onClick = { onOpen(person.account) }) }
        }
    }
}

@Composable
private fun PersonCard(person: PersonResult, onClick: () -> Unit) {
    val colors = RyntraDesign.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(104.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
    ) {
        AsyncImage(
            model = person.account.avatarUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .then(if (person.isExactMatch) Modifier.border(2.dp, colors.accent, CircleShape) else Modifier)
                .background(colors.surfaceRaised),
        )
        Text(
            text = person.account.username,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            text = if (person.matchingProjects > 0) {
                pluralStringResource(R.plurals.people_matching_projects, person.matchingProjects, person.matchingProjects)
            } else {
                stringResource(R.string.people_profile)
            },
            color = colors.labelSecondary,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}
