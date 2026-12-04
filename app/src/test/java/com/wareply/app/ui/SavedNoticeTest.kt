package com.wareply.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class SavedNoticeTest {
    @Test fun `saving with automation on is a plain save`() {
        assertEquals(Notice.SAVED, savedNotice(true))
    }

    @Test fun `saving with automation off points at the switch`() {
        assertEquals(Notice.SAVED_OFF, savedNotice(false))
    }
}
