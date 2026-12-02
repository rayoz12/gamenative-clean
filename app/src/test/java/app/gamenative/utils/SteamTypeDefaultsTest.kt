package app.gamenative.utils

import com.winlator.container.Container
import com.winlator.container.ContainerData
import com.winlator.core.DefaultVersion
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// New containers should launch the headed Steam client by default. Headless stays selectable in
// the container dialog, so these only pin the defaults, not the available choices.
@RunWith(RobolectricTestRunner::class)
class SteamTypeDefaultsTest {

    @Test
    fun defaultVersionUsesHeadedSteam() {
        assertEquals(Container.STEAM_TYPE_NORMAL, DefaultVersion.STEAM_TYPE)
    }

    @Test
    fun newContainerUsesHeadedSteam() {
        assertEquals(Container.STEAM_TYPE_NORMAL, Container("test-container").steamType)
    }

    @Test
    fun newContainerDataUsesHeadedSteam() {
        assertEquals(Container.STEAM_TYPE_NORMAL, ContainerData().steamType)
    }
}
