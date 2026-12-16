package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LeaderboardEntry
import com.example.data.UiState
import com.example.ui.components.ArchitecturalCard
import com.example.ui.components.ErrorBannerCard
import com.example.ui.components.InvertedHeroCard
import com.example.ui.components.MetricPill
import com.example.ui.components.MonochromeAvatar

@Composable
@OptIn(ExperimentalFoundationApi::class)
fun LeaderboardScreen(
    currentUserId: String,
    leaderboardState: UiState<List<LeaderboardEntry>>
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        when (leaderboardState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(strokeWidth = 2.dp)
                }
            }
            is UiState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp)
                        .padding(20.dp)
                ) {
                    ErrorBannerCard(message = leaderboardState.message)
                }
            }
            is UiState.Success -> {
                val entries = leaderboardState.data
                val myIndex = remember(entries, currentUserId) {
                    entries.indexOfFirst { it.userId == currentUserId }
                }
                val myEntry = if (myIndex >= 0) entries[myIndex] else null
                val nextHigherEntry = if (myIndex > 0) entries[myIndex - 1] else null

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item(key = "lb_header") {
                        Column {
                            Text(
                                text = "LIVE GLOBAL STANDINGS",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.leaderboard_title),
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.leaderboard_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Your Standing Card
                    if (myEntry != null) {
                        item(key = "my_standing") {
                            InvertedHeroCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("leaderboard_user_standing")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "YOUR STANDING",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.7f)
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "#${String.format("%02d", myIndex + 1)} · ${myEntry.totalXp} XP",
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = MaterialTheme.colorScheme.inverseOnSurface
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        val gapText = if (nextHigherEntry != null) {
                                            val gap = (nextHigherEntry.totalXp - myEntry.totalXp + 1).coerceAtLeast(1)
                                            "$gap XP to pass ${nextHigherEntry.displayName}"
                                        } else {
                                            "Leading the board — keep your streak alive!"
                                        }
                                        Text(
                                            text = gapText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.78f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    MetricPill(
                                        text = "${myEntry.currentStreak}d",
                                        icon = Icons.Outlined.LocalFireDepartment,
                                        containerColor = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.16f),
                                        contentColor = MaterialTheme.colorScheme.inverseOnSurface
                                    )
                                }
                            }
                        }
                    }

                    if (entries.isEmpty()) {
                        item(key = "lb_empty") {
                            ArchitecturalCard(modifier = Modifier.fillMaxWidth()) {
                                Icon(
                                    imageVector = Icons.Outlined.EmojiEvents,
                                    contentDescription = null,
                                    modifier = Modifier.size(30.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "No competitors ranked yet",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = "Complete your first step to claim the #01 spot.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        // Top 3 Architectural Monochrome Podium
                        item(key = "podium") {
                            TopThreePodium(
                                entries = entries.take(3),
                                currentUserId = currentUserId
                            )
                        }

                        // Complete Ranked List
                        item(key = "all_ranks_label") {
                            Text(
                                text = "ALL COMPETITORS (${entries.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        itemsIndexed(entries, key = { _, entry -> entry.userId }) { index, entry ->
                            Box(modifier = Modifier.animateItem()) {
                                LeaderboardRowCard(
                                    rank = index + 1,
                                    entry = entry,
                                    isCurrentUser = entry.userId == currentUserId
                                )
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }
        }
    }
}

@Composable
private fun TopThreePodium(
    entries: List<LeaderboardEntry>,
    currentUserId: String
) {
    val first = entries.getOrNull(0)
    val second = entries.getOrNull(1)
    val third = entries.getOrNull(2)

    ArchitecturalCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            PodiumColumn(
                rank = 2,
                entry = second,
                isCurrentUser = second?.userId == currentUserId,
                barHeight = 76.dp,
                barAlpha = 0.72f,
                modifier = Modifier.weight(1f)
            )
            PodiumColumn(
                rank = 1,
                entry = first,
                isCurrentUser = first?.userId == currentUserId,
                barHeight = 104.dp,
                barAlpha = 1f,
                modifier = Modifier.weight(1f)
            )
            PodiumColumn(
                rank = 3,
                entry = third,
                isCurrentUser = third?.userId == currentUserId,
                barHeight = 58.dp,
                barAlpha = 0.50f,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PodiumColumn(
    rank: Int,
    entry: LeaderboardEntry?,
    isCurrentUser: Boolean,
    barHeight: Dp,
    barAlpha: Float,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (entry != null) {
            MonochromeAvatar(
                displayName = entry.displayName,
                photoUrl = entry.photoUrl,
                size = if (rank == 1) 52.dp else 44.dp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (isCurrentUser) "You" else entry.displayName.substringBefore(" "),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (rank == 1 || isCurrentUser) FontWeight.Bold else FontWeight.Medium
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Text(
                text = "${entry.totalXp} XP",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(8.dp))
        } else {
            Spacer(modifier = Modifier.height(84.dp))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = barAlpha)),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 10.dp)
            ) {
                Text(
                    text = "#0$rank",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onPrimary
                )
                if (entry != null) {
                    Text(
                        text = "${entry.currentStreak}d",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}

@Composable
private fun LeaderboardRowCard(
    rank: Int,
    entry: LeaderboardEntry,
    isCurrentUser: Boolean
) {
    ArchitecturalCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("leaderboard_row_$rank"),
        containerColor = if (isCurrentUser) {
            MaterialTheme.colorScheme.surfaceVariant
        } else {
            MaterialTheme.colorScheme.surface
        },
        borderColor = if (isCurrentUser) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = String.format("%02d", rank),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(26.dp)
            )

            MonochromeAvatar(
                displayName = entry.displayName,
                photoUrl = entry.photoUrl,
                size = 40.dp
            )

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = entry.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isCurrentUser) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                        ) {
                            Text(
                                text = "YOU",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                val subtitle = buildString {
                    if (entry.primaryInterest.isNotBlank()) {
                        append(entry.primaryInterest)
                        append(" · ")
                    }
                    append("${entry.completedStepsCount} steps")
                    append(" · ${entry.currentStreak}d streak")
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = "${entry.totalXp} XP",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
