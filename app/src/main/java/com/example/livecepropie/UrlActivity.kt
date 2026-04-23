package com.example.livecepropie

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.os.Bundle
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import org.json.JSONArray
import org.json.JSONObject

data class Destino(val nombre: String, val url: String, val clave: String)

class UrlActivity : AppCompatActivity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var contenedorLista: LinearLayout
    private val listaDestinos = mutableListOf<Destino>()


    private var indexEdicion: Int = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_url)

        prefs = getSharedPreferences("ConfiguracionStream", Context.MODE_PRIVATE)

        val etNombre = findViewById<TextInputEditText>(R.id.et_nombre)
        val etUrl = findViewById<TextInputEditText>(R.id.et_stream_url)
        val etPass = findViewById<TextInputEditText>(R.id.et_stream_key)
        val btnSave = findViewById<MaterialButton>(R.id.btn_save)
        contenedorLista = findViewById(R.id.contenedor_lista)

        cargarListaDesdeMemoria()
        dibujarListaEnPantalla(etNombre, etUrl, etPass, btnSave)

        btnSave.setOnClickListener {
            val nombre = etNombre.text.toString().trim()
            val url = etUrl.text.toString().trim()
            val pass = etPass.text.toString().trim()

            if (nombre.isEmpty() || url.isEmpty() || pass.isEmpty()) {
                Toast.makeText(this, "Llena todos los campos", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val nuevoDestino = Destino(nombre, url, pass)


            if (indexEdicion != -1 && indexEdicion < listaDestinos.size) {
                // MODO EDICIÓN SEGURO
                listaDestinos[indexEdicion] = nuevoDestino
                Toast.makeText(this, "Destino Actualizado", Toast.LENGTH_SHORT).show()
            } else {
                // MODO NUEVO
                listaDestinos.add(nuevoDestino)
                Toast.makeText(this, "Destino Guardado", Toast.LENGTH_SHORT).show()
            }

            indexEdicion = -1
            btnSave.text = "GUARDAR DESTINO"

            guardarListaEnMemoria()
            dibujarListaEnPantalla(etNombre, etUrl, etPass, btnSave)


            etNombre.setText("")
            etUrl.setText("")
            etPass.setText("")
        }
    }

    private fun cargarListaDesdeMemoria() {
        listaDestinos.clear()
        val jsonString = prefs.getString("lista_completa", "[]")
        try {
            val jsonArray = JSONArray(jsonString)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                listaDestinos.add(Destino(obj.getString("nombre"), obj.getString("url"), obj.getString("clave")))
            }
        } catch (e: Exception) { e.printStackTrace() }
    }

    private fun guardarListaEnMemoria() {
        val jsonArray = JSONArray()
        for (destino in listaDestinos) {
            val obj = JSONObject()
            obj.put("nombre", destino.nombre)
            obj.put("url", destino.url)
            obj.put("clave", destino.clave)
            jsonArray.put(obj)
        }
        prefs.edit().putString("lista_completa", jsonArray.toString()).apply()
    }

    private fun dibujarListaEnPantalla(
        etNombre: TextInputEditText,
        etUrl: TextInputEditText,
        etPass: TextInputEditText,
        btnSave: MaterialButton
    ) {
        contenedorLista.removeAllViews()
        listaDestinos.forEachIndexed { index, destino ->
            val tarjeta = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(40, 30, 40, 30)
                setBackgroundColor(Color.parseColor("#1E1E1E"))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, 0, 0, 20) }
            }

            val txtNombre = TextView(this).apply {
                text = "🔒 ${destino.nombre}"
                setTextColor(Color.WHITE)
                textSize = 18f
            }
            tarjeta.addView(txtNombre)


            tarjeta.setOnClickListener {
                indexEdicion = index
                etNombre.setText(destino.nombre)
                etUrl.setText(destino.url)
                etPass.setText(destino.clave)
                btnSave.text = "ACTUALIZAR DESTINO"
                Toast.makeText(this, "Editando: ${destino.nombre}", Toast.LENGTH_SHORT).show()
            }


            tarjeta.setOnLongClickListener {
                listaDestinos.removeAt(index)


                indexEdicion = -1
                btnSave.text = "GUARDAR DESTINO"
                etNombre.setText("")
                etUrl.setText("")
                etPass.setText("")

                guardarListaEnMemoria()
                dibujarListaEnPantalla(etNombre, etUrl, etPass, btnSave)
                Toast.makeText(this, "Eliminado", Toast.LENGTH_SHORT).show()
                true
            }
            contenedorLista.addView(tarjeta)
        }
    }
}