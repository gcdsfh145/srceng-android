package me.nillerusr

import android.content.SharedPreferences
import android.os.Bundle
import android.os.Environment
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.valvesoftware.source.R
import java.io.File
import java.io.IOException
import java.util.Locale

class DirchActivity : ComponentActivity() {
    private lateinit var preferences: SharedPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferences = getSharedPreferences("mod", MODE_PRIVATE)
        enableEdgeToEdge()
        val uiStyle = try {
            when (preferences.getString("ui_style", null)) {
                "MATERIAL" -> UiStyle.MATERIAL
                else -> UiStyle.FLOW
            }
        } catch (_: Exception) { UiStyle.FLOW }
        val themeMode = try {
            ThemeMode.valueOf(preferences.getString("theme_mode", ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name)
        } catch (_: Exception) { ThemeMode.SYSTEM }
        setContent {
            AppTheme(uiStyle = uiStyle, themeMode = themeMode) {
                DirectoryScreen(
                    roots = storageRoots(),
                    onSelect = { path ->
                        preferences.edit().putString("gamepath", "$path/").apply()
                        setResult(RESULT_OK)
                        finish()
                    },
                    onCancel = ::finish
                )
            }
        }
    }

    private fun storageRoots(): List<File> {
        val roots = linkedMapOf<String, File>()
        fun add(file: File?) {
            if (file != null && file.isDirectory && file.canRead()) {
                roots[file.absolutePath.lowercase(Locale.ROOT)] = file
            }
        }
        add(Environment.getExternalStorageDirectory())
        File("/storage").listFiles()?.forEach(::add)
        return roots.values.sortedBy { it.absolutePath.lowercase(Locale.ROOT) }
    }
}

private data class DirectoryEntry(val file: File, val isParent: Boolean = false)

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun DirectoryScreen(
    roots: List<File>,
    onSelect: (String) -> Unit,
    onCancel: () -> Unit,
) {
    var currentPath by rememberSaveable { mutableStateOf<String?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val fluid = LocalUiStyle.current == UiStyle.FLOW

    val entries = remember(currentPath, roots, searchQuery) {
        if (currentPath == null) {
            roots.map { DirectoryEntry(it) }
        } else {
            val current = File(currentPath!!)
            buildList {
                current.parentFile?.let { add(DirectoryEntry(it, isParent = true)) }
                current.listFiles()
                    ?.filter { it.isDirectory && it.canRead() }
                    ?.sortedBy { it.name.lowercase(Locale.ROOT) }
                    ?.forEach { add(DirectoryEntry(it)) }
            }
        }.let { list ->
            if (searchQuery.isBlank()) list
            else list.filter { entry ->
                entry.file.name.lowercase(Locale.ROOT).contains(searchQuery.lowercase(Locale.ROOT))
            }
        }
    }

    Scaffold(
        topBar = {
            if (fluid) {
                LargeTopAppBar(
                    title = { Text(stringResource(R.string.srceng_section_game_resources), fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onCancel) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.srceng_cancel))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                )
            } else {
                TopAppBar(
                    title = {
                        Column {
                            Text(stringResource(R.string.srceng_launcher_set_game_path), fontWeight = FontWeight.Bold)
                            Text(
                                currentPath ?: stringResource(R.string.srceng_choose_location),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    navigationIcon = {
                        TextButton(onClick = onCancel) {
                            Text(stringResource(R.string.srceng_cancel))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
                )
            }
        },
        bottomBar = {
            Button(
                onClick = { currentPath?.let(onSelect) },
                enabled = currentPath != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(stringResource(R.string.srceng_use_current_dir))
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (fluid) {
                    Text(
                        currentPath ?: stringResource(R.string.srceng_choose_location),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                // Search bar
                if (currentPath != null) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(stringResource(R.string.srceng_filter_dir)) },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.Search,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = stringResource(R.string.srceng_launcher_ok)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }

                // Directory count
                if (currentPath != null) {
                    val count = entries.size
                    Text(
                        text = stringResource(
                            if (count == 1) R.string.srceng_dir_count_one else R.string.srceng_dir_count,
                            count
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                    )
                }

                LazyColumn(
                    modifier = if (fluid) Modifier.padding(horizontal = 16.dp).clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surfaceContainer) else Modifier,
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    if (entries.isEmpty()) {
                        item {
                            Text(
                                text = if (searchQuery.isBlank())
                                    stringResource(R.string.srceng_no_readable_dirs)
                                else
                                    stringResource(R.string.srceng_no_match, searchQuery),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(24.dp)
                            )
                        }
                    }
                    items(entries, key = { it.file.absolutePath }) { entry ->
                        DirectoryItem(
                            entry = entry,
                            isSelected = entry.file.absolutePath == currentPath,
                            onClick = {
                                currentPath = try {
                                    entry.file.canonicalPath
                                } catch (_: IOException) {
                                    entry.file.absolutePath
                                }
                                searchQuery = ""
                            }
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            modifier = Modifier.padding(start = 72.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectoryItem(
    entry: DirectoryEntry,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val containerColor = if (isSelected)
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
    else
        if (LocalUiStyle.current == UiStyle.FLOW) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surface

    ListItem(
        headlineContent = {
            Text(
                text = if (entry.isParent) ".." else entry.file.name.ifEmpty { entry.file.path },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (entry.isParent) FontWeight.Medium else FontWeight.Normal
            )
        },
        supportingContent = {
            Text(
                entry.file.absolutePath,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        leadingContent = {
            Icon(
                imageVector = if (entry.isParent) Icons.AutoMirrored.Filled.ArrowBack else Icons.Filled.Home,
                contentDescription = null,
                tint = if (entry.isParent) MaterialTheme.colorScheme.primary
                       else MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        colors = ListItemDefaults.colors(containerColor = containerColor),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    )
}

@Preview(showBackground = true)
@Composable
private fun DirectoryPreview() {
    AppTheme {
        DirectoryScreen(listOf(File("/sdcard")), {}, {})
    }
}
