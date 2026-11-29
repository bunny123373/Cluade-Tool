package com.example.features.tools

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.LocalAppCopy
import com.example.core.UiLanguage
import com.example.domain.ToolCatalog
import com.example.domain.ToolCategory
import com.example.domain.ToolItem
import com.example.ui.components.ChipSelectorRow
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.ToolCategoryHeaderIcon
import com.example.ui.components.ToolFeatureCard

@Composable
fun AiToolsHubScreen(
    language: UiLanguage,
    onOpenTool: (ToolItem) -> Unit,
    pinnedToolIds: Set<String> = emptySet(),
    onTogglePin: (String) -> Unit = {},
    onOpenSidebar: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val copy = LocalAppCopy.current
    var query by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf("All") }

    val filterLabels = remember(language) {
        listOf("All") + ToolCategory.entries.map {
            if (language == UiLanguage.TELUGU) it.titleTe else it.titleEn
        }
    }

    val filtered = remember(query, selectedFilter, language) {
        ToolCatalog.allTools.filter { tool ->
            val catTitle = if (language == UiLanguage.TELUGU) tool.category.titleTe else tool.category.titleEn
            val matchesCat = selectedFilter == "All" || catTitle == selectedFilter
            val q = query.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                tool.titleEn.lowercase().contains(q) ||
                tool.titleTe.lowercase().contains(q) ||
                tool.descEn.lowercase().contains(q) ||
                tool.descTe.lowercase().contains(q)
            matchesCat && matchesQuery
        }
    }

    val grouped = remember(filtered) {
        filtered.groupBy { it.category }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("ai_tools_hub_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (onOpenSidebar != null) {
                        Surface(
                            onClick = onOpenSidebar,
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("open_sidebar_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Menu,
                                    contentDescription = "Open sidebar",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = copy.navTools,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "AI text generators, visual studio, and 100% offline media & document tools.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tools_hub_search_input"),
                    placeholder = { Text(copy.searchPlaceholder) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search") },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedBorderColor = MaterialTheme.colorScheme.primary
                    )
                )
                ChipSelectorRow(
                    options = filterLabels,
                    selected = selectedFilter,
                    onSelected = { selectedFilter = it }
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Search,
                    title = "No tools found",
                    subtitle = "Clear your filter or search with another keyword."
                )
            }
        } else {
            grouped.forEach { (category, tools) ->
                item(key = "cat_header_${category.name}") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        ToolCategoryHeaderIcon(category = category)
                        SectionHeader(
                            title = if (language == UiLanguage.TELUGU) category.titleTe else category.titleEn,
                            subtitle = "${tools.size} tools",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                items(
                    items = tools.chunked(2),
                    key = { pair -> "row_${category.name}_${pair.first().id}" }
                ) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { tool ->
                            ToolFeatureCard(
                                tool = tool,
                                language = language,
                                onClick = { onOpenTool(tool) },
                                isPinned = tool.id in pinnedToolIds,
                                onTogglePin = { onTogglePin(tool.id) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
