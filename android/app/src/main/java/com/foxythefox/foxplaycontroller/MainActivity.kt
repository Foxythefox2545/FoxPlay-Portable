package com.foxythefox.foxplaycontroller

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import io.socket.client.IO
import io.socket.client.Socket
import io.socket.emitter.Emitter
import java.net.URISyntaxException

class MainActivity : Activity() {
    private val bg = Color.rgb(6,16,29)
    private val panel = Color.rgb(12,31,49)
    private val cyan = Color.rgb(37,224,243)
    private var socket: Socket? = null
    private var connected = false
    private var roomCode = ""
    private var playerName = "Player"
    private val pressed = linkedSetOf<String>()
    private lateinit var root: LinearLayout
    private lateinit var status: TextView
    private lateinit var joinPanel: LinearLayout
    private lateinit var controls: LinearLayout
    private lateinit var codeInput: EditText
    private lateinit var nameInput: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        buildUi()
    }

    private fun buildUi() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 30, 22, 22)
            setBackgroundColor(bg)
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val brand = TextView(this).apply {
            text = "狐  FOXPLAY"
            textSize = 25f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
        }
        content.addView(brand)
        content.addView(label("PORTABLE CONTROLLER", cyan, 11f))
        status = label("NOT CONNECTED", Color.LTGRAY, 12f)
        status.setPadding(0, 24, 0, 20)
        content.addView(status)
        joinPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 18, 16, 18)
            background = rounded(panel, 22)
        }
        joinPanel.addView(label("CONNECT TO YOUR TV", Color.WHITE, 18f))
        joinPanel.addView(label("Enter the 6-character code shown on FoxPlay TV.", Color.LTGRAY, 12f))
        codeInput = EditText(this).apply {
            hint = "ROOM CODE"
            setSingleLine()
            textSize = 20f
            letterSpacing = .25f
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setBackgroundColor(Color.rgb(7,23,39))
            setPadding(14, 14, 14, 14)
        }
        joinPanel.addView(codeInput, params(top = 18, bottom = 10))
        nameInput = EditText(this).apply {
            hint = "PLAYER NAME"
            setSingleLine()
            setText("Player")
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setBackgroundColor(Color.rgb(7,23,39))
            setPadding(14, 14, 14, 14)
        }
        joinPanel.addView(nameInput, params(bottom = 14))
        joinPanel.addView(actionButton("CONNECT CONTROLLER") { joinRoom() })
        content.addView(joinPanel)
        controls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(12, 24, 12, 18)
            background = rounded(panel, 22)
            visibility = View.GONE
        }
        controls.addView(label("TOUCH CONTROLS", cyan, 12f))
        val row = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            orientation = LinearLayout.HORIZONTAL
        }
        val dpad = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        dpad.addView(padButton("▲", "UP"))
        val mid = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        mid.addView(padButton("◀", "LEFT"), squareParams())
        mid.addView(space(12), squareParams())
        mid.addView(padButton("▶", "RIGHT"), squareParams())
        dpad.addView(mid)
        dpad.addView(padButton("▼", "DOWN"))
        row.addView(dpad)
        row.addView(space(18))
        val actions = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        val actionTop = LinearLayout(this).apply { gravity = Gravity.CENTER }
        actionTop.addView(roundButton("Y", "Y"), squareParams())
        actionTop.addView(roundButton("X", "X"), squareParams())
        val actionBottom = LinearLayout(this).apply { gravity = Gravity.CENTER }
        actionBottom.addView(roundButton("B", "B"), squareParams())
        actionBottom.addView(roundButton("A", "A"), squareParams())
        actions.addView(actionTop); actions.addView(actionBottom)
        row.addView(actions)
        controls.addView(row, params(top = 28, bottom = 18))
        val meta = LinearLayout(this).apply { gravity = Gravity.CENTER }
        meta.addView(touchButton("SELECT", "SELECT", false), LinearLayout.LayoutParams(0, 52, 1f).apply { marginEnd = 6 })
        meta.addView(touchButton("START", "START", false), LinearLayout.LayoutParams(0, 52, 1f).apply { marginStart = 6 })
        controls.addView(meta)
        content.addView(controls, params(top = 16))
        content.addView(label("Keep this app open while playing. The controller connects to your FoxPlay TV session over the internet.", Color.GRAY, 11f).apply { setPadding(4, 22, 4, 12) })
        scroll.addView(content)
        root.addView(scroll)
        setContentView(root)
    }

    private fun joinRoom() {
        roomCode = codeInput.text.toString().trim().uppercase()
        playerName = nameInput.text.toString().trim().ifBlank { "Player" }.take(20)
        if (!roomCode.matches(Regex("[A-Z0-9]{6}"))) {
            status.text = "Enter the 6-character room code."
            return
        }
        status.text = "CONNECTING…"
        try {
            socket?.disconnect()
            socket = IO.socket("https://foxplay-portable.onrender.com")
            socket?.on(Socket.EVENT_CONNECT) {
                val profile = JSONObject().put("name", playerName).put("avatar", "🦊").put("color", "#25e0f3")
                val payload = JSONObject().put("code", roomCode).put("profile", profile)
                socket?.emit("room:join", payload, io.socket.client.Ack { args ->
                    runOnUiThread {
                        val result = args.firstOrNull() as? JSONObject
                        if (result?.optBoolean("ok") == true) {
                            connected = true
                            joinPanel.visibility = View.GONE
                            controls.visibility = View.VISIBLE
                            status.text = "● CONNECTED  ·  ROOM $roomCode"
                            status.setTextColor(cyan)
                        } else {
                            status.text = result?.optString("error", "Could not join room.") ?: "Could not join room."
                        }
                    }
                })
            }
            socket?.on(Socket.EVENT_CONNECT_ERROR) {
                runOnUiThread { status.text = "Connection failed. Check your internet and try again." }
            }
            socket?.on("room:closed") {
                runOnUiThread {
                    connected = false
                    controls.visibility = View.GONE
                    joinPanel.visibility = View.VISIBLE
                    status.text = "TV SESSION ENDED"
                }
            }
            socket?.connect()
        } catch (e: URISyntaxException) {
            status.text = "Invalid FoxPlay server address."
        }
    }

    private fun padButton(text: String, key: String): View = touchButton(text, key, false)
    private fun roundButton(text: String, key: String): View = touchButton(text, key, true)

    private fun touchButton(text: String, key: String, round: Boolean): View {
        val button = TextView(this).apply {
            this.text = text
            textSize = if (round) 17f else 23f
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = rounded(if (round) Color.rgb(24,62,88) else Color.rgb(20,48,70), if (round) 48 else 15)
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(58, 58)
        }
        button.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> { setKey(key, true); button.alpha = .65f }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { setKey(key, false); button.alpha = 1f }
            }
            true
        }
        return button
    }

    private fun setKey(key: String, down: Boolean) {
        if (down) pressed.add(key) else pressed.remove(key)
        sendInput()
    }

    private fun sendInput() {
        if (!connected) return
        socket?.emit("player:input", JSONObject().put("x", 0).put("y", 0).put("buttons", JSONArray(pressed.toList())))
    }

    private fun label(text: String, color: Int, size: Float) = TextView(this).apply {
        this.text = text; setTextColor(color); textSize = size
    }

    private fun actionButton(text: String, action: () -> Unit) = TextView(this).apply {
        this.text = text; gravity = Gravity.CENTER; textSize = 12f; typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.WHITE); background = rounded(Color.rgb(24,67,91), 12); setPadding(10, 14, 10, 14)
        setOnClickListener { action() }
    }

    private fun rounded(color: Int, radius: Int) = android.graphics.drawable.GradientDrawable().apply {
        setColor(color); cornerRadius = radius.toFloat(); setStroke(1, Color.rgb(48,91,117))
    }
    private fun params(top: Int = 0, bottom: Int = 0) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = top; bottomMargin = bottom }
    private fun squareParams() = LinearLayout.LayoutParams(58, 58).apply { setMargins(4, 4, 4, 4) }
    private fun space(width: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(width, 1) }

    override fun onDestroy() {
        connected = false
        socket?.disconnect()
        socket?.off()
        super.onDestroy()
    }
}

// Keep this Android source change as the build trigger for the corrected SDK workflow.

// Trigger a fresh APK build using the corrected SDK installation step.
