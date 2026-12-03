package com.trashtotreasure.app

import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.trashtotreasure.app.data.UserRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class HelpActivity : AppCompatActivity() {

    private val faqs = listOf(
        "Is pickup free?" to "Yes. Pickups are free in the prototype.",
        "How do eco-points work?" to "You can earn points for completed processing and marketplace purchases. Redeem them for demo vouchers under Rewards.",
        "Can I cancel a pickup?" to "Yes. Go to Activity, open the item, and tap Cancel pickup while it is still pending.",
        "Where do my items go?" to "To partner recyclers, resellers, charities and upcycling workshops."
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_help)
        setupTopBar("Help")

        // FAQ rows: tap a question to show / hide the answer
        val container = findViewById<LinearLayout>(R.id.faqContainer)
        for ((question, answer) in faqs) {
            val row = layoutInflater.inflate(R.layout.item_faq, container, false)
            val answerView = row.findViewById<TextView>(R.id.tvAnswer)
            row.findViewById<TextView>(R.id.tvQuestion).text = question
            answerView.text = answer
            row.setOnClickListener {
                answerView.visibility =
                    if (answerView.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            }
            container.addView(row)
        }

        findViewById<View>(R.id.btnContact).setOnClickListener {
            openSupportForm()
        }
    }

    private fun openSupportForm() {
        val uid = UserRepository.currentUid ?: return
        val form = layoutInflater.inflate(R.layout.dialog_support_ticket, null)
        val message = form.findViewById<EditText>(R.id.etSupportMessage)
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle("Contact support")
            .setView(form)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Send", null)
            .show()
        val send = dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE)
        val cancel = dialog.getButton(android.content.DialogInterface.BUTTON_NEGATIVE)
        val db = FirebaseFirestore.getInstance()
        val user = db.collection(UserRepository.USERS).document(uid)
        val ticket = db.collection("supportTickets").document()
        send.setOnClickListener {
            val text = message.text.toString().trim()
            if (text.isEmpty()) {
                message.error = "Describe what you need help with"
                return@setOnClickListener
            }
            send.isEnabled = false
            send.text = "Sending…"
            message.isEnabled = false
            dialog.setCancelable(false)
            cancel.isEnabled = false
            lifecycleScope.launch {
                try {
                    db.runTransaction { tx ->
                        check(tx.get(user).exists()) { "Your profile is unavailable." }
                        tx.set(ticket, mapOf(
                            "userId" to uid,
                            "message" to text,
                            "status" to "Open",
                            "createdAt" to FieldValue.serverTimestamp()
                        ))
                        Unit
                    }.await()
                    dialog.dismiss()
                    toast("Support ticket sent. Reference: ${ticket.id}")
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    message.isEnabled = true
                    message.error = "Couldn't send your ticket. Try again."
                    send.text = "Send"
                    send.isEnabled = true
                    dialog.setCancelable(true)
                    cancel.isEnabled = true
                }
            }
        }
    }
}
