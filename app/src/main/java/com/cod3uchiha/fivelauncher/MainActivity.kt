package com.cod3uchiha.fivelauncher

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.zip.ZipFile

private data class InspectionResult(
    val id: String,
    val name: String,
    val kind: String,
    val summary: String,
    val details: List<String> = emptyList(),
    val error: String? = null
)

class MainActivity : ComponentActivity() {
    private val inspections = mutableStateListOf<InspectionResult>()
    private val inspecting = mutableStateListOf<String>()

    private val packagePicker = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        uris.forEach { uri ->
            val id = uri.toString()
            if (inspections.none { it.id == id } && id !in inspecting) {
                try {
                    contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: SecurityException) {
                    // The picker may return a temporary read grant instead.
                }
                inspect(uri)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val colors = androidx.compose.material3.darkColorScheme(
                primary = androidx.compose.ui.graphics.Color(0xFFE53935),
                onPrimary = androidx.compose.ui.graphics.Color.White,
                background = androidx.compose.ui.graphics.Color(0xFF0B0D10),
                surface = androidx.compose.ui.graphics.Color(0xFF15191F),
                onSurface = androidx.compose.ui.graphics.Color(0xFFF3F4F6),
                secondary = androidx.compose.ui.graphics.Color(0xFF9AA4B2)
            )
            val selectedTabState = androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }

            MaterialTheme(colorScheme = colors) {
                androidx.compose.material3.Scaffold(
                    containerColor = colors.background,
                    bottomBar = {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            val tabs = listOf(R.string.tab_home, R.string.tab_mods, R.string.tab_trainer, R.string.tab_settings)
                            val symbols = listOf("⌂", "▧", "✚", "⚙")
                            tabs.forEachIndexed { index, label ->
                                androidx.compose.material3.TextButton(
                                    onClick = { selectedTabState.intValue = index }
                                ) {
                                    Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                                        Text(symbols[index], style = MaterialTheme.typography.titleLarge,
                                            color = if (selectedTabState.intValue == index) colors.primary else colors.onSurface)
                                        Text(stringResource(label),
                                            color = if (selectedTabState.intValue == index) colors.primary else colors.onSurface)
                                    }
                                }
                            }
                        }
                    }
                ) { padding ->
                    Surface(
                        modifier = Modifier.fillMaxSize().padding(padding),
                        color = colors.background
                    ) {
                        when (selectedTabState.intValue) {
                            0 -> HomeScreen(
                                onOpenMods = { selectedTabState.intValue = 1 },
                                onOpenTrainer = { selectedTabState.intValue = 2 }
                            )
                            1 -> ModsScreen(
                                inspections = inspections,
                                inspecting = inspecting,
                                onSelectFiles = { packagePicker.launch(arrayOf("*/*")) }
                            )
                            2 -> TrainerScreen()
                            else -> SettingsScreen()
                        }
                    }
                }
            }
        }
    }

    private fun inspect(uri: Uri) {
        val id = uri.toString()
        inspecting.add(id)

        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { inspectFile(uri, id) }
            inspecting.remove(id)
            inspections.removeAll { it.id == id }
            inspections.add(0, result)
        }
    }

    private fun inspectFile(uri: Uri, id: String): InspectionResult {
        val name = queryDisplayName(uri) ?: uri.lastPathSegment ?: getString(R.string.selected_file)
        val extension = name.substringAfterLast('.', "").lowercase()
        val suffix = if (extension.isNotBlank()) "." + extension else ""
        val temp = File(cacheDir, "5launcher-" + UUID.randomUUID() + suffix)

        return try {
            contentResolver.openInputStream(uri)?.use { input ->
                temp.outputStream().use { output -> input.copyTo(output) }
            } ?: return InspectionResult(
                id, name, getString(R.string.unreadable), getString(R.string.document_could_not_open),
                error = getString(R.string.no_input_stream)
            )

            when (extension) {
                "apk" -> inspectApk(temp, id, name)
                "zip" -> inspectZip(temp, id, name)
                else -> InspectionResult(
                    id = id,
                    name = name,
                    kind = extension.uppercase().ifBlank { getString(R.string.unknown_file) },
                    summary = getString(R.string.unsupported_container_description),
                    details = listOf(getString(R.string.no_files_changed))
                )
            }
        } catch (error: Exception) {
            InspectionResult(
                id = id,
                name = name,
                kind = getString(R.string.inspection_failed),
                summary = error.message ?: getString(R.string.file_inspection_failed),
                error = error.javaClass.simpleName
            )
        } finally {
            temp.delete()
        }
    }

    private fun inspectApk(file: File, id: String, name: String): InspectionResult {
        val packageInfo = packageManager.getPackageArchiveInfo(
            file.absolutePath,
            PackageManager.GET_META_DATA
        ) ?: return InspectionResult(
            id, name, getString(R.string.invalid_apk), getString(R.string.invalid_apk_description)
        )

        val entries = ZipFile(file).use { zip ->
            zip.entries().asSequence().map { it.name }.toList()
        }
        val libraries = entries.filter {
            it.startsWith("lib/") && it.endsWith(".so", ignoreCase = true)
        }
        val abis = libraries.mapNotNull { it.split('/').getOrNull(1) }.distinct().sorted()
        val dexFiles = entries.filter {
            it.matches(Regex("classes(\\d+)?\\.dex"))
        }.sorted()

        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            packageInfo.versionCode.toLong()
        }

        val details = mutableListOf(
            getString(R.string.package_name, packageInfo.packageName),
            getString(R.string.apk_version, packageInfo.versionName ?: getString(R.string.unknown), versionCode),
            getString(R.string.dex_files, dexFiles.size),
            getString(R.string.native_libraries, libraries.size),
            getString(R.string.abis, abis.joinToString().ifBlank { getString(R.string.none_found) }),
            getString(R.string.apk_manifest_resources)
        )
        return InspectionResult(
            id = id,
            name = name,
            kind = getString(R.string.android_application_package),
            summary = getString(R.string.valid_apk_detected),
            details = details
        )
    }

    private fun inspectZip(file: File, id: String, name: String): InspectionResult {
        val entries = ZipFile(file).use { zip ->
            zip.entries().asSequence().map { it.name }.toList()
        }
        val extensions = setOf("rpf", "ydd", "yft", "ytd", "ymt", "meta", "oiv", "asi", "dll")
        val detected = entries.filter {
            it.substringAfterLast('.', "").lowercase() in extensions
        }
        val dlcMarkers = entries.filter {
            it.substringAfterLast('/').equals("dlc.rpf", ignoreCase = true)
        }
        val types = detected.map {
            it.substringAfterLast('.', "").uppercase()
        }.distinct().sorted()

        val details = mutableListOf(
            getString(R.string.archive_entries, entries.size),
            getString(R.string.recognized_extensions, types.joinToString().ifBlank { getString(R.string.none) }),
            getString(R.string.potential_resource_files, detected.size),
            getString(R.string.dlc_markers, dlcMarkers.size)
        )
        details += detected.take(12).map { getString(R.string.found_entry, it) }
        if (detected.size > 12) details += getString(R.string.more_matching_entries, detected.size - 12)

        val summary = if (detected.isEmpty()) {
            getString(R.string.no_resource_extensions)
        } else {
            getString(R.string.resources_detected)
        }
        return InspectionResult(
            id = id,
            name = name,
            kind = getString(R.string.zip_archive),
            summary = summary,
            details = details
        )
    }

    private fun queryDisplayName(uri: Uri): String? {
        return contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
            } else {
                null
            }
        }
    }


@androidx.compose.runtime.Composable
private fun HomeScreen(onOpenMods: () -> Unit, onOpenTrainer: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("5LAUNCHER", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.home_title), style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.home_subtitle), color = MaterialTheme.colorScheme.secondary)
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.game_status), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.fuzzy_port), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.game_not_detected), color = MaterialTheme.colorScheme.secondary)
                Text(stringResource(R.string.game_connection_note))
            }
        }
        Text(stringResource(R.string.quick_access), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
        Card(onClick = onOpenMods, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.mod_manager), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.mod_manager_description), color = MaterialTheme.colorScheme.secondary)
            }
        }
        Card(onClick = onOpenTrainer, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.trainer), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.trainer_description), color = MaterialTheme.colorScheme.secondary)
            }
        }
        Spacer(Modifier.weight(1f))
        Text(stringResource(R.string.brand_footer), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
    }
}

@androidx.compose.runtime.Composable
private fun ModsScreen(
    inspections: List<InspectionResult>,
    inspecting: List<String>,
    onSelectFiles: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(stringResource(R.string.mod_manager_upper), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(stringResource(R.string.your_mods), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.archive_prompt), color = MaterialTheme.colorScheme.secondary)
        Button(onClick = onSelectFiles, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.import_mod_archive))
        }
        if (inspecting.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator()
                Text(stringResource(R.string.inspecting_count, inspecting.size))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.inspection_history), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.file_count, inspections.size), color = MaterialTheme.colorScheme.secondary)
        }
        if (inspections.isEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.no_files_inspected), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.imported_files_note), color = MaterialTheme.colorScheme.secondary)
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(inspections, key = { it.id }) { item ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(item.name, style = MaterialTheme.typography.titleMedium)
                            Text(item.kind, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Text(item.summary)
                            item.details.forEach { detail ->
                                Text(stringResource(R.string.bullet_detail, detail), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                            }
                            item.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun TrainerScreen() {
    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(stringResource(R.string.trainer_upper), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(stringResource(R.string.game_controls), style = MaterialTheme.typography.headlineMedium)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.trainer_disconnected), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.trainer_preview_note),
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
        Text(stringResource(R.string.player_section), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
        TrainerOption(stringResource(R.string.infinite_health))
        TrainerOption(stringResource(R.string.infinite_stamina))
        TrainerOption(stringResource(R.string.never_wanted))
        TrainerOption(stringResource(R.string.unlimited_ammo))
        Text(stringResource(R.string.world_section), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
        TrainerOption(stringResource(R.string.freeze_time))
        TrainerOption(stringResource(R.string.clear_weather))
        TrainerOption(stringResource(R.string.repair_vehicle))
    }
}

@androidx.compose.runtime.Composable
private fun TrainerOption(label: String) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(label, style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(R.string.trainer_unavailable), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
            androidx.compose.material3.Switch(checked = false, onCheckedChange = {}, enabled = false)
        }
    }
}

@androidx.compose.runtime.Composable
private fun SettingsScreen() {
    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(stringResource(R.string.settings_upper), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(stringResource(R.string.launcher_settings), style = MaterialTheme.typography.headlineMedium)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.language), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.english), color = MaterialTheme.colorScheme.secondary)
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.about_launcher), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.version_info), color = MaterialTheme.colorScheme.secondary)
                Text(stringResource(R.string.created_by), color = MaterialTheme.colorScheme.secondary)
            }
        }
    }
}

}
