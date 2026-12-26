package com.adamixeraiop.android.eclipsehome.core

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.ContextCompat
import java.io.File
import java.util.Locale

data class DeviceStorageEntry(
    val file: File,
    val name: String,
    val absolutePath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val childCount: Int,
    val extension: String
)

data class StorageShortcut(
    val label: String,
    val directory: File
)

/**
 * Manages real Android All Files Access (MANAGE_EXTERNAL_STORAGE on Android 11+,
 * READ/WRITE_EXTERNAL_STORAGE on Android 10 and below) and direct filesystem browsing.
 */
object AllFilesPermissionHelper {

    fun requiresSpecialSettingsScreen(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    fun legacyStoragePermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) {
            arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            )
        } else {
            emptyArray()
        }
    }

    fun hasAllFilesAccess(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)
        } else {
            val readGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            val writeGranted = if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
            readGranted && writeGranted
        }
    }

    fun buildManageAllFilesIntent(context: Context): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val appIntent = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
            if (appIntent.resolveActivity(context.packageManager) != null) {
                return appIntent
            }
            val allAppsIntent = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
            if (allAppsIntent.resolveActivity(context.packageManager) != null) {
                return allAppsIntent
            }
        }
        return Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        )
    }

    fun launchManageAllFilesSettings(context: Context): Boolean {
        return runCatching {
            val intent = buildManageAllFilesIntent(context).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun storageRootDirectory(): File {
        val primary = runCatching { Environment.getExternalStorageDirectory() }.getOrNull()
        if (primary != null && primary.exists()) return primary
        val fallback = File("/storage/emulated/0")
        return if (fallback.exists()) fallback else File("/")
    }

    fun quickStorageShortcuts(): List<StorageShortcut> {
        val root = storageRootDirectory()
        val candidates = listOf(
            "Internal" to root,
            "Downloads" to File(root, Environment.DIRECTORY_DOWNLOADS),
            "Documents" to File(root, Environment.DIRECTORY_DOCUMENTS),
            "Pictures" to File(root, Environment.DIRECTORY_PICTURES),
            "DCIM" to File(root, Environment.DIRECTORY_DCIM),
            "Music" to File(root, Environment.DIRECTORY_MUSIC),
            "Movies" to File(root, Environment.DIRECTORY_MOVIES)
        )
        return candidates
            .filter { (_, dir) -> dir.exists() && dir.isDirectory }
            .distinctBy { (_, dir) -> dir.absolutePath }
            .map { (label, dir) -> StorageShortcut(label = label, directory = dir) }
    }

    fun listDirectoryEntries(
        directory: File,
        showHidden: Boolean = false,
        searchQuery: String = ""
    ): Result<List<DeviceStorageEntry>> = runCatching {
        if (!directory.exists() || !directory.isDirectory) {
            throw IllegalStateException("Directory not found: ${directory.absolutePath}")
        }
        val raw = directory.listFiles()
            ?: throw SecurityException("Android blocked access to ${directory.name}. Grant All Files Access or pick another folder.")

        val q = searchQuery.trim().lowercase(Locale.US)
        raw.asSequence()
            .filter { file ->
                if (!showHidden && file.name.startsWith(".")) return@filter false
                if (q.isNotEmpty() && !file.name.lowercase(Locale.US).contains(q)) return@filter false
                true
            }
            .map { file ->
                val isDir = file.isDirectory
                val childCount = if (isDir) {
                    runCatching { file.list()?.size ?: 0 }.getOrDefault(0)
                } else {
                    0
                }
                DeviceStorageEntry(
                    file = file,
                    name = file.name,
                    absolutePath = file.absolutePath,
                    isDirectory = isDir,
                    sizeBytes = if (isDir) 0L else runCatching { file.length() }.getOrDefault(0L),
                    lastModifiedMs = runCatching { file.lastModified() }.getOrDefault(0L),
                    childCount = childCount,
                    extension = if (isDir) "" else file.extension.lowercase(Locale.US)
                )
            }
            .sortedWith(
                compareByDescending<DeviceStorageEntry> { it.isDirectory }
                    .thenBy { it.name.lowercase(Locale.US) }
            )
            .toList()
    }
}
