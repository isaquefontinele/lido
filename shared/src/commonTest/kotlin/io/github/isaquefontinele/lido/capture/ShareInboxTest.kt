package io.github.isaquefontinele.lido.capture

import io.github.isaquefontinele.lido.db.LidoDatabase
import io.github.isaquefontinele.lido.library.LibraryRepository
import io.github.isaquefontinele.lido.library.createTestDriver
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlinx.io.writeString
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ShareInboxTest {
    private val driver = createTestDriver()
    private val dispatcher = StandardTestDispatcher()
    private val repository = LibraryRepository(LidoDatabase(driver), dispatcher)
    private var nextId = 0
    private val captureService = CaptureService(repository, dispatcher, newId = { "id${nextId++}" }, now = { 0 })
    private val scheduled = mutableListOf<String>()
    private val inbox = ShareInbox(captureService, scheduler = { scheduled += it })
    private val directory = Path(SystemTemporaryDirectory, "lido-inbox-${Random.nextLong().toULong()}")

    @AfterTest
    fun tearDown() {
        if (SystemFileSystem.exists(directory)) {
            SystemFileSystem.list(directory).forEach { SystemFileSystem.delete(it) }
            SystemFileSystem.delete(directory)
        }
        driver.close()
    }

    private fun write(name: String, content: String) {
        SystemFileSystem.createDirectories(directory)
        SystemFileSystem.sink(Path(directory, name)).buffered().use { it.writeString(content) }
    }

    @Test
    fun sharedLinksAreSavedQueuedAndRemovedFromTheInbox() = runTest(dispatcher) {
        write("1.json", """{"text":"https://example.com/a","title":"A title"}""")
        write("2.json", """{"text":"Look at this: https://example.com/b via app"}""")

        assertEquals(2, inbox.drain(directory))

        val items = repository.observeItems().first().sortedBy { it.id }
        assertEquals(listOf("https://example.com/a", "https://example.com/b"), items.map { it.url })
        assertEquals("A title", items.first().title)
        assertEquals(listOf("id0", "id1"), scheduled)
        assertTrue(SystemFileSystem.list(directory).isEmpty())
    }

    @Test
    fun entriesWithoutALinkOrUnreadableAreDiscarded() = runTest(dispatcher) {
        write("1.json", """{"text":"no link here"}""")
        write("2.json", "not json")
        write("notes.txt", "ignored")

        assertEquals(0, inbox.drain(directory))

        assertEquals(emptyList(), repository.observeItems().first())
        assertEquals(listOf("notes.txt"), SystemFileSystem.list(directory).map { it.name })
    }

    @Test
    fun missingInboxIsEmpty() = runTest(dispatcher) {
        assertEquals(0, inbox.drain(directory))
    }
}
