package com.example.livecepropie

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.text.InputType
import android.view.ScaleGestureDetector
import android.view.SurfaceHolder
import android.view.WindowManager
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.pedro.common.ConnectChecker
import com.pedro.encoder.utils.gl.AspectRatioMode
import com.pedro.library.rtmp.RtmpCamera1
import com.pedro.library.util.BitrateAdapter
import com.pedro.library.view.OpenGlView
import org.json.JSONArray

class MainActivity : AppCompatActivity(), ConnectChecker {

    private var rtmpCamera1: RtmpCamera1? = null
    private lateinit var surfaceView: OpenGlView
    private lateinit var btnStream: MaterialButton
    private lateinit var btnSettings: MaterialButton
    private lateinit var btnMute: MaterialButton

    private lateinit var scaleDetector: ScaleGestureDetector
    private var isAudioMuted = false
    private var bitrateAdapter: BitrateAdapter? = null

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_main)

        surfaceView = findViewById(R.id.surfaceView)
        btnStream = findViewById(R.id.btn_stream)
        btnSettings = findViewById(R.id.btn_settings)
        btnMute = findViewById(R.id.btn_mute)

        if (checkPermissions()) {
            iniciarMotorDeCamara()
        } else {
            requestAppPermissions()
        }

        scaleDetector = ScaleGestureDetector(this, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                rtmpCamera1?.let { camera ->
                    val maxZ = camera.maxZoom.toInt()
                    val curZ = camera.zoom.toInt()
                    val nextZ = if (detector.scaleFactor > 1.0f) curZ + 1 else curZ - 1
                    val finalZ = if (nextZ > maxZ) maxZ else if (nextZ < 0) 0 else nextZ
                    camera.setZoom(finalZ)
                }
                return true
            }
        })

        surfaceView.setOnTouchListener { _, event ->
            scaleDetector.onTouchEvent(event)
            true
        }

        btnSettings.setOnClickListener {
            startActivity(Intent(this, UrlActivity::class.java))
        }

        btnMute.setOnClickListener {
            if (isAudioMuted) {
                rtmpCamera1?.enableAudio()
                btnMute.setIconResource(android.R.drawable.ic_lock_silent_mode_off)
            } else {
                rtmpCamera1?.disableAudio()
                btnMute.setIconResource(android.R.drawable.ic_lock_silent_mode)
            }
            isAudioMuted = !isAudioMuted
        }

        btnStream.setOnClickListener {
            if (rtmpCamera1?.isStreaming == true) {
                rtmpCamera1?.stopStream()
                btnStream.text = "TRANSMITIR"
            } else {
                mostrarSelectorDeDestinos()
            }
        }
    }

    private fun iniciarMotorDeCamara() {
        surfaceView.setAspectRatioMode(AspectRatioMode.Adjust)
        rtmpCamera1 = RtmpCamera1(surfaceView, this)

        surfaceView.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) {
                if (rtmpCamera1?.isStreaming == true) {
                    rtmpCamera1?.replaceView(surfaceView)
                    rtmpCamera1?.startPreview()
                } else {
                    try {
                        rtmpCamera1?.startPreview(1280, 720)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }

            override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, hi: Int) {
                if (rtmpCamera1?.isStreaming == true) {
                    rtmpCamera1?.replaceView(surfaceView)
                }
            }

            override fun surfaceDestroyed(holder: SurfaceHolder) {
                rtmpCamera1?.stopPreview()
            }
        })
    }

    private fun mostrarSelectorDeDestinos() {
        val prefs = getSharedPreferences("ConfiguracionStream", Context.MODE_PRIVATE)
        val jsonArray = JSONArray(prefs.getString("lista_completa", "[]"))

        if (jsonArray.length() == 0) {
            Toast.makeText(this, "⚠️ No hay destinos configurados", Toast.LENGTH_SHORT).show()
            return
        }

        val nombres = Array(jsonArray.length()) { i -> jsonArray.getJSONObject(i).getString("nombre") }

        AlertDialog.Builder(this)
            .setTitle("Seleccionar Canal")
            .setItems(nombres) { _, i ->
                val d = jsonArray.getJSONObject(i)
                pedirPasswordYTransmitir(d.getString("url"), d.getString("clave"))
            }.show()
    }

    private fun pedirPasswordYTransmitir(url: String, pass: String) {
        val textInputLayout = TextInputLayout(this).apply {
            setPadding(45, 20, 45, 0)
            endIconMode = TextInputLayout.END_ICON_PASSWORD_TOGGLE
            hint = "Clave de Seguridad"
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
        }

        val input = TextInputEditText(textInputLayout.context).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        textInputLayout.addView(input)

        AlertDialog.Builder(this)
            .setTitle("Confirmación")
            .setMessage("Ingresa la clave para iniciar el En Vivo:")
            .setView(textInputLayout)
            .setPositiveButton("INICIAR") { _, _ ->
                val textoIngresado = input.text.toString()
                if (textoIngresado == pass) {
                    iniciarTransmision(url)
                } else {
                    Toast.makeText(this, "Clave Incorrecta", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("CANCELAR", null)
            .show()
    }

    private fun iniciarTransmision(url: String) {
        try {
            val bitrateObjetivo = 2000 * 1024 // 2000 kbps para calidad HD

            if (rtmpCamera1?.prepareAudio() == true && rtmpCamera1?.prepareVideo(1280, 720, bitrateObjetivo) == true) {


                bitrateAdapter = BitrateAdapter { bitrateAdaptado ->
                    rtmpCamera1?.setVideoBitrateOnFly(bitrateAdaptado)
                }
                bitrateAdapter?.setMaxBitrate(bitrateObjetivo)

                rtmpCamera1?.startStream(url)
                btnStream.text = "DETENER"
            } else {
                Toast.makeText(this, "Error preparando audio/video", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun checkPermissions(): Boolean {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestAppPermissions() {
        ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO), 100)
    }

    override fun onRequestPermissionsResult(rc: Int, p: Array<out String>, g: IntArray) {
        super.onRequestPermissionsResult(rc, p, g)
        if (rc == 100 && checkPermissions()) recreate()
    }

    // --- MÉTODOS OBLIGATORIOS DE ConnectChecker ---

    override fun onConnectionSuccess() {
        runOnUiThread { Toast.makeText(this, "EN VIVO", Toast.LENGTH_SHORT).show() }
    }

    override fun onConnectionFailed(reason: String) {
        runOnUiThread {
            rtmpCamera1?.stopStream()
            btnStream.text = "TRANSMITIR"
            Toast.makeText(this, "Error de señal: $reason", Toast.LENGTH_LONG).show()
        }
    }

    override fun onConnectionStarted(url: String) {
        // Se llama justo cuando inicia el proceso
    }

    override fun onDisconnect() {
        runOnUiThread { btnStream.text = "TRANSMITIR" }
    }

    override fun onAuthError() {
        runOnUiThread { Toast.makeText(this, "Error de autenticación", Toast.LENGTH_SHORT).show() }
    }

    override fun onAuthSuccess() {
        // Autenticación exitosa
    }

    override fun onNewBitrate(bitrate: Long) {
        // Lee la señal real y adapta la calidad
        bitrateAdapter?.adaptBitrate(bitrate)
    }
}