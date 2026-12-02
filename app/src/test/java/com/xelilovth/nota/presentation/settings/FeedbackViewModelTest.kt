package com.xelilovth.nota.presentation.settings

import com.xelilovth.nota.domain.repository.FeedbackCategory
import com.xelilovth.nota.domain.repository.FeedbackRepository
import com.xelilovth.nota.domain.repository.FeedbackResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
class FeedbackViewModelTest {
    private class FakeFeedbackRepository(var result: FeedbackResult) : FeedbackRepository {
        val sent = mutableListOf<Triple<FeedbackCategory, String, String>>()
        override suspend fun send(category: FeedbackCategory, message: String, contact: String): FeedbackResult {
            sent += Triple(category, message, contact)
            return result
        }
    }

    @Test
    fun tooShortMessageCannotBeSent() {
        val repo = FakeFeedbackRepository(FeedbackResult.SENT)
        val viewModel = FeedbackViewModel(repo)

        viewModel.setMessage("  a ")
        assertFalse(viewModel.state.value.canSend)
        viewModel.send()
        ShadowLooper.idleMainLooper()

        assertTrue(repo.sent.isEmpty())
    }

    @Test
    fun successfulSendResetsTheForm() {
        val repo = FakeFeedbackRepository(FeedbackResult.SENT)
        val viewModel = FeedbackViewModel(repo)

        viewModel.setCategory(FeedbackCategory.BUG)
        viewModel.setMessage("Widget freezes")
        viewModel.setContact("@me")
        viewModel.send()
        ShadowLooper.idleMainLooper()

        assertEquals(listOf(Triple(FeedbackCategory.BUG, "Widget freezes", "@me")), repo.sent)
        assertEquals(FeedbackResult.SENT, viewModel.state.value.result)
        assertEquals("", viewModel.state.value.message)

        viewModel.acknowledgeSent()
        assertNull(viewModel.state.value.result)
    }

    @Test
    fun failureKeepsTheTextAndShowsTheResultUntilEdited() {
        val repo = FakeFeedbackRepository(FeedbackResult.RATE_LIMITED)
        val viewModel = FeedbackViewModel(repo)

        viewModel.setMessage("Please add folders")
        viewModel.send()
        ShadowLooper.idleMainLooper()

        assertEquals(FeedbackResult.RATE_LIMITED, viewModel.state.value.result)
        assertEquals("Please add folders", viewModel.state.value.message)
        assertFalse(viewModel.state.value.isSending)

        viewModel.setMessage("Please add folders!")
        assertNull(viewModel.state.value.result)
    }
}
