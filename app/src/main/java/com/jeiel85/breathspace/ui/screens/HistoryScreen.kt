package com.jeiel85.breathspace.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeiel85.breathspace.R
import com.jeiel85.breathspace.data.database.BreathingSessionEntity
import com.jeiel85.breathspace.ui.components.SoftGradientBackground
import com.jeiel85.breathspace.ui.components.formatDuration
import com.jeiel85.breathspace.ui.components.moodAfterLabel
import com.jeiel85.breathspace.ui.components.moodBeforeLabel
import com.jeiel85.breathspace.ui.theme.BorderMidnight
import com.jeiel85.breathspace.ui.theme.CardMidnight
import com.jeiel85.breathspace.ui.theme.MutedSlate
import com.jeiel85.breathspace.ui.theme.SoftPurple
import com.jeiel85.breathspace.ui.theme.WarmIvory
import com.jeiel85.breathspace.ui.theme.WarmPink
import java.text.DateFormat
import java.util.Date

@Composable
fun HistoryScreen(
    sessions: List<BreathingSessionEntity>,
    totalCount: Int,
    totalDurationSeconds: Int,
    onDeleteSession: (Long) -> Unit,
    onClearAll: () -> Unit,
    onBack: () -> Unit
) {
    var showClearDialog by rememberSaveable { mutableStateOf(false) }

    SoftGradientBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("history_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = WarmIvory
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.history_title),
                    color = WarmIvory,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (sessions.isNotEmpty()) {
                    TextButton(
                        onClick = { showClearDialog = true },
                        modifier = Modifier.testTag("history_clear_all_btn")
                    ) {
                        Text(
                            text = stringResource(R.string.history_clear_all),
                            color = WarmPink,
                            fontSize = 14.sp
                        )
                    }
                }
            }

            if (sessions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.history_empty),
                        color = MutedSlate,
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("history_empty_text")
                    )
                }
            } else {
                Text(
                    text = stringResource(
                        R.string.history_summary,
                        totalCount,
                        formatDuration(totalDurationSeconds)
                    ),
                    color = MutedSlate,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .padding(horizontal = 24.dp, vertical = 8.dp)
                        .testTag("history_summary_text")
                )

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("history_list"),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(sessions, key = { it.id }) { session ->
                        HistoryRow(
                            session = session,
                            onDelete = { onDeleteSession(session.id) }
                        )
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(R.string.history_clear_title)) },
            text = { Text(stringResource(R.string.history_clear_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearAll()
                    },
                    modifier = Modifier.testTag("history_clear_confirm_btn")
                ) {
                    Text(stringResource(R.string.history_clear_confirm), color = WarmPink)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.button_cancel), color = MutedSlate)
                }
            },
            containerColor = CardMidnight,
            titleContentColor = WarmIvory,
            textContentColor = MutedSlate
        )
    }
}

@Composable
private fun HistoryRow(
    session: BreathingSessionEntity,
    onDelete: () -> Unit
) {
    val whenText = remember(session.timestamp) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(session.timestamp))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardMidnight)
            .border(1.dp, BorderMidnight, RoundedCornerShape(16.dp))
            .padding(start = 18.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = whenText,
                color = WarmIvory,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = formatDuration(session.durationSeconds),
                color = SoftPurple,
                fontSize = 13.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(
                    R.string.history_mood_line,
                    moodBeforeLabel(session.moodBefore),
                    moodAfterLabel(session.moodAfter)
                ),
                color = MutedSlate,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier.testTag("history_delete_${session.id}")
        ) {
            Icon(
                imageVector = Icons.Default.Delete,
                contentDescription = stringResource(R.string.history_delete_item),
                tint = MutedSlate
            )
        }
    }
}
