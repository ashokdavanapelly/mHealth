package com.example.mhealth

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class NotificationsActivity : AppCompatActivity() {

    private lateinit var database: AppDatabase

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_notifications)

        database = AppDatabase.getDatabase(this)
        setupAlertsList()
        setupNavigation()
    }

    private fun setupAlertsList() {
        val recyclerView = findViewById<RecyclerView>(R.id.rv_alerts)
        recyclerView.layoutManager = LinearLayoutManager(this)

        lifecycleScope.launch {
            database.alertDao().getAllAlerts().collectLatest { alerts ->
                // If database is empty, we can show a placeholder or dummy data
                if (alerts.isEmpty()) {
                    val dummyAlerts = listOf(
                        Alert(
                            type = AlertType.FALL_DETECTED,
                            title = "FALL DETECTED!",
                            message = "This is a sample fall alert. Real alerts will appear here if a fall is detected.",
                            timeAgo = "Sample"
                        )
                    )
                    recyclerView.adapter = AlertAdapter(dummyAlerts)
                } else {
                    recyclerView.adapter = AlertAdapter(alerts)
                }
            }
        }
    }

    private fun setupNavigation() {
        val navHome = findViewById<LinearLayout>(R.id.navHome)
        val navHistory = findViewById<LinearLayout>(R.id.navHistory)
        val navNotifications = findViewById<LinearLayout>(R.id.navNotifications)
        val navProfile = findViewById<LinearLayout>(R.id.navProfile)

        // Highlight Notifications (Alerts) tab
        findViewById<ImageView>(R.id.ivNotifications).setColorFilter(Color.parseColor("#004D40"))
        findViewById<TextView>(R.id.tvNotifications).setTextColor(Color.parseColor("#004D40"))

        navHome.setOnClickListener {
            val intent = Intent(this, DashboardActivity::class.java)
            intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
            startActivity(intent)
            finish()
            overridePendingTransition(0, 0)
        }

        navHistory.setOnClickListener {
            val intent = Intent(this, HistoryActivity::class.java)
            intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
            startActivity(intent)
            finish()
            overridePendingTransition(0, 0)
        }

        navNotifications.setOnClickListener {
            // Already on Notifications
        }

        navProfile.setOnClickListener {
            val intent = Intent(this, ProfileActivity::class.java)
            intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
            startActivity(intent)
            finish()
            overridePendingTransition(0, 0)
        }
    }

    override fun onBackPressed() {
        val intent = Intent(this, DashboardActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
        startActivity(intent)
        finish()
        overridePendingTransition(0, 0)
    }
}
