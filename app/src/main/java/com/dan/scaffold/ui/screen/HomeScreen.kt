@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.scaffold.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.vicart.compose.material.symbols.MaterialSymbol

private data class DummyHomeCard(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: String
)

private val DUMMY_HOME_ITEMS = listOf(
    DummyHomeCard("home_1", "Modul Fitur 1", "Contoh kartu konten dummy di halaman Beranda", "dashboard"),
    DummyHomeCard("home_2", "Modul Fitur 2", "Klik untuk menguji navigasi ke halaman Detail", "layers"),
    DummyHomeCard("home_3", "Modul Fitur 3", "Mendukung adaptive NavigationSuiteScaffold", "devices")
)

@Composable
fun HomeScreen(
    onOpenDetail: (id: String, title: String, subtitle: String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "App Scaffold Ready",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Kerangka dasar dengan Material 3 Expressive, Tema Dinamis + Mode Gelap, Multi-Bahasa, dan Navigasi Adaptif.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onOpenSettings,
                        shapes = ButtonDefaults.shapes()
                    ) {
                        MaterialSymbol.Outlined.Rounded(icon = "palette", size = 18.dp)
                        Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                        Text("Uji Tema & Pengaturan")
                    }
                }
            }
        }

        items(DUMMY_HOME_ITEMS, key = { it.id }) { item ->
            Card(
                onClick = { onOpenDetail(item.id, item.title, item.subtitle) },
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
                        icon = item.icon,
                        size = 28.dp,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = item.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = { onOpenDetail(item.id, item.title, item.subtitle) },
                        shapes = ButtonDefaults.shapes()
                    ) {
                        Text("Buka")
                    }
                }
            }
        }
    }
}
