package com.trashtotreasure.app

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton

class LoginActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)
        setupTopBar("")

        // Prototype: no authentication, any input logs you in.
        findViewById<MaterialButton>(R.id.btnLogin).setOnClickListener {
            MainActivity.openFresh(this, MainActivity::class.java)
        }
        findViewById<MaterialButton>(R.id.btnForgot).setOnClickListener {
            toast("A reset link would be sent to your email")
        }
        findViewById<MaterialButton>(R.id.btnToRegister).setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
            finish()
        }
    }
}
