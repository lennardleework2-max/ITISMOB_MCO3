package com.trashtotreasure.app

import android.content.Intent
import android.os.Bundle
import android.widget.EditText
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.trashtotreasure.app.data.UserRepository
import com.trashtotreasure.app.data.Validation

/** Email + password login through Firebase Auth. */
class LoginActivity : AppCompatActivity() {

    private lateinit var emailInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var loginButton: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)
        setupTopBar("")

        emailInput = findViewById(R.id.etEmail)
        passwordInput = findViewById(R.id.etPassword)
        loginButton = findViewById(R.id.btnLogin)

        loginButton.setOnClickListener {
            val email = emailInput.text.toString().trim()
            val password = passwordInput.text.toString()

            val emailError = Validation.emailError(email)
            if (emailError != null) {
                emailInput.error = emailError
                return@setOnClickListener
            }
            if (password.isEmpty()) {
                passwordInput.error = "Enter your password"
                return@setOnClickListener
            }

            setLoading(true)
            UserRepository.login(email, password) { error ->
                setLoading(false)
                if (error == null) {
                    MainActivity.openFresh(this, MainActivity::class.java)
                } else {
                    toast(error)
                }
            }
        }

        // Firebase emails a reset link to the address typed in the email box.
        findViewById<MaterialButton>(R.id.btnForgot).setOnClickListener {
            val email = emailInput.text.toString().trim()
            if (Validation.emailError(email) != null) {
                emailInput.error = "Type your email first, then tap Forgot password"
                return@setOnClickListener
            }
            UserRepository.sendPasswordReset(email) { error ->
                toast(error ?: "Reset link sent to $email. Check your inbox or spam folder.")
            }
        }

        findViewById<MaterialButton>(R.id.btnToRegister).setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
            finish()
        }
    }

    private fun setLoading(loading: Boolean) {
        loginButton.isEnabled = !loading
        loginButton.text = if (loading) "Logging in…" else "Log in"
    }
}
