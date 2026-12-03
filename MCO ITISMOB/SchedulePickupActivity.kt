package com.trashtotreasure.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.gms.maps.model.LatLng
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.firebase.firestore.FirebaseFirestore
import com.trashtotreasure.app.data.Draft
import com.trashtotreasure.app.data.Geocoding
import com.trashtotreasure.app.data.PickupInfo
import com.trashtotreasure.app.data.PickupSlots
import com.trashtotreasure.app.data.Route
import com.trashtotreasure.app.data.ServiceArea
import com.trashtotreasure.app.data.SubmissionRepository
import com.trashtotreasure.app.data.UserRepository
import com.trashtotreasure.app.notify.Notifications
import com.trashtotreasure.app.notify.PickupReminderWorker
import com.trashtotreasure.app.notify.StatusCheckWorker
import java.util.Date
import java.util.concurrent.Executors

/**
 * Step 4 of 4: book a home pickup.
 * Following our adviser's feedback, there is no courier (Lalamove / Grab) integration.
 * The user picks an address (map or typed), a date in the next 7 days and a time slot,
 * and the "pickup team" handles it. Saved to Firestore as submissions/{Draft.id}.
 */
class SchedulePickupActivity : AppCompatActivity() {

    private lateinit var addressLayout: TextInputLayout
    private lateinit var addressInput: TextInputEditText
    private lateinit var dateChips: ChipGroup
    private lateinit var timeChips: ChipGroup
    private lateinit var slotHint: TextView
    private lateinit var confirmButton: MaterialButton
    private lateinit var progress: LinearProgressIndicator

    private var days: List<PickupSlots.PickupDay> = emptyList()
    private var selectedDay = 0
    private var selectedSlot = -1

    /** Set when the address came from the map (cleared if the user edits the text). */
    private var pickedLat: Double? = null
    private var pickedLng: Double? = null
    private var pickedArea: String? = null
    private var settingAddress = false

    private var saving = false
    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var timeout: Runnable? = null

    private val pickLocation = registerForActivityResult(PickupMapActivity.PickLocation()) { picked ->
        if (picked == null) return@registerForActivityResult
        setAddress(picked.address)
        pickedLat = picked.lat
        pickedLng = picked.lng
        pickedArea = picked.area
        addressLayout.error = null
        addressLayout.helperText = "✓ ${picked.area} (from the map)"
    }

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* booking works either way */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_schedule_pickup)
        setupTopBar("Pickup", "4 of 4")

        if (!Draft.isReadyForPickup()) { // e.g. the app was restarted mid-flow
            toast("Please start the submission again")
            finish()
            return
        }

        addressLayout = findViewById(R.id.tilAddress)
        addressInput = findViewById(R.id.etAddress)
        dateChips = findViewById(R.id.chipsDate)
        timeChips = findViewById(R.id.chipsTime)
        slotHint = findViewById(R.id.tvSlotHint)
        confirmButton = findViewById(R.id.btnConfirm)
        progress = findViewById(R.id.progressBooking)

        savedInstanceState?.let {
            selectedDay = it.getInt(STATE_DAY)
            selectedSlot = it.getInt(STATE_SLOT, -1)
            if (it.containsKey(STATE_LAT)) {
                pickedLat = it.getDouble(STATE_LAT)
                pickedLng = it.getDouble(STATE_LNG)
                pickedArea = it.getString(STATE_AREA)
            }
        }

        // Summary
        findViewById<TextView>(R.id.tvSumItem).text = Draft.name
        findViewById<TextView>(R.id.tvSumRoute).text = Draft.route.label
        findViewById<TextView>(R.id.tvSumPoints).text = "+${Draft.route.points} eco-points"
        if (Draft.route == Route.RESALE && Draft.price != null) {
            findViewById<View>(R.id.rowPrice).visibility = View.VISIBLE
            findViewById<TextView>(R.id.tvSumPrice).text = "₱" + String.format("%,.2f", Draft.price)
        }
        findViewById<TextView>(R.id.tvAreaHint).text = "We pick up in ${ServiceArea.DESCRIPTION}."

        // Address: typed, from the map, or the user's saved profile address
        addressInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (settingAddress) return
                pickedLat = null // typed by hand: we'll look it up again on confirm
                pickedLng = null
                pickedArea = null
                addressLayout.error = null
                addressLayout.helperText = null
            }
        })
        if (savedInstanceState == null) prefillAddress()
        findViewById<View>(R.id.btnPickOnMap).setOnClickListener {
            val last = if (pickedLat != null && pickedLng != null) LatLng(pickedLat!!, pickedLng!!) else null
            pickLocation.launch(last)
        }

        buildDateChips()
        confirmButton.setOnClickListener { confirm() }
        askNotificationPermission()
    }

    override fun onResume() {
        super.onResume()
        if (!saving && days.isNotEmpty()) buildTimeChips() // time moves on: disable slots that just passed
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_DAY, selectedDay)
        outState.putInt(STATE_SLOT, selectedSlot)
        if (pickedLat != null && pickedLng != null) {
            outState.putDouble(STATE_LAT, pickedLat!!)
            outState.putDouble(STATE_LNG, pickedLng!!)
            outState.putString(STATE_AREA, pickedArea)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        timeout?.let { main.removeCallbacks(it) }
        io.shutdown()
    }

    private fun setAddress(text: String) {
        settingAddress = true
        addressInput.setText(text)
        addressInput.setSelection(addressInput.text?.length ?: 0)
        settingAddress = false
    }

    private fun prefillAddress() {
        val uid = UserRepository.currentUid ?: return
        FirebaseFirestore.getInstance().collection(UserRepository.USERS).document(uid).get()
            .addOnSuccessListener { doc ->
                val saved = doc.getString("address").orEmpty()
                if (saved.isNotBlank() && addressInput.text.isNullOrBlank()) setAddress(saved)
            }
    }

    // ---------- dates and time slots ----------

    private fun buildDateChips() {
        val now = Date()
        days = PickupSlots.nextDays(now)
        if (selectedDay !in days.indices || !PickupSlots.hasOpenSlot(days[selectedDay], now)) {
            // Start on the first day that still has a free slot (today after 3 PM -> tomorrow)
            selectedDay = days.indexOfFirst { PickupSlots.hasOpenSlot(it, now) }.coerceAtLeast(0)
        }
        dateChips.removeAllViews()
        days.forEachIndexed { i, day ->
            val chip = newChip(if (day.isToday) "Today · ${day.label.substringAfter(", ")}" else day.label)
            chip.isChecked = i == selectedDay
            chip.setOnClickListener {
                if (selectedDay != i) {
                    selectedDay = i
                    selectedSlot = -1
                    buildTimeChips()
                }
                chip.isChecked = true
            }
            dateChips.addView(chip)
        }
        buildTimeChips()
    }

    private fun buildTimeChips() {
        val now = Date()
        val day = days[selectedDay]
        timeChips.removeAllViews()
        if (selectedSlot >= 0 && PickupSlots.isPast(day, PickupSlots.TIME_SLOTS[selectedSlot], now)) selectedSlot = -1
        if (selectedSlot < 0) {
            selectedSlot = PickupSlots.TIME_SLOTS.indexOfFirst { !PickupSlots.isPast(day, it, now) }
        }
        PickupSlots.TIME_SLOTS.forEachIndexed { i, slot ->
            val past = PickupSlots.isPast(day, slot, now)
            val chip = newChip(slot.label)
            chip.isEnabled = !past
            chip.alpha = if (past) 0.4f else 1f
            chip.isChecked = i == selectedSlot
            chip.setOnClickListener {
                selectedSlot = i
                chip.isChecked = true
            }
            timeChips.addView(chip)
        }
        if (selectedSlot < 0) {
            slotHint.visibility = View.VISIBLE
            slotHint.text = "No more slots today. Pick another day."
        } else if (PickupSlots.TIME_SLOTS.any { PickupSlots.isPast(day, it, now) }) {
            slotHint.visibility = View.VISIBLE
            slotHint.text = "Greyed-out slots have already passed."
        } else {
            slotHint.visibility = View.GONE
        }
    }

    private fun newChip(text: String): Chip =
        (layoutInflater.inflate(R.layout.item_choice_chip, dateChips, false) as Chip).apply {
            id = View.generateViewId()
            this.text = text
        }

    // ---------- booking ----------

    private fun confirm() {
        if (saving) return
        val address = addressInput.text.toString().trim()
        if (address.length < 8) {
            addressLayout.error = "Enter your full pickup address or pick it on the map"
            return
        }
        val day = days[selectedDay]
        val slot = PickupSlots.TIME_SLOTS.getOrNull(selectedSlot)
        if (slot == null) {
            toast("Pick a time slot")
            return
        }
        if (PickupSlots.isPast(day, slot, Date())) {
            toast("That time slot just passed. Pick another one.")
            buildTimeChips()
            return
        }

        setLoading(true, "Checking your address…")
        val lat = pickedLat
        val lng = pickedLng
        val area = pickedArea
        if (lat != null && lng != null && area != null) {
            book(day, slot, address, lat, lng, area)
            return
        }

        // Typed address: look it up and check the service area
        val app = applicationContext
        io.execute {
            val found = Geocoding.forward(app, address)
            val foundArea = if (found != null) Geocoding.areaOf(found, null, null)
            else ServiceArea.areaFor(null, null, listOf(address)) // offline: check the text only
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                if (foundArea == null) {
                    setLoading(false)
                    addressLayout.error = "Sorry, we only pick up in ${ServiceArea.DESCRIPTION}. " +
                        "Include your city, or pick the spot on the map."
                    return@runOnUiThread
                }
                book(day, slot, address,
                    found?.takeIf { it.hasLatitude() }?.latitude,
                    found?.takeIf { it.hasLongitude() }?.longitude,
                    foundArea.label)
            }
        }
    }

    private fun book(
        day: PickupSlots.PickupDay, slot: PickupSlots.TimeSlot,
        address: String, lat: Double?, lng: Double?, area: String
    ) {
        setLoading(true, "Booking your pickup…")
        val notes = findViewById<TextInputEditText>(R.id.etNotes).text.toString().trim()
        val start = PickupSlots.slotStart(day, slot)
        val pickup = PickupInfo(day.label, slot.label, start, address, lat, lng, area, notes)
        val name = Draft.name
        val points = Draft.route.points

        // Firestore waits quietly while offline; don't leave the user staring at a spinner.
        var finished = false
        timeout = Runnable {
            if (!finished) {
                finished = true
                setLoading(false)
                toast("This is taking longer than usual. Check your internet and tap Confirm again.")
            }
        }.also { main.postDelayed(it, TIMEOUT_MS) }

        SubmissionRepository.create(pickup) { id, error ->
            timeout?.let { main.removeCallbacks(it) }
            if (isFinishing || isDestroyed) return@create
            if (id == null) {
                finished = true
                setLoading(false)
                toast(error ?: "Couldn't book the pickup. Try again.")
                return@create
            }
            // Saved (a retry after the timeout writes the same document, so no duplicates)
            finished = true
            PickupReminderWorker.schedule(this, id, name, day.label, slot.label, start)
            StatusCheckWorker.schedule(this)
            Draft.reset()

            startActivity(
                SuccessActivity.intent(
                    this,
                    title = "Pickup booked!",
                    message = "We'll pick up your item on ${day.label}, ${slot.label} at $address.",
                    badge = "+$points eco-points once processed",
                    primaryLabel = "Track my item",
                    primaryTab = R.id.nav_activity
                )
            )
            finish()
        }
    }

    private fun setLoading(loading: Boolean, label: String = "Confirm pickup") {
        saving = loading
        confirmButton.isEnabled = !loading
        confirmButton.text = if (loading) label else "Confirm pickup"
        progress.visibility = if (loading) View.VISIBLE else View.GONE
        addressInput.isEnabled = !loading
        findViewById<View>(R.id.btnPickOnMap).isEnabled = !loading
    }

    private fun askNotificationPermission() {
        Notifications.ensureChannel(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    companion object {
        private const val TIMEOUT_MS = 20_000L
        private const val STATE_DAY = "day"
        private const val STATE_SLOT = "slot"
        private const val STATE_LAT = "lat"
        private const val STATE_LNG = "lng"
        private const val STATE_AREA = "area"
    }
}
