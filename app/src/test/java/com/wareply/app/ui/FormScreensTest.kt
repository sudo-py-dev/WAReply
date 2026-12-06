package com.wareply.app.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FormScreensTest {
    private fun source(name: String) = File("src/main/java/com/wareply/app/ui/$name").readText()

    @Test fun `only Home can draw the doodle pattern`() {
        val users = File("src/main/java/com/wareply/app/ui").listFiles().orEmpty()
            .filter { it.extension == "kt" && it.name != "DoodleBackground.kt" && it.readText().contains("DoodleBackground(") }
            .map { it.name }
        assertTrue(users.toString(), users == listOf("HomeScreen.kt"))
    }

    @Test fun `condition pages have no Done button, back is the only exit`() {
        val page = source("ConditionScreens.kt").substringAfter("fun ConditionPage(").substringBefore("@Composable")
        assertFalse(page.contains("R.string.done"))
        assertFalse(page.contains("Button("))
    }

    @Test fun `the who page opens with its summary, then the chat type choice`() {
        val who = source("ConditionScreens.kt").substringAfter("fun WhoScreen(").substringBefore("internal fun RecipientOptions")
        assertTrue(who.indexOf("whoSummary(rule)") in 0 until who.indexOf("RecipientOptions("))
        val options = source("ConditionScreens.kt").substringAfter("internal fun RecipientOptions(").substringBefore("ChatList(")
        assertTrue(options.trimStart().lines().drop(1).first().contains("SectionCard(stringResource(R.string.chat_type))"))
        assertTrue(options.contains("ChatScope.DIRECT to stringResource(R.string.who_individuals)"))
        assertTrue(options.contains("ChatScope.GROUPS to stringResource(R.string.who_groups)"))
        assertTrue(options.contains("ChatScope.ALL to stringResource(R.string.who_both_short)"))
    }
}
