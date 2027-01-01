package com.powerpos.mobile.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.powerpos.mobile.PowerPosApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = PowerPosApp::class)
class SelfOrderLinkRepositoryTest {
    private fun repository(): PosRepository {
        val app = ApplicationProvider.getApplicationContext<PowerPosApp>()
        val context: Context = app
        app.deleteDatabase(PosRepository.DB_NAME)
        val repo = PosRepository(context)
        repo.initialize()
        return repo
    }

    @Test
    fun selfOrderUrlStartsBlankPersistsTrimmedAndCanBeCleared() {
        val repo = repository()
        val original = repo.getShop()!!
        assertEquals("", original.selfOrderUrl)
        assertFalse(original.selfOrderEnabled)

        val link = "https://shop.example/PowerPOS/self-order.php?t=test-token"
        val saved = repo.saveShop(original.copy(selfOrderUrl = "  $link  "))
        assertEquals(link, saved.selfOrderUrl)

        val reopened = PosRepository(ApplicationProvider.getApplicationContext()).getShop()!!
        assertEquals(link, reopened.selfOrderUrl)

        val cleared = repo.saveShop(saved.copy(selfOrderUrl = "   "))
        assertEquals("", cleared.selfOrderUrl)
    }

    @Test
    fun invalidSelfOrderLinksAreRejectedWithoutChangingTheSavedShop() {
        val repo = repository()
        val original = repo.getShop()!!
        val saved = repo.saveShop(original.copy(selfOrderUrl = "https://shop.example/order?t=one"))

        for (invalid in listOf(
            "shop.example/order",
            "ftp://shop.example/order",
            "http://localhost:8090/order",
        )) {
            assertThrows(IllegalArgumentException::class.java) {
                repo.saveShop(saved.copy(selfOrderUrl = invalid))
            }
        }
        assertEquals("https://shop.example/order?t=one", repo.getShop()!!.selfOrderUrl)
    }

    @Test
    fun selfOrderSwitchStartsOffPersistsAndRequiresAUrlToEnable() {
        val repo = repository()
        val original = repo.getShop()!!
        assertFalse(original.selfOrderEnabled)

        val link = "https://shop.example/PowerPOS/self-order.php?t=switch-token"
        assertThrows(IllegalArgumentException::class.java) {
            repo.saveShop(original.copy(selfOrderEnabled = true))
        }
        assertFalse(repo.getShop()!!.selfOrderEnabled)
        assertEquals("", repo.getShop()!!.selfOrderUrl)

        assertThrows(IllegalArgumentException::class.java) {
            repo.saveShop(original.copy(selfOrderEnabled = true, selfOrderUrl = "   "))
        }
        assertFalse(repo.getShop()!!.selfOrderEnabled)

        val enabled = repo.saveShop(original.copy(selfOrderEnabled = true, selfOrderUrl = link))
        assertTrue(enabled.selfOrderEnabled)
        assertEquals(link, enabled.selfOrderUrl)

        val reopened = PosRepository(ApplicationProvider.getApplicationContext()).getShop()!!
        assertTrue(reopened.selfOrderEnabled)
        assertEquals(link, reopened.selfOrderUrl)

        assertThrows(IllegalArgumentException::class.java) {
            repo.saveShop(enabled.copy(selfOrderUrl = "   "))
        }
        assertTrue(repo.getShop()!!.selfOrderEnabled)
        assertEquals(link, repo.getShop()!!.selfOrderUrl)

        val disabled = repo.saveShop(enabled.copy(selfOrderEnabled = false))
        assertFalse(disabled.selfOrderEnabled)
        assertEquals(link, disabled.selfOrderUrl)
        assertFalse(PosRepository(ApplicationProvider.getApplicationContext()).getShop()!!.selfOrderEnabled)
    }
}
