package com.cod3uchiha.fivelauncher

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    private val selectedPackages = mutableStateListOf<Uri>()

    private val packagePicker = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        uris.forEach { uri ->
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            if (uri !in selectedPackages) selectedPackages.add(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text("5Launcher", style = MaterialTheme.typography.headlineLarge)
                        Text(
                            "FiveStation companion project",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Package workspace", style = MaterialTheme.typography.titleLarge)
                                Text("Select game or mod archives to inventory. Files are not modified or installed.")
                                Button(onClick = {
                                    packagePicker.launch(arrayOf("*/*"))
                                }) {
                                    Text("Select files")
                                }
                            }
                        }
                        Text("Selected files: ${selectedPackages.size}")
                        selectedPackages.forEachIndexed { index, uri ->
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text("${index + 1}. ${uri.lastPathSegment ?: uri}")
                            }
                        }
                        Text(
                            "Compatibility and installation support will be added only after the FiveStation interfaces are verified.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}
