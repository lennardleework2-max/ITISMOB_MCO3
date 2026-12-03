package com.trashtotreasure.app

import android.app.Application
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.MutableLiveData
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.trashtotreasure.app.ai.AiResult
import com.trashtotreasure.app.ai.AiRules
import com.trashtotreasure.app.ai.CheckStatus
import com.trashtotreasure.app.ai.PhotoChecker
import com.trashtotreasure.app.data.Draft
import com.trashtotreasure.app.data.PhotoUploader
import com.trashtotreasure.app.data.UserRepository

/**
 * Step 2 of 4: AI check.
 * 1. ML Kit Image Labeling + blur check on every photo (on device).
 * 2. If nothing failed, the photos are uploaded to Firebase Storage.
 * A failed check blocks Continue and asks for a retake.
 */
class ValidationActivity : AppCompatActivity() {

    private val vm: ValidationViewModel by viewModels()

    private lateinit var titleView: TextView
    private lateinit var subtitle: TextView
    private lateinit var progress: LinearProgressIndicator
    private lateinit var checks: LinearLayout
    private lateinit var resultCard: View
    private lateinit var note: TextView
    private lateinit var headerCircle: View
    private lateinit var headerIcon: ImageView
    private lateinit var continueButton: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_validation)
        setupTopBar("AI check", "2 of 4")

        if (Draft.photoSlots().size < Draft.MIN_PHOTOS) { // e.g. app was restarted mid-flow
            toast("Please add your photos again")
            finish()
            return
        }

        titleView = findViewById(R.id.tvTitle)
        subtitle = findViewById(R.id.tvSubtitle)
        progress = findViewById(R.id.progress)
        checks = findViewById(R.id.checksContainer)
        resultCard = findViewById(R.id.resultCard)
        note = findViewById(R.id.tvNote)
        headerCircle = findViewById(R.id.sparkleCircle)
        headerIcon = findViewById(R.id.ivSparkle)
        continueButton = findViewById(R.id.btnContinue)

        findViewById<View>(R.id.btnRetake).setOnClickListener { finish() }
        vm.state.observe(this) { render(it) }
        vm.start()
    }

    private fun render(state: ValidationViewModel.State) {
        when (state) {
            is ValidationViewModel.State.Checking -> {
                header("Checking your photos…", "Our AI is looking at your photos and details.",
                    R.drawable.ic_sparkle, R.color.primary, R.color.mint)
                showProgress(null)
                checks.visibility = View.GONE
                resultCard.visibility = View.GONE
                button("Checking…", enabled = false) {}
            }
            is ValidationViewModel.State.Uploading -> {
                showResult(state.result)
                subtitle.text = "Uploading photos (${state.done} of ${state.total})…"
                showProgress(PhotoUploader.percent(state.done, state.total))
                button("Uploading photos…", enabled = false) {}
            }
            is ValidationViewModel.State.Ready -> {
                showResult(state.result)
                progress.visibility = View.GONE
                button("Choose a route", enabled = true) {
                    Draft.route = Draft.suggestedRoute()
                    startActivity(Intent(this, RouteActivity::class.java))
                }
            }
            is ValidationViewModel.State.NeedsRetake -> {
                showResult(state.result)
                progress.visibility = View.GONE
                button("Retake photos", enabled = true) { finish() }
            }
            is ValidationViewModel.State.Error -> {
                state.result?.let { showResult(it) }
                progress.visibility = View.GONE
                subtitle.text = state.message
                subtitle.setTextColor(color(R.color.error))
                button("Try again", enabled = true) { vm.retry() }
            }
        }
    }

    private fun showResult(result: AiResult) {
        subtitle.setTextColor(color(R.color.muted))
        when {
            !result.passed -> header("Please retake some photos",
                "One or more checks failed. Fix them to continue.",
                R.drawable.ic_warning, R.color.error, R.color.amber_soft)
            result.allPass -> header("Looks good!", "Our AI checked your photos and details.",
                R.drawable.ic_check, R.color.primary, R.color.mint)
            else -> header("Good to go, with notes", "You can continue, but check the notes below.",
                R.drawable.ic_info, R.color.amber, R.color.amber_soft)
        }

        checks.visibility = View.VISIBLE
        checks.removeAllViews()
        for (check in result.checks) {
            val row = layoutInflater.inflate(R.layout.item_check, checks, false)
            val (icon, tint) = when (check.status) {
                CheckStatus.PASS -> R.drawable.ic_check_circle to R.color.primary
                CheckStatus.WARN -> R.drawable.ic_info to R.color.amber
                CheckStatus.FAIL -> R.drawable.ic_warning to R.color.error
            }
            row.findViewById<ImageView>(R.id.ivStatus).apply {
                setImageResource(icon)
                imageTintList = ColorStateList.valueOf(color(tint))
            }
            row.findViewById<TextView>(R.id.tvTitle).text = check.title
            row.findViewById<TextView>(R.id.tvBadge).apply {
                text = when (check.status) {
                    CheckStatus.PASS -> "Pass"
                    CheckStatus.WARN -> "Warning"
                    CheckStatus.FAIL -> "Failed"
                }
                setTextColor(color(tint))
            }
            row.findViewById<TextView>(R.id.tvSub).apply {
                text = check.detail
                setTextColor(color(if (check.status == CheckStatus.FAIL) R.color.error else R.color.muted))
            }
            checks.addView(row)
        }

        if (result.passed) {
            resultCard.visibility = View.VISIBLE
            val top = result.labels.take(3).joinToString(", ") { it.text }
            note.text = "We suggest: ${Draft.suggestedRoute().label}. ${Draft.suggestionReason()}" +
                (if (top.isNotEmpty()) "\nAI saw: $top." else "") +
                "\nYou can still pick another route."
        } else {
            resultCard.visibility = View.GONE
        }
    }

    private fun header(t: String, sub: String, icon: Int, tint: Int, bg: Int) {
        titleView.text = t
        subtitle.text = sub
        headerIcon.setImageResource(icon)
        headerIcon.imageTintList = ColorStateList.valueOf(color(tint))
        headerCircle.backgroundTintList = ColorStateList.valueOf(color(bg))
    }

    private fun showProgress(percent: Int?) {
        val indeterminate = percent == null
        if (progress.isIndeterminate != indeterminate) {
            // Material doesn't allow switching to indeterminate while visible
            progress.visibility = View.GONE
            progress.isIndeterminate = indeterminate
        }
        if (percent != null) progress.setProgressCompat(percent, true)
        progress.visibility = View.VISIBLE
    }

    private fun button(text: String, enabled: Boolean, onClick: () -> Unit) {
        continueButton.text = text
        continueButton.isEnabled = enabled
        continueButton.setOnClickListener { onClick() }
    }
}

/** Keeps the check and upload running when the screen rotates. */
class ValidationViewModel(app: Application) : AndroidViewModel(app) {

    sealed class State {
        object Checking : State()
        data class Uploading(val done: Int, val total: Int, val result: AiResult) : State()
        data class Ready(val result: AiResult) : State()
        data class NeedsRetake(val result: AiResult) : State()
        data class Error(val message: String, val result: AiResult?) : State()
    }

    val state = MutableLiveData<State>()
    private var started = false

    fun start() {
        if (started) return
        started = true
        run()
    }

    fun retry() = run()

    private fun run() {
        val existing = Draft.aiResult
        if (existing != null) { // already checked (user came back from the route screen)
            if (!existing.passed) state.value = State.NeedsRetake(existing)
            else if (Draft.photoUrls.size == Draft.photoSlots().size) state.value = State.Ready(existing)
            else upload(existing)
            return
        }

        state.value = State.Checking
        PhotoChecker.analyze(getApplication(), Draft.photoFiles()) { outcome ->
            outcome.onSuccess { analysis ->
                val result = AiRules.evaluate(
                    Draft.isFashion, Draft.category, analysis.labelsPerPhoto, analysis.blurScores
                )
                Draft.aiResult = result
                Draft.aiCheckedFor = Draft.checkKey()
                // Mark blurry photos on the submit screen (photo index -> slot number)
                val slots = Draft.photoSlots()
                Draft.retakeSlots.clear()
                result.blurryPhotos.forEach { i -> slots.getOrNull(i)?.let { Draft.retakeSlots.add(it) } }

                if (result.passed) upload(result) else state.value = State.NeedsRetake(result)
            }.onFailure { e ->
                state.value = State.Error("The AI check couldn't run: ${e.localizedMessage ?: "unknown error"}", null)
            }
        }
    }

    private fun upload(result: AiResult) {
        val uid = UserRepository.currentUid
        if (uid == null) {
            state.value = State.Error("Please log in again to upload your photos.", result)
            return
        }
        val files = Draft.photoFiles()
        state.value = State.Uploading(0, files.size, result)
        PhotoUploader.upload(uid, Draft.id, files,
            onProgress = { done, total -> state.value = State.Uploading(done, total, result) }
        ) { urls, error ->
            if (urls != null) {
                Draft.photoUrls = urls
                state.value = State.Ready(result)
            } else {
                state.value = State.Error(error ?: "Couldn't upload the photos.", result)
            }
        }
    }
}
