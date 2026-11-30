package com.trashtotreasure.app

import android.content.Intent
import android.os.Bundle
import android.widget.EditText
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.checkbox.MaterialCheckBox
import com.trashtotreasure.app.data.Codes
import com.trashtotreasure.app.data.PointsRules
import com.trashtotreasure.app.data.UserRepository
import com.trashtotreasure.app.data.Validation

/**
 * Creates a Firebase Auth account plus a users/{uid} profile in Firestore.
 * An optional friend's referral code gives both users bonus eco-points.
 */
class RegisterActivity : AppCompatActivity() {

    private lateinit var usernameInput: EditText
    private lateinit var emailInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var referralInput: EditText
    private lateinit var registerButton: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)
        setupTopBar("")

        usernameInput = findViewById(R.id.etUsername)
        emailInput = findViewById(R.id.etEmail)
        passwordInput = findViewById(R.id.etPassword)
        referralInput = findViewById(R.id.etReferral)
        registerButton = findViewById(R.id.btnRegister)
        val terms = findViewById<MaterialCheckBox>(R.id.cbTerms)

        registerButton.setOnClickListener {
            val username = usernameInput.text.toString().trim()
            val email = emailInput.text.toString().trim()
            val password = passwordInput.text.toString()
            val referral = Codes.normalizeReferral(referralInput.text.toString())

            if (!isValid(username, email, password)) return@setOnClickListener
            if (!terms.isChecked) {
                toast("Please accept the Terms and Privacy Policy")
                return@setOnClickListener
            }

            setLoading(true)
            if (referral.isEmpty()) {
                createAccount(username, email, password, referrerUid = null)
            } else {
                // Check the friend's code first so a typo doesn't lose the bonus
                UserRepository.findReferrer(referral) { referrerUid, error ->
                    when {
                        error != null -> { setLoading(false); toast(error) }
                        referrerUid == null -> {
                            setLoading(false)
                            referralInput.error = "Code not found. Check it or leave this empty."
                        }
                        else -> createAccount(username, email, password, referrerUid)
                    }
                }
            }
        }

        findViewById<MaterialButton>(R.id.btnToLogin).setOnClickListener {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
    }

    private fun createAccount(username: String, email: String, password: String, referrerUid: String?) {
        UserRepository.register(username, email, password, referrerUid) { error ->
            setLoading(false)
            if (error == null) {
                if (referrerUid != null) toast("Welcome! +${PointsRules.REFERRAL_BONUS} eco-points from your friend's code")
                MainActivity.openFresh(this, MainActivity::class.java)
            } else {
                toast(error)
            }
        }
    }

    /** Shows an error under each bad field. Returns true only if all fields are OK. */
    private fun isValid(username: String, email: String, password: String): Boolean {
        val usernameError = Validation.usernameError(username)
        val emailError = Validation.emailError(email)
        val passwordError = Validation.passwordError(password)
        usernameInput.error = usernameError
        emailInput.error = emailError
        passwordInput.error = passwordError
        return usernameError == null && emailError == null && passwordError == null
    }

    /** Stops double taps while Firebase is working. */
    private fun setLoading(loading: Boolean) {
        registerButton.isEnabled = !loading
        registerButton.text = if (loading) "Creating account…" else "Create account"
    }
}
