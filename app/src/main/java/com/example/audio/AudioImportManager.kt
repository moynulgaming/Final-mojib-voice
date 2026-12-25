package com.example.audio

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.VoiceItemEntity
import com.example.data.repo.VoiceRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ImportResult(
    val importedVoices: Int = 0,
    val createdCategories: Int = 0,
    val createdPlaylists: Int = 0,
    val attachedThumbnails: Int = 0,
    val skippedFiles: Int = 0,
    val usedManifestName: String? = null,
    val packName: String? = null,
    val error: String? = null
)

private data class ManifestVoiceEntry(
    val file: String,
    val title: String?,
    val category: String?,
    val image: String?,
    val icon: String?,
    val note: String?,
    val volume: Float?,
    val speed: Float?,
    val favorite: Boolean?,
    val playlists: List<String>,
    val order: Int?
)

class AudioImportManager(
    private val context: Context,
    private val repository: VoiceRepository
) {
    /**
     * Imports one or multiple individual audio files selected via SAF OpenMultipleDocuments.
     */
    suspend fun importAudioUris(
        uris: List<Uri>,
        profileId: Long,
        defaultCategoryId: Long?
    ): ImportResult = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext ImportResult(error = "No files selected")
        var imported = 0
        var skipped = 0

        for (uri in uris) {
            try {
                val originalName = queryDisplayName(uri) ?: "voice_${System.currentTimeMillis()}.mp3"
                val ext = FormatUtils.extensionOf(originalName)
                if (ext !in FormatUtils.SUPPORTED_AUDIO_EXTENSIONS) {
                    skipped++
                    continue
                }
                val dest = File(repository.audioDir, "${UUID.randomUUID()}_${FormatUtils.safeFileName(originalName)}")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(dest).use { output ->
                        input.copyTo(output)
                    }
                } ?: run {
                    skipped++
                    continue
                }

                val durationMs = extractDurationMs(dest)
                val sizeBytes = dest.length()
                val title = FormatUtils.titleFromFileName(originalName)

                repository.insertVoice(
                    VoiceItemEntity(
                        profileId = profileId,
                        categoryId = defaultCategoryId,
                        title = title,
                        filePath = dest.absolutePath,
                        originalFileName = originalName,
                        mimeType = FormatUtils.mimeTypeForExtension(ext),
                        format = ext.uppercase(Locale.US),
                        durationMs = durationMs,
                        fileSizeBytes = sizeBytes,
                        iconName = "RecordVoiceOver"
                    )
                )
                imported++
            } catch (_: Exception) {
                skipped++
            }
        }

        ImportResult(
            importedVoices = imported,
            skippedFiles = skipped,
            error = if (imported == 0) "No supported audio files (MP3, WAV, OGG, M4A, AAC) found." else null
        )
    }

    /**
     * Copies an image selected via Android Photo Picker into internal storage and returns its path.
     */
    suspend fun saveThumbnailFromUri(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val mime = context.contentResolver.getType(uri).orEmpty().lowercase(Locale.US)
            val ext = when {
                mime.contains("png") -> "png"
                mime.contains("webp") -> "webp"
                else -> "jpg"
            }
            val dest = File(repository.thumbnailDir, "thumb_${UUID.randomUUID()}.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            } ?: return@runCatching null
            dest.absolutePath
        }.getOrNull()
    }

    /**
     * Imports a ZIP voice pack bundle containing multiple audio files, optional images,
     * and a `.json` instruction manifest describing titles, categories, thumbnails,
     * playlists, volume, speed, favorites, notes, and sort order.
     * Falls back gracefully if no `.json` file is present by spreading out all audio files
     * and auto-matching images with matching base names.
     */
    suspend fun importZipPack(
        zipUri: Uri,
        profileId: Long,
        fallbackCategoryId: Long?
    ): ImportResult = withContext(Dispatchers.IO) {
        val packDisplayName = (queryDisplayName(zipUri) ?: "voice_pack.zip").substringBeforeLast('.')
        val stagingDir = File(context.cacheDir, "zip_import_${System.currentTimeMillis()}").apply { mkdirs() }

        try {
            val canonicalStaging = stagingDir.canonicalPath
            var extractedCount = 0
            val maxTotalBytes = 500L * 1024L * 1024L // 500 MB safety ceiling
            var totalBytes = 0L

            context.contentResolver.openInputStream(zipUri)?.use { raw ->
                ZipInputStream(BufferedInputStream(raw)).use { zis ->
                    var entry: ZipEntry? = zis.nextEntry
                    while (entry != null) {
                        val name = entry.name
                        if (!entry.isDirectory && !name.startsWith("__MACOSX") && !name.contains("/._")) {
                            val outFile = File(stagingDir, name)
                            val canonicalOut = outFile.canonicalPath
                            // Strict Zip-Slip traversal protection
                            if (!canonicalOut.startsWith(canonicalStaging + File.separator)) {
                                zis.closeEntry()
                                entry = zis.nextEntry
                                continue
                            }
                            outFile.parentFile?.mkdirs()
                            val buffer = ByteArray(8192)
                            FileOutputStream(outFile).use { fos ->
                                BufferedOutputStream(fos).use { bos ->
                                    var read: Int
                                    while (zis.read(buffer).also { read = it } != -1) {
                                        totalBytes += read
                                        if (totalBytes > maxTotalBytes) {
                                            return@withContext ImportResult(error = "ZIP archive exceeds 500 MB safety limit.")
                                        }
                                        bos.write(buffer, 0, read)
                                    }
                                }
                            }
                            extractedCount++
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } ?: return@withContext ImportResult(error = "Could not open ZIP file.")

            if (extractedCount == 0) {
                return@withContext ImportResult(error = "The selected ZIP file is empty.")
            }

            val allFiles = stagingDir.walkTopDown().filter { it.isFile }.toList()
            val audioFiles = allFiles.filter { FormatUtils.extensionOf(it.name) in FormatUtils.SUPPORTED_AUDIO_EXTENSIONS }
            val imageFiles = allFiles.filter { FormatUtils.extensionOf(it.name) in FormatUtils.SUPPORTED_IMAGE_EXTENSIONS }
            val jsonFiles = allFiles.filter { FormatUtils.extensionOf(it.name) == "json" }
                .sortedBy { file ->
                    when (file.name.lowercase(Locale.US)) {
                        "manifest.json", "pack.json", "voices.json", "index.json", "config.json" -> 0
                        else -> 1
                    }
                }

            if (audioFiles.isEmpty()) {
                return@withContext ImportResult(error = "No MP3, WAV, OGG, M4A, or AAC audio files found inside the ZIP.")
            }

            // Build lookup maps for both relative path and filename
            val audioByKey = buildFileLookupMap(stagingDir, audioFiles)
            val imageByKey = buildFileLookupMap(stagingDir, imageFiles)

            // Parse manifest instructions if a JSON file exists
            var manifestName: String? = null
            var packTitle: String = packDisplayName
            val manifestEntries = mutableListOf<ManifestVoiceEntry>()
            val categoryColorMap = mutableMapOf<String, String>()
            val categoryIconMap = mutableMapOf<String, String>()

            for (jf in jsonFiles) {
                val parsed = runCatching { parseManifestJson(jf.readText(Charsets.UTF_8)) }.getOrNull()
                if (parsed != null && parsed.voices.isNotEmpty()) {
                    manifestName = jf.name
                    if (!parsed.packName.isNullOrBlank()) packTitle = parsed.packName
                    manifestEntries.addAll(parsed.voices)
                    categoryColorMap.putAll(parsed.categoryColors)
                    categoryIconMap.putAll(parsed.categoryIcons)
                    break
                }
            }

            val existingCategoryNames = repository.getCategories(profileId).map { it.name.lowercase(Locale.US) }.toMutableSet()
            val createdCategoryCount = mutableListOf(0)
            val createdPlaylistNames = mutableSetOf<String>()
            val usedAudioPaths = mutableSetOf<String>()
            val savedThumbCache = mutableMapOf<String, String>() // staging path -> permanent path
            var imported = 0
            var attachedThumbs = 0

            suspend fun ensureCategoryId(name: String?): Long? {
                if (name.isNullOrBlank()) return fallbackCategoryId
                val key = name.trim().lowercase(Locale.US)
                val isNew = key !in existingCategoryNames
                val id = repository.getOrCreateCategory(
                    profileId = profileId,
                    name = name.trim(),
                    colorKey = categoryColorMap[key] ?: "CYAN",
                    iconName = categoryIconMap[key] ?: "Folder"
                )
                if (isNew) {
                    existingCategoryNames.add(key)
                    createdCategoryCount[0]++
                }
                return id
            }

            suspend fun copyImagePermanently(src: File): String {
                savedThumbCache[src.canonicalPath]?.let { return it }
                val ext = FormatUtils.extensionOf(src.name).ifEmpty { "jpg" }
                val dest = File(repository.thumbnailDir, "pack_img_${UUID.randomUUID()}.$ext")
                src.copyTo(dest, overwrite = true)
                savedThumbCache[src.canonicalPath] = dest.absolutePath
                return dest.absolutePath
            }

            suspend fun copyAudioAndSave(
                audioFile: File,
                entry: ManifestVoiceEntry?,
                sortFallback: Int
            ) {
                if (audioFile.canonicalPath in usedAudioPaths) return
                usedAudioPaths.add(audioFile.canonicalPath)

                val ext = FormatUtils.extensionOf(audioFile.name)
                val destAudio = File(repository.audioDir, "${UUID.randomUUID()}_${FormatUtils.safeFileName(audioFile.name)}")
                audioFile.copyTo(destAudio, overwrite = true)

                // Match image: manifest explicit -> same base name -> folder cover image
                val matchedImageFile = entry?.image?.let { findMatchingFile(it, imageByKey, imageFiles) }
                    ?: run {
                        val baseName = audioFile.nameWithoutExtension.lowercase(Locale.US)
                        imageFiles.firstOrNull { it.nameWithoutExtension.lowercase(Locale.US) == baseName }
                    }

                val permanentThumb = matchedImageFile?.let {
                    attachedThumbs++
                    copyImagePermanently(it)
                }

                val catId = if (!entry?.category.isNullOrBlank()) {
                    ensureCategoryId(entry?.category)
                } else {
                    // Use parent folder name as category when organized into subfolders
                    val relParent = audioFile.parentFile?.relativeToOrNull(stagingDir)?.path.orEmpty()
                    val folderCat = relParent.substringAfterLast('/').takeIf {
                        it.isNotBlank() && it != "." && !it.equals("audio", true) && !it.equals("voices", true) && !it.equals("sounds", true)
                    }
                    ensureCategoryId(folderCat)
                }

                val voiceId = repository.insertVoice(
                    VoiceItemEntity(
                        profileId = profileId,
                        categoryId = catId,
                        title = entry?.title?.takeIf { it.isNotBlank() } ?: FormatUtils.titleFromFileName(audioFile.name),
                        filePath = destAudio.absolutePath,
                        originalFileName = audioFile.name,
                        mimeType = FormatUtils.mimeTypeForExtension(ext),
                        format = ext.uppercase(Locale.US),
                        durationMs = extractDurationMs(destAudio),
                        fileSizeBytes = destAudio.length(),
                        thumbnailPath = permanentThumb,
                        iconName = entry?.icon?.takeIf { it.isNotBlank() } ?: "RecordVoiceOver",
                        note = entry?.note.orEmpty(),
                        isFavorite = entry?.favorite ?: false,
                        volume = (entry?.volume ?: 1.0f).coerceIn(0f, 1f),
                        speed = (entry?.speed ?: 1.0f).coerceIn(0.5f, 2.0f),
                        sortOrder = entry?.order ?: sortFallback,
                        sourcePackName = packTitle
                    )
                )

                entry?.playlists?.forEach { plName ->
                    val trimmed = plName.trim()
                    if (trimmed.isNotEmpty()) {
                        val plId = repository.getOrCreatePlaylist(profileId, trimmed, "Imported from $packTitle")
                        repository.addVoiceToPlaylist(plId, voiceId)
                        createdPlaylistNames.add(trimmed.lowercase(Locale.US))
                    }
                }
                imported++
            }

            // 1. Import all voices specified in the JSON manifest in order
            manifestEntries.forEachIndexed { idx, entry ->
                val matchedAudio = findMatchingFile(entry.file, audioByKey, audioFiles)
                if (matchedAudio != null) {
                    copyAudioAndSave(matchedAudio, entry, idx)
                }
            }

            // 2. Also spread out any extra audio files present in the ZIP not listed in JSON
            audioFiles.sortedBy { it.name.lowercase(Locale.US) }.forEachIndexed { idx, file ->
                if (file.canonicalPath !in usedAudioPaths) {
                    copyAudioAndSave(file, null, manifestEntries.size + idx)
                }
            }

            ImportResult(
                importedVoices = imported,
                createdCategories = createdCategoryCount[0],
                createdPlaylists = createdPlaylistNames.size,
                attachedThumbnails = attachedThumbs,
                usedManifestName = manifestName,
                packName = packTitle
            )
        } catch (e: Exception) {
            ImportResult(error = "Failed to import ZIP pack: ${e.message ?: "Invalid archive"}")
        } finally {
            runCatching { stagingDir.deleteRecursively() }
        }
    }

    /**
     * Exports a profile's voice library into a shareable ZIP archive containing
     * audio files, thumbnail images, and a clean `manifest.json` instruction file.
     */
    suspend fun exportProfileToZip(
        destUri: Uri,
        profileId: Long,
        profileName: String
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val voices = repository.getVoices(profileId)
            val categories = repository.getCategories(profileId).associateBy { it.id }
            val playlists = repository.observePlaylists(profileId) // unused
            val voicesArray = JSONArray()
            val addedEntries = mutableSetOf<String>()

            context.contentResolver.openOutputStream(destUri)?.use { raw ->
                ZipOutputStream(BufferedOutputStream(raw)).use { zos ->
                    voices.forEachIndexed { idx, voice ->
                        val audioFile = File(voice.filePath)
                        if (!audioFile.exists()) return@forEachIndexed

                        val safeAudioName = "${idx + 1}_${FormatUtils.safeFileName(voice.originalFileName)}"
                        val audioEntryPath = "audio/$safeAudioName"
                        if (addedEntries.add(audioEntryPath)) {
                            zos.putNextEntry(ZipEntry(audioEntryPath))
                            FileInputStream(audioFile).use { it.copyTo(zos) }
                            zos.closeEntry()
                        }

                        var imageEntryPath: String? = null
                        voice.thumbnailPath?.let { tp ->
                            val imgFile = File(tp)
                            if (imgFile.exists()) {
                                val imgExt = FormatUtils.extensionOf(imgFile.name).ifEmpty { "jpg" }
                                val path = "images/${idx + 1}_${FormatUtils.safeFileName(voice.title)}.$imgExt"
                                if (addedEntries.add(path)) {
                                    zos.putNextEntry(ZipEntry(path))
                                    FileInputStream(imgFile).use { it.copyTo(zos) }
                                    zos.closeEntry()
                                    imageEntryPath = path
                                }
                            }
                        }

                        val obj = JSONObject().apply {
                            put("file", audioEntryPath)
                            put("title", voice.title)
                            put("category", categories[voice.categoryId]?.name ?: "General")
                            if (imageEntryPath != null) put("image", imageEntryPath)
                            put("icon", voice.iconName)
                            put("note", voice.note)
                            put("volume", voice.volume.toDouble())
                            put("speed", voice.speed.toDouble())
                            put("favorite", voice.isFavorite)
                            put("order", voice.sortOrder)
                        }
                        voicesArray.put(obj)
                    }

                    val categoriesArray = JSONArray()
                    categories.values.forEach { cat ->
                        categoriesArray.put(
                            JSONObject().apply {
                                put("name", cat.name)
                                put("color", cat.colorKey)
                                put("icon", cat.iconName)
                            }
                        )
                    }

                    val root = JSONObject().apply {
                        put("pack_name", profileName)
                        put("version", 1)
                        put("created_with", "Mojib Voice")
                        put("categories", categoriesArray)
                        put("voices", voicesArray)
                    }

                    zos.putNextEntry(ZipEntry("manifest.json"))
                    zos.write(root.toString(2).toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
            } ?: error("Cannot write destination file")

            voices.size
        }
    }

    private data class ParsedManifest(
        val packName: String?,
        val voices: List<ManifestVoiceEntry>,
        val categoryColors: Map<String, String>,
        val categoryIcons: Map<String, String>
    )

    private fun parseManifestJson(raw: String): ParsedManifest? {
        val trimmed = raw.trim().removePrefix("\uFEFF")
        val voices = mutableListOf<ManifestVoiceEntry>()
        val categoryColors = mutableMapOf<String, String>()
        val categoryIcons = mutableMapOf<String, String>()
        var packName: String? = null

        if (trimmed.startsWith("[")) {
            val arr = JSONArray(trimmed)
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { parseVoiceObject(it)?.let(voices::add) }
            }
            return ParsedManifest(null, voices, categoryColors, categoryIcons)
        }

        if (!trimmed.startsWith("{")) return null
        val root = JSONObject(trimmed)
        packName = root.optString("pack_name").ifBlank { root.optString("name") }.ifBlank { null }

        root.optJSONArray("categories")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val catName = obj.optString("name").trim().lowercase(Locale.US)
                if (catName.isNotEmpty()) {
                    obj.optString("color").takeIf { it.isNotBlank() }?.let { categoryColors[catName] = it.uppercase(Locale.US) }
                    obj.optString("icon").takeIf { it.isNotBlank() }?.let { categoryIcons[catName] = it }
                }
            }
        }

        val voiceArray = root.optJSONArray("voices")
            ?: root.optJSONArray("items")
            ?: root.optJSONArray("sounds")
            ?: root.optJSONArray("files")
            ?: root.optJSONArray("tracks")

        if (voiceArray != null) {
            for (i in 0 until voiceArray.length()) {
                voiceArray.optJSONObject(i)?.let { parseVoiceObject(it)?.let(voices::add) }
            }
        }

        return ParsedManifest(packName, voices, categoryColors, categoryIcons)
    }

    private fun parseVoiceObject(obj: JSONObject): ManifestVoiceEntry? {
        val file = obj.optString("file")
            .ifBlank { obj.optString("audio") }
            .ifBlank { obj.optString("path") }
            .ifBlank { obj.optString("filename") }
            .trim()
        if (file.isEmpty()) return null

        val playlists = mutableListOf<String>()
        obj.optJSONArray("playlists")?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optString(i).takeIf { it.isNotBlank() }?.let(playlists::add)
            }
        }
        obj.optString("playlist").takeIf { it.isNotBlank() }?.let(playlists::add)

        return ManifestVoiceEntry(
            file = file,
            title = obj.optString("title").ifBlank { obj.optString("name") }.ifBlank { null },
            category = obj.optString("category").ifBlank { obj.optString("group") }.ifBlank { obj.optString("folder") }.ifBlank { null },
            image = obj.optString("image").ifBlank { obj.optString("thumbnail") }.ifBlank { obj.optString("icon_image") }.ifBlank { obj.optString("cover") }.ifBlank { null },
            icon = obj.optString("icon").ifBlank { null },
            note = obj.optString("note").ifBlank { obj.optString("description") }.ifBlank { null },
            volume = if (obj.has("volume")) obj.optDouble("volume", 1.0).toFloat() else null,
            speed = if (obj.has("speed")) obj.optDouble("speed", 1.0).toFloat() else null,
            favorite = if (obj.has("favorite")) obj.optBoolean("favorite") else null,
            playlists = playlists,
            order = if (obj.has("order")) obj.optInt("order") else null
        )
    }

    private fun buildFileLookupMap(root: File, files: List<File>): Map<String, File> {
        val map = mutableMapOf<String, File>()
        for (f in files) {
            val rel = f.relativeTo(root).path.replace('\\', '/').lowercase(Locale.US)
            map[rel] = f
            map.putIfAbsent(f.name.lowercase(Locale.US), f)
            map.putIfAbsent(f.nameWithoutExtension.lowercase(Locale.US), f)
        }
        return map
    }

    private fun findMatchingFile(ref: String, lookup: Map<String, File>, allFiles: List<File>): File? {
        val norm = ref.trim().replace('\\', '/').removePrefix("./").lowercase(Locale.US)
        lookup[norm]?.let { return it }
        val base = norm.substringAfterLast('/')
        lookup[base]?.let { return it }
        val noExt = base.substringBeforeLast('.')
        return lookup[noExt] ?: allFiles.firstOrNull { it.name.equals(base, ignoreCase = true) }
    }

    private fun extractDurationMs(file: File): Long {
        return runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(file.absolutePath)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            } finally {
                retriever.release()
            }
        }.getOrDefault(0L)
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }
}
