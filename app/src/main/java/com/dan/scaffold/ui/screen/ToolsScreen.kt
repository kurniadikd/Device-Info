package com.dan.scaffold.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.vicart.compose.material.symbols.MaterialSymbol

private data class DummyToolItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: String
)

private val DUMMY_TOOLS = listOf(
    DummyToolItem("tool_1", "Alat Dummy A", "Placeholder utilitas atau fitur tambahan", "build"),
    DummyToolItem("tool_2", "Alat Dummy B", "Placeholder prosesor atau konverter", "tune"),
    DummyToolItem("tool_3", "Alat Dummy C", "Placeholder fitur lanjutan", "auto_awesome")
)

@Composable
fun ToolsScreen(
    onOpenDetail: (id: String, title: String, subtitle: String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(DUMMY_TOOLS, key = { it.id }) { tool ->
            Card(
                onClick = { onOpenDetail(tool.id, tool.title, tool.subtitle) },
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    MaterialSymbol.Outlined.Rounded(
                        icon = tool.icon,
                        size = 28.dp,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tool.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = tool.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    MaterialSymbol.Outlined.Rounded(
                        icon = "chevron_right",
                        size = 20.dp,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
