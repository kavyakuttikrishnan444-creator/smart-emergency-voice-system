package com.example.smartemergencyapp

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class AddContactActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_contact)

        val phone1 = findViewById<EditText>(R.id.etPhone1)
        val phone2 = findViewById<EditText>(R.id.etPhone2)
        val phone3 = findViewById<EditText>(R.id.etPhone3)

        val saveBtn = findViewById<Button>(R.id.btnSave)

        saveBtn.setOnClickListener {

            val number1 = phone1.text.toString().trim()
            val number2 = phone2.text.toString().trim()
            val number3 = phone3.text.toString().trim()

            if (number1.isEmpty()) {
                Toast.makeText(
                    this,
                    "Please enter at least Contact 1",
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }

            val sharedPref = getSharedPreferences("emergency", MODE_PRIVATE)

            sharedPref.edit()
                .putString("contact1", number1)
                .putString("contact2", number2)
                .putString("contact3", number3)
                .apply()

            Toast.makeText(
                this,
                "Emergency contacts saved",
                Toast.LENGTH_SHORT
            ).show()

            finish()
        }
    }
}