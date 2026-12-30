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
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge)
                        Text(
                            stringResource(R.string.subtitle),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(stringResource(R.string.inspect_files), style = MaterialTheme.typography.titleLarge)
                                Text(
                                    stringResource(R.string.inspect_description)
                                )
                                Button(onClick = { packagePicker.launch(arrayOf("*/*")) }) {
                                    Text(stringResource(R.string.select_files))
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(stringResource(R.string.inspection_results), style = MaterialTheme.typography.titleLarge)
                            Text(stringResource(R.string.file_count, inspections.size))
                        }

                        if (inspecting.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator()
                                Text(stringResource(R.string.inspecting_count, inspecting.size))
                            }
                        }

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(inspections, key = { it.id }) { item ->
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(item.name, style = MaterialTheme.typography.titleMedium)
                                        Text(item.kind, style = MaterialTheme.typography.labelLarge)
                                        Text(item.summary)
                                        item.details.forEach { detail ->
                                            Text("• " + detail, style = MaterialTheme.typography.bodySmall)
                                        }
                                        item.error?.let {
                                            Text(it, color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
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
}
