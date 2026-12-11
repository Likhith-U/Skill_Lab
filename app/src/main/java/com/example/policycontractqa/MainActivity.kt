
package com.example.policycontractqa

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

import java.net.HttpURLConnection
import java.net.URL
import java.io.DataOutputStream
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.Executors
import org.json.JSONObject


class MainActivity : AppCompatActivity() {

    private var selectedDocumentUri: Uri? = null

    private lateinit var tvSubtitle: TextView
    private lateinit var tvAnswer: TextView

    private val documentPicker =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->

            if (uri != null) {

                selectedDocumentUri = uri

                try {

                    contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (e: SecurityException) {
                    // Continue with the temporary permission.
                }

                val fileName = getFileName(uri)

                tvSubtitle.text = "Selected: $fileName"

                tvAnswer.text =
                    "Document selected successfully!\n\n$fileName\n\nYou can now ask a question."

                Toast.makeText(
                    this,
                    "Document selected successfully",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvSubtitle = findViewById(R.id.tvSubtitle)
        tvAnswer = findViewById(R.id.tvAnswer)

        val btnUpload = findViewById<Button>(R.id.btnUpload)
        val btnAsk = findViewById<Button>(R.id.btnAsk)
        val etQuestion = findViewById<EditText>(R.id.etQuestion)

        btnUpload.setOnClickListener {

            documentPicker.launch(
                arrayOf(
                    "application/pdf",
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                )
            )
        }

        btnAsk.setOnClickListener {

            val question = etQuestion.text.toString().trim()

            if (selectedDocumentUri == null) {
                Toast.makeText(
                    this,
                    "Please upload a document first",
                    Toast.LENGTH_SHORT
                ).show()

            } else if (question.isEmpty()) {
                etQuestion.error = "Please enter your question"

            } else {

                tvAnswer.text = "Getting answer from backend..."

                Thread {
                    try {
                        val url = java.net.URL("http://10.0.2.2:8000/ask")
                        val connection = url.openConnection() as java.net.HttpURLConnection

                        connection.requestMethod = "POST"
                        connection.setRequestProperty("Content-Type", "application/json")
                        connection.doOutput = true

                        val json = org.json.JSONObject()
                        json.put("question", question)

                        connection.outputStream.use {
                            it.write(json.toString().toByteArray())
                        }

                        val response = connection.inputStream.bufferedReader().use {
                            it.readText()
                        }
                        android.util.Log.d("PolicyQA", "Backend response: $response")
                        val answer = org.json.JSONObject(response).optString("answer")

                        runOnUiThread {
                            tvAnswer.text = answer
                        }

                        connection.disconnect()

                    } catch (e: Exception) {
                        android.util.Log.e("PolicyQA", "Backend error", e)
                        runOnUiThread {
                            tvAnswer.text = "Backend Error: ${e.message}"
                        }
                    }
                }.start()

            }
        }
    }

    private fun getFileName(uri: Uri): String {

        var fileName = "Selected document"

        contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->

            if (cursor.moveToFirst()) {
                fileName = cursor.getString(
                    cursor.getColumnIndexOrThrow(
                        OpenableColumns.DISPLAY_NAME
                    )
                )
            }
        }

        return fileName
    }

}

