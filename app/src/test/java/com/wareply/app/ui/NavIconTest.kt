// A tab shows a filled icon while it is the current one and an outlined icon otherwise.
package com.wareply.app.ui

import com.wareply.app.ui.components.icon
import com.wareply.app.ui.editor.icon
import com.wareply.app.ui.home.icon
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test

class NavIconTest {
    private val tabs = listOf(Page.HOME, Page.STATS, Page.SETTINGS)

    @Test fun `a tab has a different icon when selected`() {
        tabs.forEach { assertNotSame(it.name, navIcon(it, true), navIcon(it, false)) }
    }

    @Test fun `the same state always gives the same icon`() {
        tabs.forEach {
            assertSame(it.name, navIcon(it, true), navIcon(it, true))
            assertSame(it.name, navIcon(it, false), navIcon(it, false))
        }
    }

    @Test fun `tabs do not share an icon`() {
        listOf(true, false).forEach { selected ->
            assertNotSame(navIcon(Page.HOME, selected), navIcon(Page.STATS, selected))
            assertNotSame(navIcon(Page.STATS, selected), navIcon(Page.SETTINGS, selected))
        }
    }
}
