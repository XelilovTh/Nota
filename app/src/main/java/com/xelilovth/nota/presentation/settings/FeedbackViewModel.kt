package com.xelilovth.nota.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xelilovth.nota.domain.repository.FeedbackCategory
import com.xelilovth.nota.domain.repository.FeedbackRepository
import com.xelilovth.nota.domain.repository.FeedbackResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FeedbackUiState(
    val category: FeedbackCategory = FeedbackCategory.IDEA,
    val message: String = "",
    val contact: String = "",
    val isSending: Boolean = false,
    /** Result of the last send, or null before sending / after editing. */
    val result: FeedbackResult? = null,
) {
    val canSend: Boolean get() = !isSending && message.trim().length >= MIN_MESSAGE_LENGTH

    companion object {
        const val MIN_MESSAGE_LENGTH = 3
    }
}

@HiltViewModel
class FeedbackViewModel @Inject constructor(
    private val feedbackRepository: FeedbackRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(FeedbackUiState())
    val state: StateFlow<FeedbackUiState> = _state.asStateFlow()

    fun setCategory(category: FeedbackCategory) {
        _state.value = _state.value.copy(category = category, result = null)
    }

    fun setMessage(message: String) {
        _state.value = _state.value.copy(message = message.take(MAX_MESSAGE_LENGTH), result = null)
    }

    fun setContact(contact: String) {
        _state.value = _state.value.copy(contact = contact.take(MAX_CONTACT_LENGTH), result = null)
    }

    fun send() {
        val current = _state.value
        if (!current.canSend) return
        _state.value = current.copy(isSending = true, result = null)
        viewModelScope.launch {
            val result = feedbackRepository.send(current.category, current.message, current.contact)
            _state.value = if (result == FeedbackResult.SENT) {
                FeedbackUiState(result = FeedbackResult.SENT)
            } else {
                _state.value.copy(isSending = false, result = result)
            }
        }
    }

    /** Clears a shown "sent" result so the next opening starts fresh. */
    fun acknowledgeSent() {
        if (_state.value.result == FeedbackResult.SENT) _state.value = FeedbackUiState()
    }

    private companion object {
        const val MAX_MESSAGE_LENGTH = 2000
        const val MAX_CONTACT_LENGTH = 120
    }
}
