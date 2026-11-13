package app.journeys

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StorageRecoveryTest {
    @Test
    fun recoversPreviousHistoryWhenOnlyLegacyBackupExists() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = Store(context)
        val history = Data(trips = listOf(Trip(title = "Mysuru", kind = TripKind.WISHLIST)))
        val backup = File(context.filesDir, "journeys.json.bak")
        backup.writeText(store.encode(history))

        assertEquals(history, store.read())
        assertEquals(history, Store(context).read())
    }
}
