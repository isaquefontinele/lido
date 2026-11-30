package io.github.isaquefontinele.lido.di

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import io.github.isaquefontinele.lido.capture.InProcessQueueRunTrigger
import io.github.isaquefontinele.lido.capture.QueueRunTrigger
import io.github.isaquefontinele.lido.capture.ShareInbox
import io.github.isaquefontinele.lido.db.LidoDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.io.files.Path
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.mp.KoinPlatform

actual val platformModule: Module = module {
    single<SqlDriver> { NativeSqliteDriver(LidoDatabase.Schema, DATABASE_NAME) }
    // Runs while the app is open; background refresh (BGTaskScheduler) is a later addition.
    single<QueueRunTrigger> { InProcessQueueRunTrigger(get(), get(), now = ::now) }
}

/** Entry point for Swift, which cannot call functions with default arguments. */
fun doInitKoin() {
    initKoin()
}

/**
 * Called by the iOS app when it starts or returns to the foreground, with the inbox directory the
 * Share Extension writes to inside the App Group container.
 */
fun drainShareInbox(directory: String) {
    val koin = KoinPlatform.getKoin()
    koin.get<CoroutineScope>().launch {
        koin.get<ShareInbox>().drain(Path(directory))
    }
}
