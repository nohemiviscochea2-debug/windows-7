package com.example.core.gaming

import android.os.Build
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class GamingInputState(
    val isGamingModeEnabled: Boolean = false,
    val isPointerCaptured: Boolean = false,
    val captureSystemKeysEnabled: Boolean = true,
    val sensitivityMultiplier: Float = 1.0f,
    val heldKeysCount: Int = 0,
    val heldKeyLabels: String = "",
    val lastDeltaX: Float = 0f,
    val lastDeltaY: Float = 0f,
    val lastMouseButtonEvent: String = "",
    val hotkeyLabel: String = "Alt + Shift + M",
    val statusNotice: String = "",
)

/**
 * Motor de entrada real para juegos en primera/tercera persona (como Minecraft) y
 * periféricos USB/Bluetooth Plug & Play en Android TV / Google TV / móvil.
 *
 * Características:
 *  - Captura real del puntero (View.requestPointerCapture() en Android 8+) para emitir
 *    deltas relativos puros (dx, dy) con giro de cámara 360° sin límites ni bordes.
 *  - Atajo Alt + Shift + M para alternar instantáneamente entre Modo Juego y Modo Escritorio.
 *  - Seguimiento exacto de teclas sostenidas (ACTION_DOWN / ACTION_UP) filtrando repeatCount > 0
 *    para movimiento fluido (W/A/S/D/Shift/Ctrl/Espacio/E/Q/1-9/F3) sin teclas pegadas.
 *  - Soporte completo para botones izquierdo, derecho, central, scroll y botones laterales
 *    del mouse (BUTTON_BACK / BUTTON_FORWARD).
 *  - Bloqueo opcional de teclas críticas del sistema (Esc, Tab, Alt, Meta/Win, F1-F12, Supr, Atrás).
 */
class GamingInputEngine(
    private val onRelativeMouseDelta: (dx: Float, dy: Float) -> Unit,
    private val onMouseButton: (buttonFlag: Int, pressed: Boolean) -> Unit,
    private val onMouseWheel: (vScroll: Float, hScroll: Float) -> Unit,
    private val onScancodeKey: (scancode: Int, extended: Boolean, pressed: Boolean) -> Unit,
    private val onRequestCaptureChanged: (requestCapture: Boolean) -> Unit = {},
) {
    private val _state = MutableStateFlow(GamingInputState())
    val state: StateFlow<GamingInputState> = _state.asStateFlow()

    // Scancodes físicos actualmente presionados (evita teclas pegadas o repeticiones falsas)
    private val heldScancodes = linkedMapOf<Int, Int>() // keyCode -> scancode
    private val heldLabels = linkedMapOf<Int, String>()
    private var previousButtonsState = 0
    private var attachedView: View? = null

    fun attachCaptureTarget(view: View?) {
        attachedView = view
    }

    fun configure(
        gamingModeEnabled: Boolean,
        captureSystemKeys: Boolean,
        sensitivityMultiplier: Float,
    ) {
        _state.update {
            it.copy(
                isGamingModeEnabled = gamingModeEnabled,
                captureSystemKeysEnabled = captureSystemKeys,
                sensitivityMultiplier = sensitivityMultiplier.coerceIn(0.3f, 3.0f),
            )
        }
        if (!gamingModeEnabled && _state.value.isPointerCaptured) {
            releasePointerCapture("Modo Gaming desactivado")
        }
    }

    fun togglePointerCapture() {
        if (!_state.value.isGamingModeEnabled) {
            _state.update { it.copy(statusNotice = "Activa Modo Gaming en Ajustes para capturar el mouse") }
            return
        }
        if (_state.value.isPointerCaptured) {
            releasePointerCapture("Mouse liberado · Modo escritorio")
        } else {
            requestPointerCapture()
        }
    }

    fun requestPointerCapture() {
        if (!_state.value.isGamingModeEnabled) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            attachedView?.requestPointerCapture()
        }
        _state.update {
            it.copy(
                isPointerCaptured = true,
                statusNotice = "Cámara 360° activa · Alt+Shift+M para liberar",
            )
        }
        onRequestCaptureChanged(true)
    }

    fun releasePointerCapture(reason: String = "Mouse liberado") {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            attachedView?.releasePointerCapture()
        }
        releaseAllHeldKeys()
        _state.update {
            it.copy(
                isPointerCaptured = false,
                statusNotice = reason,
            )
        }
        onRequestCaptureChanged(false)
    }

    fun onWindowPointerCaptureChanged(hasCapture: Boolean) {
        _state.update {
            it.copy(
                isPointerCaptured = hasCapture,
                statusNotice = if (hasCapture) "Cámara 360° activa · Alt+Shift+M para liberar" else "Modo escritorio",
            )
        }
        if (!hasCapture) {
            releaseAllHeldKeys()
        }
    }

    /**
     * Procesa eventos de mouse capturado (onCapturedPointerEvent) o relativo USB/BT.
     * Devuelve true cuando el evento fue consumido por el motor gaming.
     */
    fun handleCapturedPointerEvent(event: MotionEvent): Boolean {
        val cur = _state.value
        if (!cur.isGamingModeEnabled) return false

        val isMouseOrPointer = (event.source and InputDevice.SOURCE_MOUSE_RELATIVE) == InputDevice.SOURCE_MOUSE_RELATIVE ||
            (event.source and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE

        if (!isMouseOrPointer) return false

        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_HOVER_MOVE -> {
                val sens = cur.sensitivityMultiplier
                val dx = event.x * sens
                val dy = event.y * sens
                if (dx != 0f || dy != 0f) {
                    _state.update { it.copy(lastDeltaX = dx, lastDeltaY = dy) }
                    onRelativeMouseDelta(dx, dy)
                }
                dispatchButtonTransitions(event.buttonState)
                return true
            }
            MotionEvent.ACTION_BUTTON_PRESS,
            MotionEvent.ACTION_BUTTON_RELEASE,
            MotionEvent.ACTION_DOWN,
            MotionEvent.ACTION_UP,
            -> {
                dispatchButtonTransitions(event.buttonState)
                return true
            }
            MotionEvent.ACTION_SCROLL -> {
                val v = event.getAxisValue(MotionEvent.AXIS_VSCROLL)
                val h = event.getAxisValue(MotionEvent.AXIS_HSCROLL)
                if (v != 0f || h != 0f) {
                    onMouseWheel(v, h)
                }
                return true
            }
        }
        return false
    }

    /**
     * Procesa teclas físicas USB/Bluetooth durante sesión/juego.
     * - Intercepta Alt + Shift + M para capturar o liberar el mouse.
     * - Filtra auto-repeat (repeatCount > 0) para mantener movimiento fluido.
     * - Bloquea teclas críticas de Android TV cuando captureSystemKeysEnabled = true.
     */
    fun handleKeyEvent(event: KeyEvent): Boolean {
        val keyCode = event.keyCode
        val isDown = event.action == KeyEvent.ACTION_DOWN
        val isUp = event.action == KeyEvent.ACTION_UP

        // Atajo global configurable Alt + Shift + M (alternar captura 360°)
        if (isDown && event.repeatCount == 0 && keyCode == KeyEvent.KEYCODE_M &&
            event.isAltPressed && event.isShiftPressed
        ) {
            togglePointerCapture()
            return true
        }

        // Si el mouse está capturado y se presiona Escape junto con Ctrl (rescate extra)
        if (isDown && event.repeatCount == 0 && keyCode == KeyEvent.KEYCODE_ESCAPE && event.isCtrlPressed && _state.value.isPointerCaptured) {
            releasePointerCapture("Liberado con Ctrl+Esc")
            return true
        }

        // Comprobar si debe bloquearse del sistema (Android TV)
        val shouldCapture = _state.value.captureSystemKeysEnabled &&
            (keyCode in CRITICAL_SYSTEM_KEYS || keyCode in GAMING_ACTION_KEYS)
        if (!shouldCapture && !_state.value.isPointerCaptured) {
            return false
        }

        // Filtrar auto-repeat en teclado físico para evitar tirones en Minecraft
        if (isDown && event.repeatCount > 0) {
            return true
        }

        val scan = if (event.scanCode > 0) event.scanCode else fallbackScancodeFor(keyCode)
        val extended = keyCode in EXTENDED_SCANCODE_KEYS

        if (isDown) {
            heldScancodes[keyCode] = scan
            heldLabels[keyCode] = KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_")
            updateHeldState()
            onScancodeKey(scan, extended, true)
            return true
        }

        if (isUp) {
            val prevScan = heldScancodes.remove(keyCode) ?: scan
            heldLabels.remove(keyCode)
            updateHeldState()
            onScancodeKey(prevScan, extended, false)
            return true
        }

        return shouldCapture
    }

    /**
     * Libera de inmediato todas las teclas sostenidas (al salir de foco, pausa o desconexión).
     */
    fun releaseAllHeldKeys() {
        val snapshot = heldScancodes.entries.toList()
        heldScancodes.clear()
        heldLabels.clear()
        previousButtonsState = 0
        updateHeldState()
        snapshot.forEach { (keyCode, scan) ->
            onScancodeKey(scan, keyCode in EXTENDED_SCANCODE_KEYS, false)
        }
    }

    fun clearNotice() {
        _state.update { it.copy(statusNotice = "") }
    }

    private fun dispatchButtonTransitions(newButtonState: Int) {
        val changed = newButtonState xor previousButtonsState
        if (changed == 0) return

        val mapping = listOf(
            MotionEvent.BUTTON_PRIMARY to Pair(MOUSE_LEFT, "Clic izq."),
            MotionEvent.BUTTON_SECONDARY to Pair(MOUSE_RIGHT, "Clic der."),
            MotionEvent.BUTTON_TERTIARY to Pair(MOUSE_MIDDLE, "Clic central"),
            MotionEvent.BUTTON_BACK to Pair(MOUSE_SIDE_BACK, "Lateral atrás"),
            MotionEvent.BUTTON_FORWARD to Pair(MOUSE_SIDE_FORWARD, "Lateral adelante"),
        )

        mapping.forEach { (androidBtn, pair) ->
            if ((changed and androidBtn) != 0) {
                val pressed = (newButtonState and androidBtn) != 0
                onMouseButton(pair.first, pressed)
                if (pressed) {
                    _state.update { it.copy(lastMouseButtonEvent = pair.second) }
                }
            }
        }
        previousButtonsState = newButtonState
    }

    private fun updateHeldState() {
        _state.update {
            it.copy(
                heldKeysCount = heldScancodes.size,
                heldKeyLabels = heldLabels.values.take(6).joinToString(" + "),
            )
        }
    }

    private fun fallbackScancodeFor(keyCode: Int): Int = when (keyCode) {
        KeyEvent.KEYCODE_W -> 0x11
        KeyEvent.KEYCODE_A -> 0x1E
        KeyEvent.KEYCODE_S -> 0x1F
        KeyEvent.KEYCODE_D -> 0x20
        KeyEvent.KEYCODE_E -> 0x12
        KeyEvent.KEYCODE_Q -> 0x10
        KeyEvent.KEYCODE_SPACE -> 0x39
        KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> 0x2A
        KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> 0x1D
        KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_ALT_RIGHT -> 0x38
        KeyEvent.KEYCODE_ESCAPE -> 0x01
        KeyEvent.KEYCODE_TAB -> 0x0F
        KeyEvent.KEYCODE_FORWARD_DEL -> 0x53
        KeyEvent.KEYCODE_F3 -> 0x3D
        else -> keyCode and 0xFF
    }

    companion object {
        const val MOUSE_LEFT = 0x1000
        const val MOUSE_RIGHT = 0x2000
        const val MOUSE_MIDDLE = 0x4000
        const val MOUSE_SIDE_BACK = 0x0001
        const val MOUSE_SIDE_FORWARD = 0x0002

        private val CRITICAL_SYSTEM_KEYS = setOf(
            KeyEvent.KEYCODE_ESCAPE,
            KeyEvent.KEYCODE_TAB,
            KeyEvent.KEYCODE_ALT_LEFT,
            KeyEvent.KEYCODE_ALT_RIGHT,
            KeyEvent.KEYCODE_META_LEFT,
            KeyEvent.KEYCODE_META_RIGHT,
            KeyEvent.KEYCODE_FORWARD_DEL,
            KeyEvent.KEYCODE_F1, KeyEvent.KEYCODE_F2, KeyEvent.KEYCODE_F3, KeyEvent.KEYCODE_F4,
            KeyEvent.KEYCODE_F5, KeyEvent.KEYCODE_F6, KeyEvent.KEYCODE_F7, KeyEvent.KEYCODE_F8,
            KeyEvent.KEYCODE_F9, KeyEvent.KEYCODE_F10, KeyEvent.KEYCODE_F11, KeyEvent.KEYCODE_F12,
        )

        private val GAMING_ACTION_KEYS = setOf(
            KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_D,
            KeyEvent.KEYCODE_E, KeyEvent.KEYCODE_Q, KeyEvent.KEYCODE_SPACE,
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT,
            KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT,
            KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_3, KeyEvent.KEYCODE_4,
            KeyEvent.KEYCODE_5, KeyEvent.KEYCODE_6, KeyEvent.KEYCODE_7, KeyEvent.KEYCODE_8,
            KeyEvent.KEYCODE_9,
        )

        private val EXTENDED_SCANCODE_KEYS = setOf(
            KeyEvent.KEYCODE_FORWARD_DEL,
            KeyEvent.KEYCODE_CTRL_RIGHT,
            KeyEvent.KEYCODE_ALT_RIGHT,
            KeyEvent.KEYCODE_META_LEFT,
            KeyEvent.KEYCODE_META_RIGHT,
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT,
        )
    }
}
