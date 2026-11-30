package io.github.isaquefontinele.lido.capture

import kotlinx.coroutines.CancellationException
import kotlinx.io.buffered
import kotlinx.io.files.FileSystem
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readString
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * One share handed over by a share extension that cannot write to the database itself
 * (the iOS Share Extension). Stored as `<anything>.json` in the inbox directory.
 */
@Serializable
data class SharedEntry(val text: String, val title: String? = null)

/**
 * Picks up shares left in a directory (on iOS, inside the App Group container) and feeds them
 * into the normal save → extraction queue path. Files are deleted once handled.
 */
class ShareInbox(
    private val captureService: CaptureService,
    private val scheduler: ExtractionScheduler,
    private val fileSystem: FileSystem = SystemFileSystem,
) {
    private val json = Json { ignoreUnknownKeys = true }

    /** Handles every entry in [directory], oldest file name first; returns how many links were saved. */
    suspend fun drain(directory: Path): Int {
        if (!fileSystem.exists(directory)) return 0
        var saved = 0
        val files = fileSystem.list(directory).filter { it.name.endsWith(".json") }.sortedBy { it.name }
        for (file in files) {
            val entry = try {
                json.decodeFromString<SharedEntry>(fileSystem.source(file).buffered().use { it.readString() })
            } catch (e: CancellationException) {
                throw e
            } catch (e: SerializationException) {
                null // Unreadable entries are dropped instead of blocking the inbox.
            } catch (e: IllegalArgumentException) {
                null
            }
            if (entry != null) {
                val result = captureService.saveSharedText(entry.text, entry.title)
                if (result is CaptureResult.Saved) {
                    scheduler.schedule(result.itemId)
                    saved++
                }
            }
            fileSystem.delete(file, mustExist = false)
        }
        return saved
    }
}
