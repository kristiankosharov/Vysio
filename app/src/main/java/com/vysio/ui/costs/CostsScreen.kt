package com.vysio.ui.costs

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.vysio.data.model.MeteredCall
import com.vysio.domain.usecase.CostReport
import com.vysio.domain.usecase.FeatureSpend
import com.vysio.ui.components.GlassCard
import com.vysio.ui.components.VysioIcons
import com.vysio.ui.theme.VysioColors

private val Over = Color(0xFFD93636)

@Composable
fun CostsRoute(onBack: () -> Unit, vm: CostsViewModel = hiltViewModel()) {
    val state by vm.state
    CostsScreen(state, onBack, onUsers = vm::setUsers, onQuestions = vm::setQuestions, onLimit = vm::setDailyLimit)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CostsScreen(
    state: CostsState,
    onBack: () -> Unit,
    onUsers: (String) -> Unit,
    onQuestions: (String) -> Unit,
    onLimit: (Double) -> Unit,
) {
    val report = state.report
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Costs", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Every Gemini call since the app started, in euros.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(VysioIcons.Back, contentDescription = "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TodayCard(report.spentToday, report.dailyLimit, onLimit)
            FeaturesCard(report.features)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallCard("Cache rate", percent(report.cacheRate), cacheLine(report.cacheRate), Modifier.weight(1f))
                SmallCard("Cache hits", "${report.freeAnswers}", freeLine(report.freeAnswers), Modifier.weight(1f))
                SmallCard("Per answer", report.perAnswer?.let(::euros) ?: "–", "${report.answers} answers", Modifier.weight(1f))
            }
            WhatIfCard(state, onUsers, onQuestions)
            CallsCard(report.lastCalls)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun TodayCard(spent: Double, limit: Double, onLimit: (Double) -> Unit) {
    val over = spent >= limit
    GlassCard {
        Text("Today", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "${euros(spent)} of ${euros(limit)}",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = if (over) Over else MaterialTheme.colorScheme.onSurface,
        )
        LinearProgressIndicator(
            progress = { if (limit > 0) (spent / limit).toFloat().coerceIn(0f, 1f) else 1f },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
            color = if (over) Over else VysioColors.Violet,
        )
        Text(
            if (over) "Over budget: Ask, Snap, the agent and This week stop until tomorrow." else "Your features only. The exam, judge and labs never stop.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // Debug only: a tiny limit shows the budget stopping a call without spending two cents first.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(CostReport().dailyLimit, 0.001, 0.0).forEach { eur ->
                FilterChip(selected = limit == eur, onClick = { onLimit(eur) }, label = { Text("Limit ${euros(eur)}") })
            }
        }
    }
}

@Composable
private fun FeaturesCard(features: List<FeatureSpend>) {
    GlassCard {
        Text("By feature", style = MaterialTheme.typography.titleMedium)
        if (features.isEmpty()) {
            Text("No calls yet. Ask a question, snap a photo or run a goal.", style = MaterialTheme.typography.bodyMedium)
        }
        features.forEach { f ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row {
                    Text(f.feature.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text("${euros(f.eur)} · ${percent(f.share)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
                Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
                    Box(
                        Modifier
                            .fillMaxWidth(f.share.toFloat().coerceIn(0.02f, 1f))
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(if (f.feature.budgeted) VysioColors.Violet else VysioColors.Teal),
                    )
                }
            }
        }
    }
}

@Composable
private fun SmallCard(title: String, value: String, line: String, modifier: Modifier = Modifier) {
    GlassCard(modifier) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun WhatIfCard(state: CostsState, onUsers: (String) -> Unit, onQuestions: (String) -> Unit) {
    GlassCard {
        Text("What if", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                state.users, onUsers, Modifier.weight(1f),
                label = { Text("Users") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            OutlinedTextField(
                state.questions, onQuestions, Modifier.weight(1f),
                label = { Text("Questions a day") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text("A month (30 days)", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(state.monthly?.let(::euros) ?: "–", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        Text(
            if (state.report.perAnswer == null) "Ask one question first: the month is priced from your average answer."
            else "At ${euros(state.report.perAnswer)} per answer, cache hits included.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CallsCard(calls: List<MeteredCall>) {
    GlassCard {
        Text("Last ${calls.size} calls", style = MaterialTheme.typography.titleMedium)
        calls.forEach { call ->
            val c = call.cost
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(c.feature.label, style = MaterialTheme.typography.bodyMedium)
                    Text(tokensLine(c.input, c.cached, c.output), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(euros(c.eur), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
