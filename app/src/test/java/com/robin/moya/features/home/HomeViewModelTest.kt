package com.robin.moya.features.home

import com.robin.moya.domain.models.VoiceState
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeViewModelTest {

    @Test
    fun startsIdle() {
        assertEquals(VoiceState.Idle, HomeViewModel().state.value)
    }

    @Test
    fun tapMovesToNextState() {
        val vm = HomeViewModel()
        vm.onMicTapped()
        assertEquals(VoiceState.Listening, vm.state.value)
    }

    @Test
    fun tapsWrapAroundToIdle() {
        val vm = HomeViewModel()
        repeat(VoiceState.entries.size) { vm.onMicTapped() }
        assertEquals(VoiceState.Idle, vm.state.value)
    }
}
