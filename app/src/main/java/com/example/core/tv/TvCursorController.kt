package com.example.core.tv

import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sign

enum class TvMouseAction {
    MOVE,
    LEFT_DOWN,
    LEFT_UP,
    RIGHT_CLICK,
    SCROLL_UP,
    SCROLL_DOWN,
    OPEN_TOOLBAR,
}

data class TvCursorState(
    val x: Float = 0.5f,          // Coordenada normalizada 0..1 (independiente de resolución TV/móvil)
    val y: Float = 0.5f,          // Coordenada normalizada 0..1
    val isVisible: Boolean = true,
    val isDragging: Boolean = false,
    val isDpadMouseEnabled: Boolean = true,
    val speedMultiplier: Float = 1.0f,
    val lastActionLabel: String = "Listo",
    val overscanSafeMargin: Float = 0.03f, // Margen seguro contra overscan (3%)
    val connectedPeripheralLabel: String = "Control remoto D-Pad",
)

/**
 * Controlador de cursor virtual para Android TV / Google TV / Fire TV:
 *  - Flechas D-Pad con aceleración suave progresiva (precisión pixel a pixel y cruce rápido de 4K).
 *  - Botón OK corto = clic izquierdo; OK mantenido = arrastrar/seleccionar (drag & drop).
 *  - Botón Menú o doble pulsación Atrás = clic derecho / abrir barra flotante.
 *  - Gamepads: stick izquierdo mueve el cursor, stick derecho hace scroll, A = clic izq., B = clic der.
 *  - Ratones USB/Bluetooth físicos: captura directa y precisa del movimiento/rueda.
 */
class TvCursorController(
    private val scope: CoroutineScope,
    private val onAction: (action: TvMouseAction, normX: Float, normY: Float) -> Unit,
) {
    private val _state = MutableStateFlow(TvCursorState())
    val state: StateFlow<TvCursorState> = _state.asStateFlow()

    private val activeDirections = mutableSetOf<Int>()
    private var dpadLoopJob: Job? = null
    private var holdStartMs = 0L
    private var okDownAtMs = 0L
    private var dragActivated = false
    private var okHoldJob: Job? = null
    private var lastBackPressMs = 0L

    fun setDpadMouseEnabled(enabled: Boolean) {
        _state.update { it.copy(isDpadMouseEnabled = enabled, isVisible = enabled) }
        if (!enabled) stopDpadLoop()
    }

    fun setSpeedMultiplier(multiplier: Float) {
        _state.update { it.copy(speedMultiplier = multiplier.coerceIn(0.4f, 2.5f)) }
    }

    fun moveNormalizedTo(normX: Float, normY: Float, sourceLabel: String = "Táctil") {
        val margin = _state.value.overscanSafeMargin
        val clampedX = normX.coerceIn(margin, 1f - margin)
        val clampedY = normY.coerceIn(margin, 1f - margin)
        _state.update {
            it.copy(
                x = clampedX,
                y = clampedY,
                isVisible = true,
                connectedPeripheralLabel = sourceLabel,
            )
        }
        onAction(TvMouseAction.MOVE, clampedX, clampedY)
    }

    fun moveByDelta(deltaNormX: Float, deltaNormY: Float, sourceLabel: String = "Touchpad") {
        val current = _state.value
        moveNormalizedTo(current.x + deltaNormX, current.y + deltaNormY, sourceLabel)
    }

    fun performLeftClick() {
        val s = _state.value
        _state.update { it.copy(lastActionLabel = "Clic izquierdo") }
        onAction(TvMouseAction.LEFT_DOWN, s.x, s.y)
        onAction(TvMouseAction.LEFT_UP, s.x, s.y)
    }

    fun performRightClick() {
        val s = _state.value
        _state.update { it.copy(lastActionLabel = "Clic derecho") }
        onAction(TvMouseAction.RIGHT_CLICK, s.x, s.y)
    }

    fun performScroll(down: Boolean) {
        val s = _state.value
        _state.update { it.copy(lastActionLabel = if (down) "Scroll abajo" else "Scroll arriba") }
        onAction(if (down) TvMouseAction.SCROLL_DOWN else TvMouseAction.SCROLL_UP, s.x, s.y)
    }

    /**
     * Procesa eventos KeyEvent del control remoto de TV o Gamepad.
     * Devuelve true si el evento fue consumido por el modo mouse virtual.
     */
    fun handleKeyEvent(event: KeyEvent): Boolean {
        val s = _state.value
        if (!s.isDpadMouseEnabled) return false

        val code = event.keyCode
        val isDown = event.action == KeyEvent.ACTION_DOWN
        val isUp = event.action == KeyEvent.ACTION_UP

        // Dirección D-Pad
        if (code in DPAD_DIRECTIONS) {
            if (isDown) {
                if (activeDirections.isEmpty()) holdStartMs = SystemClock.uptimeMillis()
                activeDirections.add(code)
                ensureDpadLoopRunning()
            } else if (isUp) {
                activeDirections.remove(code)
                if (activeDirections.isEmpty()) stopDpadLoop()
            }
            return true
        }

        // Botón OK / Enter / Gamepad A: clic izquierdo corto o arrastrar mantenido
        if (code == KeyEvent.KEYCODE_DPAD_CENTER ||
            code == KeyEvent.KEYCODE_ENTER ||
            code == KeyEvent.KEYCODE_BUTTON_A
        ) {
            if (isDown && event.repeatCount == 0) {
                okDownAtMs = SystemClock.uptimeMillis()
                dragActivated = false
                okHoldJob?.cancel()
                okHoldJob = scope.launch {
                    delay(DRAG_HOLD_THRESHOLD_MS)
                    dragActivated = true
                    _state.update { it.copy(isDragging = true, lastActionLabel = "Arrastrando...") }
                    onAction(TvMouseAction.LEFT_DOWN, _state.value.x, _state.value.y)
                }
            } else if (isUp) {
                okHoldJob?.cancel()
                val cur = _state.value
                if (dragActivated) {
                    _state.update { it.copy(isDragging = false, lastActionLabel = "Soltar arrastre") }
                    onAction(TvMouseAction.LEFT_UP, cur.x, cur.y)
                } else {
                    performLeftClick()
                }
                dragActivated = false
            }
            return true
        }

        // Botón Menú o Gamepad B: clic derecho y/o abrir barra flotante
        if (code == KeyEvent.KEYCODE_MENU || code == KeyEvent.KEYCODE_BUTTON_B) {
            if (isDown && event.repeatCount == 0) {
                performRightClick()
                onAction(TvMouseAction.OPEN_TOOLBAR, s.x, s.y)
            }
            return true
        }

        // Doble pulsación Atrás: clic derecho / barra flotante sin cerrar la sesión accidentalmente
        if (code == KeyEvent.KEYCODE_BACK && isDown && event.repeatCount == 0) {
            val now = SystemClock.uptimeMillis()
            return if (now - lastBackPressMs <= DOUBLE_BACK_WINDOW_MS) {
                lastBackPressMs = 0L
                _state.update { it.copy(lastActionLabel = "Doble Atrás -> Menú/Clic derecho") }
                onAction(TvMouseAction.OPEN_TOOLBAR, s.x, s.y)
                true
            } else {
                lastBackPressMs = now
                false
            }
        }

        // Botón Start/Select de Gamepad -> Barra flotante
        if (code == KeyEvent.KEYCODE_BUTTON_START || code == KeyEvent.KEYCODE_BUTTON_Y) {
            if (isDown && event.repeatCount == 0) {
                onAction(TvMouseAction.OPEN_TOOLBAR, s.x, s.y)
            }
            return true
        }

        return false
    }

    /**
     * Procesa ratones físicos USB/Bluetooth y joysticks analógicos de Gamepad.
     */
    fun handleGenericMotionEvent(event: MotionEvent, viewportWidth: Int, viewportHeight: Int): Boolean {
        val source = event.source
        return when {
            (source and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE -> {
                if (event.action == MotionEvent.ACTION_SCROLL) {
                    val vScroll = event.getAxisValue(MotionEvent.AXIS_VSCROLL)
                    if (vScroll != 0f) performScroll(down = vScroll < 0f)
                    true
                } else if (viewportWidth > 0 && viewportHeight > 0) {
                    moveNormalizedTo(
                        normX = event.x / viewportWidth.toFloat(),
                        normY = event.y / viewportHeight.toFloat(),
                        sourceLabel = "Mouse USB/BT",
                    )
                    true
                } else false
            }
            (source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK -> {
                val lx = applyDeadzone(event.getAxisValue(MotionEvent.AXIS_X))
                val ly = applyDeadzone(event.getAxisValue(MotionEvent.AXIS_Y))
                val ry = applyDeadzone(event.getAxisValue(MotionEvent.AXIS_RZ))
                if (lx != 0f || ly != 0f) {
                    val speed = 0.018f * _state.value.speedMultiplier
                    moveByDelta(lx * speed, ly * speed, "Gamepad")
                }
                if (abs(ry) > 0.35f) {
                    performScroll(down = ry > 0f)
                }
                true
            }
            else -> false
        }
    }

    fun release() {
        stopDpadLoop()
        okHoldJob?.cancel()
    }

    private fun ensureDpadLoopRunning() {
        if (dpadLoopJob?.isActive == true) return
        dpadLoopJob = scope.launch {
            while (isActive && activeDirections.isNotEmpty()) {
                var dx = 0f
                var dy = 0f
                if (KeyEvent.KEYCODE_DPAD_LEFT in activeDirections) dx -= 1f
                if (KeyEvent.KEYCODE_DPAD_RIGHT in activeDirections) dx += 1f
                if (KeyEvent.KEYCODE_DPAD_UP in activeDirections) dy -= 1f
                if (KeyEvent.KEYCODE_DPAD_DOWN in activeDirections) dy += 1f

                if (dx != 0f || dy != 0f) {
                    val len = hypot(dx, dy)
                    dx /= len
                    dy /= len

                    // Curva de aceleración progresiva: arranque preciso -> crucero fluido en TV 4K
                    val heldSeconds = ((SystemClock.uptimeMillis() - holdStartMs) / 1000f).coerceAtLeast(0f)
                    val accel = (BASE_SPEED_NORM + heldSeconds * ACCEL_PER_SEC).coerceAtMost(MAX_SPEED_NORM)
                    val step = accel * _state.value.speedMultiplier

                    val cur = _state.value
                    val margin = cur.overscanSafeMargin
                    val nextX = (cur.x + dx * step).coerceIn(margin, 1f - margin)
                    val nextY = (cur.y + dy * step).coerceIn(margin, 1f - margin)
                    _state.update {
                        it.copy(
                            x = nextX,
                            y = nextY,
                            isVisible = true,
                            connectedPeripheralLabel = "Control remoto D-Pad",
                        )
                    }
                    onAction(TvMouseAction.MOVE, nextX, nextY)
                }
                delay(TICK_MS)
            }
        }
    }

    private fun stopDpadLoop() {
        dpadLoopJob?.cancel()
        dpadLoopJob = null
    }

    private fun applyDeadzone(value: Float): Float {
        return if (abs(value) < JOYSTICK_DEADZONE) 0f else sign(value) * ((abs(value) - JOYSTICK_DEADZONE) / (1f - JOYSTICK_DEADZONE))
    }

    companion object {
        private val DPAD_DIRECTIONS = setOf(
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT,
        )
        private const val TICK_MS = 16L
        private const val BASE_SPEED_NORM = 0.0045f
        private const val ACCEL_PER_SEC = 0.022f
        private const val MAX_SPEED_NORM = 0.028f
        private const val DRAG_HOLD_THRESHOLD_MS = 450L
        private const val DOUBLE_BACK_WINDOW_MS = 500L
        private const val JOYSTICK_DEADZONE = 0.14f
    }
}
