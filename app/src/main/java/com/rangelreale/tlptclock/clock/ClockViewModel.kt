package com.rangelreale.tlptclock.clock

import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch

const val THINK_STEP_SECONDS = 15
const val MIN_THINK_SECONDS = 15
const val MAX_THINK_SECONDS = 300
const val DEFAULT_THINK_SECONDS = 30

/** What the screen shows. It changes at most once per second while the clock runs. */
data class ClockUiState(
    val level: Int,
    val lengthMinutes: Int,
    val secondsLeft: Long,
    val isRunning: Boolean,
    val isAtLevelStart: Boolean,
    val blindsUp: Boolean,
    val isAlarmRinging: Boolean = false,
    /** The length the think timer starts with. */
    val thinkSeconds: Int = DEFAULT_THINK_SECONDS,
    /** The think timer's countdown, or null when it is not shown. It stays at 0 until stopped. */
    val thinkSecondsLeft: Long? = null,
    /** The screen stays on even with no countdown running. Off whenever the app starts. */
    val keepScreenOn: Boolean = false,
) {
    /** The think timer still counts down. */
    val isThinking: Boolean get() = (thinkSecondsLeft ?: 0) > 0

    /** The level length can change, and the level or game can restart, only while paused. */
    val canEdit: Boolean get() = !isRunning && !isAlarmRinging
}

/** The commands the screen can give. */
interface ClockActions {
    fun startOrPause()
    fun stopAlarm()
    fun resetLevel()
    fun nextLevel()
    fun previousLevel()
    fun newGame()
    fun setLengthMinutes(minutes: Int)

    /** Changes the think timer's length by [deltaSeconds], within its limits. */
    fun changeThinkSeconds(deltaSeconds: Int)

    /** Starts the think timer, which runs apart from the level clock. */
    fun startThink()

    /** Stops the think timer and hides it. */
    fun stopThink()

    /** Turns keeping the screen on with no countdown running on or off. */
    fun toggleKeepScreenOn()
}

class ClockViewModel(
    private val controller: ClockController,
    private val now: () -> Long,
) : ViewModel(), ClockActions {

    private var thinkSeconds = DEFAULT_THINK_SECONDS
    private var thinkEndsAtMs: Long? = null
    private var keepScreenOn = false

    private val _ui = MutableStateFlow(currentUi())
    val ui: StateFlow<ClockUiState> = _ui.asStateFlow()

    init {
        // The alarm service and receiver can change the clock while the screen shows it.
        viewModelScope.launch {
            combine(controller.state, controller.ringing) { _, _ -> }.collect { publish() }
        }
    }

    /**
     * Keeps the screen current while the caller stays active. It only loops while the clock runs,
     * shows "Blinds up" or the think timer counts down.
     */
    suspend fun runTicker() {
        tick()
        ui.distinctUntilChangedBy { it.needsTicks }.collectLatest { state ->
            while (state.needsTicks) {
                tick()
                delay(TICK_MS)
            }
        }
    }

    fun tick() {
        controller.tick()
        publish()
    }

    /** Updates the alarm and notification, for example after the user allows notifications. */
    fun refreshBackground() = controller.refresh()

    override fun startOrPause() = command { state, t ->
        if (state.isRunning) state.pause(t) else state.start(t)
    }

    override fun stopAlarm() {
        controller.stopAlarm()
        publish()
    }

    override fun resetLevel() = editCommand { state, t -> state.resetLevel(t) }
    override fun nextLevel() = command { state, t -> state.nextLevel(t) }
    override fun previousLevel() = command { state, t -> state.previousLevel(t) }
    override fun newGame() = editCommand { state, _ -> state.newGame() }

    override fun setLengthMinutes(minutes: Int) = editCommand { state, t ->
        val allowed = minutes.coerceIn(MIN_LENGTH_MINUTES, MAX_LENGTH_MINUTES)
        state.withLevelLength(allowed * MS_PER_MINUTE, t)
    }

    override fun changeThinkSeconds(deltaSeconds: Int) {
        thinkSeconds = (thinkSeconds + deltaSeconds).coerceIn(MIN_THINK_SECONDS, MAX_THINK_SECONDS)
        publish()
    }

    override fun startThink() {
        thinkEndsAtMs = now() + thinkSeconds * MS_PER_SECOND
        publish()
    }

    override fun stopThink() {
        thinkEndsAtMs = null
        publish()
    }

    override fun toggleKeepScreenOn() {
        keepScreenOn = !keepScreenOn
        publish()
    }

    /** Ignores the change unless the clock is paused, in case a tap arrives as the clock starts. */
    private fun editCommand(change: (ClockState, Long) -> ClockState) {
        if (currentUi().canEdit) command(change)
    }

    private fun command(change: (ClockState, Long) -> ClockState) {
        controller.update(change)
        publish()
    }

    private fun publish() {
        _ui.value = currentUi()
    }

    private fun currentUi(): ClockUiState {
        val t = now()
        val clock = controller.state.value
        val ringing = controller.ringing.value
        val left = clock.remainingAt(t)
        val endedAt = controller.levelEndedAtMs
        return ClockUiState(
            level = clock.level,
            lengthMinutes = (clock.levelLengthMs / MS_PER_MINUTE).toInt(),
            secondsLeft = wholeSecondsLeft(left),
            isRunning = clock.isRunning,
            isAtLevelStart = !clock.isRunning && left == clock.levelLengthMs,
            blindsUp = ringing || clock.waitingForAlarm ||
                (endedAt != null && t - endedAt < BLINDS_UP_MS),
            isAlarmRinging = ringing,
            thinkSeconds = thinkSeconds,
            keepScreenOn = keepScreenOn,
            thinkSecondsLeft = thinkEndsAtMs?.let { wholeSecondsLeft((it - t).coerceAtLeast(0)) },
        )
    }

    private val ClockUiState.needsTicks: Boolean get() = isRunning || blindsUp || isThinking

    companion object {
        private const val TICK_MS = 100L
        private const val MS_PER_SECOND = 1_000L
        private const val BLINDS_UP_MS = 10_000L

        fun factory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ClockViewModel(ClockController.get(context), SystemClock::elapsedRealtime)
            }
        }
    }
}
