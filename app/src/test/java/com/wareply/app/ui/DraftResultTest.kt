// The AI's rules open on their own page and closing it drops them unsaved, keeping the description.
package com.wareply.app.ui

import com.wareply.app.rules.Rule
import com.wareply.app.ui.components.description
import com.wareply.app.web.AiDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DraftResultTest {
    private val request = DraftRequest("Answer after hours")
    private val describing = UiState(screens = listOf(Page.DRAFT), draftCall = DraftCall.Running, draftRequest = request)

    @Test
    fun readyRulesOpenTheResultsPage() {
        val rules = listOf(Rule(id = "a"))
        val state = withDraftOutcome(describing, AiDraft.Outcome.Ready(rules))
        assertEquals(listOf(Page.DRAFT, Page.DRAFT_RESULT), state.screens)
        assertEquals(rules, state.pendingDraft)
        assertEquals(DraftCall.Idle, state.draftCall)
    }

    @Test
    fun failureStaysOnTheDescribePage() {
        val state = withDraftOutcome(describing, AiDraft.Outcome.Failed(AiDraft.Failure.OFFLINE))
        assertEquals(listOf(Page.DRAFT), state.screens)
        assertNull(state.pendingDraft)
        assertEquals(DraftCall.Failed(AiDraft.Failure.OFFLINE), state.draftCall)
    }

    @Test
    fun questionKeepsTheConversationOpenAndClearsTheAnswerBox() {
        val question = "What should the reply say?"
        val state = withDraftOutcome(describing, AiDraft.Outcome.Question(question))
        assertEquals(listOf(Page.DRAFT), state.screens)
        assertNull(state.pendingDraft)
        assertEquals(DraftCall.Idle, state.draftCall)
        assertEquals("", state.draftRequest.description)
        assertEquals(listOf(AiDraft.Exchange(request.description, question)), state.draftRequest.history)
    }

    @Test
    fun answerAfterLeavingIsDropped() {
        val left = describing.copy(screens = emptyList())
        val state = withDraftOutcome(left, AiDraft.Outcome.Ready(listOf(Rule(id = "a"))))
        assertEquals(emptyList<Page>(), state.screens)
        assertNull(state.pendingDraft)
        assertEquals(DraftCall.Idle, state.draftCall)
    }

    @Test
    fun closingResultsDropsRulesAndKeepsDescription() {
        val open = withDraftOutcome(describing, AiDraft.Outcome.Ready(listOf(Rule(id = "a"))))
        val closed = withoutDraftResult(open.copy(draftCall = DraftCall.Failed(AiDraft.Failure.TOO_MANY)))
        assertEquals(listOf(Page.DRAFT), closed.screens)
        assertNull(closed.pendingDraft)
        assertEquals(DraftCall.Idle, closed.draftCall)
        assertEquals(request, closed.draftRequest)
    }
}
