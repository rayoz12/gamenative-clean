package app.gamenative.ui.screen.library.appscreen

import app.gamenative.ui.enums.AppOptionMenuType
import org.junit.Assert.assertFalse
import org.junit.Test

class BaseAppScreenMenuTest {

    @Test
    fun `game options no longer offer an AI debug run`() {
        assertFalse(AppOptionMenuType.entries.any { it.name == "AiDebugRun" })
    }
}
