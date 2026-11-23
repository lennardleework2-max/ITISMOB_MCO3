package com.trashtotreasure.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.trashtotreasure.app.fragment.ActivityFragment
import com.trashtotreasure.app.fragment.HomeFragment
import com.trashtotreasure.app.fragment.ProfileFragment
import com.trashtotreasure.app.fragment.ShopFragment

/** Hosts the 4 main tabs. The middle "Submit" tab opens the submission flow. */
class MainActivity : AppCompatActivity() {

    private lateinit var nav: BottomNavigationView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        nav = findViewById(R.id.bottomNav)
        nav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> { show(HomeFragment()); true }
                R.id.nav_shop -> { show(ShopFragment()); true }
                R.id.nav_submit -> {
                    startActivity(Intent(this, SubmitItemActivity::class.java))
                    false // keep the current tab highlighted
                }
                R.id.nav_activity -> { show(ActivityFragment()); true }
                R.id.nav_profile -> { show(ProfileFragment()); true }
                else -> false
            }
        }
        nav.setOnItemReselectedListener { /* ignore */ }

        if (savedInstanceState == null) {
            val tab = intent.getIntExtra(EXTRA_TAB, R.id.nav_home)
            if (tab == R.id.nav_home) show(HomeFragment()) else nav.selectedItemId = tab
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val tab = intent.getIntExtra(EXTRA_TAB, -1)
        if (tab != -1) selectTab(tab)
    }

    fun selectTab(id: Int) {
        if (nav.selectedItemId == id) {
            // Re-show to refresh data (e.g., after a new submission)
            when (id) {
                R.id.nav_home -> show(HomeFragment())
                R.id.nav_shop -> show(ShopFragment())
                R.id.nav_activity -> show(ActivityFragment())
                R.id.nav_profile -> show(ProfileFragment())
            }
        } else {
            nav.selectedItemId = id
        }
    }

    private fun show(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.container, fragment)
            .commit()
    }

    companion object {
        const val EXTRA_TAB = "tab"

        /** Opens the main screen on a given tab and clears the back stack above it. */
        fun open(context: Context, tab: Int = R.id.nav_home) {
            val intent = Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_TAB, tab)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            context.startActivity(intent)
        }

        /** Used after login / logout so Back doesn't return to auth screens. */
        fun openFresh(context: Context, target: Class<*>) {
            val intent = Intent(context, target)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            context.startActivity(intent)
        }
    }
}
