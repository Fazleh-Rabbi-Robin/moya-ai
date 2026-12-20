package com.robin.moya.features.home

import androidx.lifecycle.ViewModel
import com.robin.moya.domain.models.VoiceState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class HomeViewModel : ViewModel() {
    private val _state = MutableStateFlow(VoiceState.Idle)
    val state: StateFlow<VoiceState> = _state.asStateFlow()

    /** Phase 1 preview only: each tap shows the next interaction state. Real voice comes in Phase 2. */
    fun onMicTapped() {
        val all = VoiceState.entries
        _state.value = all[(_state.value.ordinal + 1) % all.size]
    }
}
