package com.trashtotreasure.app

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.checkbox.MaterialCheckBox

class RegisterActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)
        setupTopBar("")

        val terms = findViewById<MaterialCheckBox>(R.id.cbTerms)
        findViewById<MaterialButton>(R.id.btnRegister).setOnClickListener {
            if (!terms.isChecked) {
                toast("Please accept the Terms and Privacy Policy")
            } else {
                MainActivity.openFresh(this, MainActivity::class.java)
            }
        }
        findViewById<MaterialButton>(R.id.btnToLogin).setOnClickListener {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
    }
}
