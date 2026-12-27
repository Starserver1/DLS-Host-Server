package com.example.terminal

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Typeface
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.inputmethod.InputMethodManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.StarterProjectSeeder
import com.termux.terminal.TerminalSession
import com.termux.terminal.TerminalSessionClient
import com.termux.view.TerminalView
import com.termux.view.TerminalViewClient

/** کدام ترمینال نشان داده شود: شل واقعی یا کنسول دستورهای برنامه. */
object TerminalMode {
    var appConsole by mutableStateOf(false)
}

/**
 * یک نشست واقعی PTY با /system/bin/sh. نشست با خروج از صفحه زنده می‌ماند.
 */
object TermuxShell : TerminalSessionClient, TerminalViewClient {
    var ctrl by mutableStateOf(false)
    var alt by mutableStateOf(false)
    /** زمان آخرین خروجی ترمینال (میلی‌ثانیه)؛ برای انیمیشن «در حال اجرا». */
    var outputActivity by mutableStateOf(0L)

    private var session: TerminalSession? = null
    private var view: TerminalView? = null
    private var appContext: Context? = null
    private var textSizePx = 0

    fun createView(context: Context): TerminalView {
        val app = context.applicationContext
        appContext = app
        if (textSizePx == 0) textSizePx = (14 * app.resources.displayMetrics.scaledDensity).toInt()
        return TerminalView(context, null).also { terminal ->
            view = terminal
            terminal.setTerminalViewClient(this)
            terminal.setTextSize(textSizePx) // باید قبل از setTypeface باشد
            val font = runCatching { ResourcesCompat.getFont(app, R.font.jetbrains_mono) }.getOrNull()
            terminal.setTypeface(font ?: Typeface.MONOSPACE)
            terminal.isFocusable = true
            terminal.isFocusableInTouchMode = true
            terminal.keepScreenOn = true
            terminal.attachSession(currentSession())
            terminal.post { showKeyboard() }
        }
    }

    fun releaseView(terminal: TerminalView) {
        if (view === terminal) view = null
    }

    /** بستن شل (مثلاً وقتی مدیر برنامه را قفل می‌کند). */
    fun kill() {
        val old = session ?: return
        session = null
        old.finishIfRunning()
    }

    private fun currentSession(): TerminalSession {
        session?.let { return it }
        val context = requireNotNull(appContext)
        val home = StarterProjectSeeder.getWebRoot(context).absolutePath
        val env = arrayOf(
            "TERM=xterm-256color",
            "COLORTERM=truecolor",
            "HOME=$home",
            "TMPDIR=${context.cacheDir.absolutePath}",
            "PATH=/system/bin:/system/xbin",
            "LANG=en_US.UTF-8",
            "ANDROID_ROOT=/system",
            "ANDROID_DATA=/data",
            "ENV=${ShellBridge.prepare(context)}"
        )
        return TerminalSession("/system/bin/sh", home, arrayOf("sh"), env, 3000, this)
            .also { session = it }
    }

    private fun restartIfFinished(): Boolean {
        val current = session ?: return false
        if (current.isRunning) return false
        session = null
        view?.attachSession(currentSession())
        return true
    }

    fun key(keyCode: Int) {
        var modifiers = 0
        if (ctrl) modifiers = modifiers or com.termux.terminal.KeyHandler.KEYMOD_CTRL
        if (alt) modifiers = modifiers or com.termux.terminal.KeyHandler.KEYMOD_ALT
        view?.handleKeyCode(keyCode, modifiers)
        ctrl = false
        alt = false
    }

    fun type(char: Char) {
        view?.inputCodePoint(TerminalView.KEY_EVENT_SOURCE_VIRTUAL_KEYBOARD, char.code, false, false)
    }

    private fun showKeyboard() {
        val terminal = view ?: return
        terminal.requestFocus()
        (terminal.context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
            .showSoftInput(terminal, 0)
    }

    // ---- TerminalSessionClient ----
    override fun onTextChanged(changedSession: TerminalSession) {
        if (changedSession === session) {
            outputActivity = System.currentTimeMillis()
            view?.onScreenUpdated()
        }
    }

    override fun onTitleChanged(changedSession: TerminalSession) = Unit
    override fun onSessionFinished(finishedSession: TerminalSession) {
        if (finishedSession === session) view?.onScreenUpdated()
    }

    override fun onCopyTextToClipboard(session: TerminalSession, text: String?) {
        val clipboard = appContext?.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText("terminal", text.orEmpty()))
    }

    override fun onPasteTextFromClipboard(session: TerminalSession?) {
        val context = appContext ?: return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val text = clipboard.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString() ?: return
        view?.mEmulator?.paste(text)
    }

    override fun onBell(session: TerminalSession) = Unit
    override fun onColorsChanged(session: TerminalSession) {
        view?.invalidate()
    }

    override fun onTerminalCursorStateChange(state: Boolean) = Unit
    override fun setTerminalShellPid(session: TerminalSession, pid: Int) = Unit
    override fun getTerminalCursorStyle(): Int? = null

    // ---- TerminalViewClient ----
    override fun onScale(scale: Float): Float {
        if (scale in 0.9f..1.1f) return scale
        val density = view?.resources?.displayMetrics?.scaledDensity ?: return 1f
        val step = if (scale > 1f) 2 else -2
        textSizePx = (textSizePx + step).coerceIn((8 * density).toInt(), (30 * density).toInt())
        view?.setTextSize(textSizePx)
        return 1f
    }

    override fun onSingleTapUp(e: MotionEvent?) = showKeyboard()
    override fun shouldBackButtonBeMappedToEscape() = false
    override fun shouldEnforceCharBasedInput() = true
    override fun shouldUseCtrlSpaceWorkaround() = false
    override fun isTerminalViewSelected() = true
    override fun copyModeChanged(copyMode: Boolean) = Unit

    override fun onKeyDown(keyCode: Int, e: KeyEvent?, session: TerminalSession?): Boolean =
        keyCode == KeyEvent.KEYCODE_ENTER && restartIfFinished()

    override fun onKeyUp(keyCode: Int, e: KeyEvent?) = false
    override fun onLongPress(event: MotionEvent?) = false // انتخاب و کپی متن
    override fun readControlKey() = ctrl
    override fun readAltKey() = alt
    override fun readShiftKey() = false
    override fun readFnKey() = false

    override fun onCodePoint(codePoint: Int, ctrlDown: Boolean, session: TerminalSession?): Boolean {
        ctrl = false
        alt = false
        return (codePoint == 13 || codePoint == 10) && restartIfFinished()
    }

    override fun onEmulatorSet() = Unit

    // ---- لاگ ----
    override fun logError(tag: String?, message: String?) = Unit
    override fun logWarn(tag: String?, message: String?) = Unit
    override fun logInfo(tag: String?, message: String?) = Unit
    override fun logDebug(tag: String?, message: String?) = Unit
    override fun logVerbose(tag: String?, message: String?) = Unit
    override fun logStackTraceWithMessage(tag: String?, message: String?, e: Exception?) = Unit
    override fun logStackTrace(tag: String?, e: Exception?) = Unit
    override fun hasLogLevelDebug() = false
    override fun hasLogLevelVerbose() = false
}
