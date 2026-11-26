package com.example.tutu

import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.Spinner
import android.widget.Switch
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.io.File

class SettingsActivity : AppCompatActivity() {
    private val importLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importWakeWord(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        bindCategory(AppSettings.PHONE, R.id.phoneSwitch, R.id.phoneSpinner)
        bindCategory(AppSettings.MAPS, R.id.mapsSwitch, R.id.mapsSpinner)
        bindWakeWord()
        findViewById<Button>(R.id.importWakeButton).setOnClickListener {
            importLauncher.launch(arrayOf("*/*"))
        }
    }

    private fun bindCategory(key: String, switchId: Int, spinnerId: Int) {
        val toggle = findViewById<Switch>(switchId)
        val spinner = findViewById<Spinner>(spinnerId)

        toggle.isChecked = AppSettings.enabled(this, key)
        toggle.setOnCheckedChangeListener { _, checked ->
            AppSettings.setEnabled(this, key, checked)
            spinner.isEnabled = checked
        }
        spinner.isEnabled = toggle.isChecked

        val options = AppCatalog.options(this, key)
        val labels = listOf("Default app") + options.map { it.label }
        spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, labels)

        val saved = AppSettings.app(this, key)
        val index = options.indexOfFirst { it.pkg == saved }
        spinner.setSelection(if (index >= 0) index + 1 else 0)
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                AppSettings.setApp(this@SettingsActivity, key, if (position == 0) null else options[position - 1].pkg)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun bindWakeWord() {
        val models = modelsDir().listFiles { f -> f.name.endsWith(".onnx") && f.name !in SHARED_MODELS }
            ?.map { it.name }?.sorted() ?: emptyList()
        val labels = models.ifEmpty { listOf("(none imported)") }
        val spinner = findViewById<Spinner>(R.id.wakeSpinner)
        spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, labels)

        val current = AppSettings.wakeModel(this)
        spinner.setSelection(maxOf(0, labels.indexOf(current)))
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (models.isNotEmpty()) AppSettings.setWakeModel(this@SettingsActivity, models[position])
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun importWakeWord(uri: Uri) {
        val name = displayName(uri) ?: "custom.onnx"
        if (!name.endsWith(".onnx")) {
            Toast.makeText(this, "Choose a .onnx wake-word file", Toast.LENGTH_LONG).show()
            return
        }
        val dest = File(modelsDir(), name)
        contentResolver.openInputStream(uri)?.use { input -> dest.outputStream().use { input.copyTo(it) } }
        AppSettings.setWakeModel(this, name)
        Toast.makeText(this, "Imported. Press Stop, then Start on the main screen.", Toast.LENGTH_LONG).show()
        recreate()
    }

    private fun modelsDir() = File(filesDir, "models").apply { mkdirs() }

    private fun displayName(uri: Uri): String? {
        val cursor: Cursor = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?: return null
        cursor.use { return if (it.moveToFirst()) it.getString(0) else null }
    }

    companion object {
        private val SHARED_MODELS = setOf("melspectrogram.onnx", "embedding_model.onnx")
    }
}
