package com.powerpos.mobile.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.powerpos.mobile.PowerPosApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = PowerPosApp::class)
class KitchenPrinterRepositoryTest {
    private fun repository(): PosRepository {
        val app = ApplicationProvider.getApplicationContext<PowerPosApp>()
        val context: Context = app
        app.deleteDatabase(PosRepository.DB_NAME)
        val repo = PosRepository(context)
        repo.initialize()
        return repo
    }

    @Test
    fun kitchenPrinterSettingsStartDisabledAndPersistNormally() {
        val repo = repository()
        val original = repo.getShop()
        assertNotNull(original)
        assertFalse(original!!.kitchenPrinterEnabled)
        assertEquals("", original.kitchenPrinterHosts)
        assertEquals(9100, original.kitchenPrinterPort)
        assertEquals("Kitchen", original.kitchenPrinterLabel)
        assertEquals(20, original.kitchenPrinterCodePage)

        val saved = repo.saveShop(
            original.copy(
                kitchenPrinterEnabled = true,
                kitchenPrinterHosts = " 192.168.1.50 ; 192.168.1.50, kitchen.local ; ",
                kitchenPrinterPort = 9101,
                kitchenPrinterLabel = " Grill ",
                kitchenPrinterCodePage = 23,
            ),
        )
        assertTrue(saved.kitchenPrinterEnabled)
        assertEquals("192.168.1.50, 192.168.1.50, kitchen.local", saved.kitchenPrinterHosts)
        assertEquals(9101, saved.kitchenPrinterPort)
        assertEquals("Grill", saved.kitchenPrinterLabel)
        assertEquals(23, saved.kitchenPrinterCodePage)

        val reloaded = PosRepository(ApplicationProvider.getApplicationContext()).getShop()!!
        assertTrue(reloaded.kitchenPrinterEnabled)
        assertEquals("192.168.1.50, 192.168.1.50, kitchen.local", reloaded.kitchenPrinterHosts)
        assertEquals(9101, reloaded.kitchenPrinterPort)
        assertEquals("Grill", reloaded.kitchenPrinterLabel)
        assertEquals(23, reloaded.kitchenPrinterCodePage)

        val defaulted = repo.saveShop(saved.copy(kitchenPrinterLabel = "   "))
        assertEquals("Kitchen", defaulted.kitchenPrinterLabel)
    }

    @Test
    fun invalidKitchenPrinterSettingsAreRejected() {
        val repo = repository()
        val shop = repo.getShop()!!
        fun rejected(update: com.powerpos.mobile.domain.Shop) {
            assertThrows(IllegalArgumentException::class.java) { repo.saveShop(update) }
        }

        rejected(shop.copy(kitchenPrinterEnabled = true, kitchenPrinterHosts = ""))
        rejected(shop.copy(kitchenPrinterHosts = "http://192.168.1.50"))
        rejected(shop.copy(kitchenPrinterHosts = "192.168.1.50:9100"))
        rejected(shop.copy(kitchenPrinterHosts = "192.168.1.50 9100"))
        rejected(shop.copy(kitchenPrinterHosts = "kitchen/printer"))
        rejected(shop.copy(kitchenPrinterPort = 0))
        rejected(shop.copy(kitchenPrinterPort = 65536))
        rejected(shop.copy(kitchenPrinterCodePage = -1))
        rejected(shop.copy(kitchenPrinterCodePage = 256))
        rejected(shop.copy(kitchenPrinterLabel = "x".repeat(33)))

        val disabled = repo.saveShop(shop.copy(kitchenPrinterEnabled = false, kitchenPrinterHosts = ""))
        assertFalse(disabled.kitchenPrinterEnabled)
    }
}
