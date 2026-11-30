package com.studyguardian.ai.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NavyVoid
import com.studyguardian.ai.data.AppRuleEntity
import com.studyguardian.ai.utils.InstalledAppInfo
import com.studyguardian.ai.utils.InstalledAppsHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AppIconBadge(
    packageName: String,
    appLabel: String,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val iconBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = packageName) {
        value = withContext(Dispatchers.IO) {
            InstalledAppsHelper.loadAppIconBitmap(context, packageName)
        }
    }

    val bmp = iconBitmap
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = appLabel,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(12.dp))
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(12.dp))
                .background(ElectricCyan.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = appLabel.trim().take(1).uppercase().ifBlank { "A" },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = ElectricCyan
            )
        }
    }
}

@Composable
fun VisualAppChooserSection(
    installedApps: List<InstalledAppInfo>,
    appRules: List<AppRuleEntity>,
    onSetRule: (packageName: String, label: String, ruleType: String) -> Unit,
    onRemoveRule: (packageName: String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var filterTab by remember { mutableStateOf("ALL") } // ALL, BLOCKED, ALLOWED
    var showAllExpanded by remember { mutableStateOf(false) }

    val rulesByPkg = remember(appRules) {
        appRules.associateBy { it.packageName }
    }

    val filteredApps = remember(installedApps, rulesByPkg, searchQuery, filterTab) {
        val q = searchQuery.trim()
        installedApps.filter { app ->
            val matchesQuery = q.isBlank() || app.label.contains(q, ignoreCase = true)
            val ruleType = rulesByPkg[app.packageName]?.ruleType
            val matchesTab = when (filterTab) {
                "BLOCKED" -> ruleType == "BLOCKLIST"
                "ALLOWED" -> ruleType == "ALLOWLIST" || ruleType == "EXCEPTION"
                else -> true
            }
            matchesQuery && matchesTab
        }
    }

    val visibleApps = if (showAllExpanded || searchQuery.isNotBlank()) {
        filteredApps
    } else {
        filteredApps.take(12)
    }

    GuardianCard(glowAccent = ElectricCyan) {
        Text(
            text = "Choose Apps Visually (ऐप्स चुनें)",
            style = MaterialTheme.typography.titleMedium,
            color = ElectricCyan
        )
        Text(
            text = "Tap Block or Allow directly on any phone app below.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search app name...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("blocker_app_search_input")
        )

        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = filterTab == "ALL",
                onClick = { filterTab = "ALL" },
                label = { Text("All (${installedApps.size})") }
            )
            FilterChip(
                selected = filterTab == "BLOCKED",
                onClick = { filterTab = "BLOCKED" },
                label = { Text("Blocked") }
            )
            FilterChip(
                selected = filterTab == "ALLOWED",
                onClick = { filterTab = "ALLOWED" },
                label = { Text("Allowed") }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        if (visibleApps.isEmpty()) {
            Text(
                text = if (installedApps.isEmpty()) {
                    "Loading installed apps..."
                } else {
                    "No matching apps found."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                visibleApps.forEach { app ->
                    val currentRule = rulesByPkg[app.packageName]?.ruleType
                    VisualAppRuleRow(
                        app = app,
                        currentRule = currentRule,
                        onBlock = { onSetRule(app.packageName, app.label, "BLOCKLIST") },
                        onAllow = { onSetRule(app.packageName, app.label, "ALLOWLIST") },
                        onClear = { onRemoveRule(app.packageName) }
                    )
                }
            }
            if (filteredApps.size > 12 && searchQuery.isBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showAllExpanded = !showAllExpanded },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (showAllExpanded) "Show Fewer Apps"
                        else "Show All ${filteredApps.size} Phone Apps"
                    )
                }
            }
        }
    }
}

@Composable
private fun VisualAppRuleRow(
    app: InstalledAppInfo,
    currentRule: String?,
    onBlock: () -> Unit,
    onAllow: () -> Unit,
    onClear: () -> Unit
) {
    val isBlocked = currentRule == "BLOCKLIST"
    val isAllowed = currentRule == "ALLOWLIST" || currentRule == "EXCEPTION"
    val borderColor = when {
        isBlocked -> AlertCoral.copy(alpha = 0.7f)
        isAllowed -> CyberMint.copy(alpha = 0.7f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppIconBadge(packageName = app.packageName, appLabel = app.label, size = 42.dp)

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        isBlocked -> "Blocked during study"
                        isAllowed -> "Allowed during study"
                        else -> "Smart Auto"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        isBlocked -> AlertCoral
                        isAllowed -> CyberMint
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            if (isBlocked) {
                Button(
                    onClick = onClear,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AlertCoral),
                    modifier = Modifier.height(38.dp)
                ) {
                    Icon(Icons.Filled.Block, contentDescription = "Unblock ${app.label}", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("Blocked", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            } else {
                OutlinedButton(
                    onClick = onBlock,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.height(38.dp)
                ) {
                    Text("Block", style = MaterialTheme.typography.labelSmall, color = AlertCoral)
                }
            }

            if (isAllowed) {
                Button(
                    onClick = onClear,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CyberMint, contentColor = NavyVoid),
                    modifier = Modifier.height(38.dp)
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = "Remove Allow ${app.label}", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("Allowed", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            } else {
                OutlinedButton(
                    onClick = onAllow,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.height(38.dp)
                ) {
                    Text("Allow", style = MaterialTheme.typography.labelSmall, color = CyberMint)
                }
            }
        }
    }
}

@Composable
fun VisualAppPickerDialog(
    title: String,
    installedApps: List<InstalledAppInfo>,
    onPick: (InstalledAppInfo) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(installedApps, query) {
        val clean = query.trim()
        if (clean.isBlank()) installedApps
        else installedApps.filter { it.label.contains(clean, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search app...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier.height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        Surface(
                            onClick = { onPick(app) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AppIconBadge(packageName = app.packageName, appLabel = app.label, size = 38.dp)
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
