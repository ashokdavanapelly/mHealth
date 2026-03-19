package com.example.mhealth

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.google.android.material.chip.ChipGroup
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HistoryActivity : AppCompatActivity() {

    private lateinit var lineChart: LineChart
    private lateinit var chipGroup: ChipGroup
    private lateinit var tvChartTitle: TextView
    private lateinit var tvAvg: TextView
    private lateinit var tvMax: TextView
    private lateinit var tvMin: TextView
    
    private lateinit var rvHistoryRecords: RecyclerView
    private lateinit var historyAdapter: HistoryAdapter
    private val recordsList = ArrayList<HistoryRecord>()

    private lateinit var database: AppDatabase
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_history)

        database = AppDatabase.getDatabase(this)
        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        lineChart = findViewById(R.id.line_chart)
        chipGroup = findViewById(R.id.chip_group_metrics)
        tvChartTitle = findViewById(R.id.tv_chart_title)
        tvAvg = findViewById(R.id.tv_avg)
        tvMax = findViewById(R.id.tv_max)
        tvMin = findViewById(R.id.tv_min)
        rvHistoryRecords = findViewById(R.id.rv_history_records)

        setupChartAppearance()
        rvHistoryRecords.layoutManager = LinearLayoutManager(this)
        historyAdapter = HistoryAdapter(recordsList)
        rvHistoryRecords.adapter = historyAdapter

        setupChipListeners()
        setupNavigation()

        // Sync from cloud first, then load
        syncHistoryFromFirestore()
    }

    private fun syncHistoryFromFirestore() {
        val user = auth.currentUser ?: run {
            loadDataForMetric(RecordType.HEART_RATE)
            return
        }

        db.collection("users").document(user.uid)
            .collection("history")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(50)
            .get()
            .addOnSuccessListener { documents ->
                lifecycleScope.launch(Dispatchers.IO) {
                    val localDao = database.historyDao()
                    // Simple check: if local is empty, populate from cloud
                    // In a complex app, you'd compare timestamps to avoid duplicates
                    val currentCount = localDao.getRecordsByType(RecordType.HEART_RATE).size + 
                                       localDao.getRecordsByType(RecordType.SPO2).size +
                                       localDao.getRecordsByType(RecordType.STEPS).size
                    
                    if (currentCount < documents.size()) {
                        for (doc in documents) {
                            try {
                                val type = RecordType.valueOf(doc.getString("type") ?: "")
                                val time = doc.getString("time") ?: ""
                                val value = doc.getString("value") ?: ""
                                
                                // Check if already exists by time/value to prevent duplicates on every open
                                // This is a simple version
                                localDao.insertRecord(HistoryRecord(type, time, value))
                            } catch (e: Exception) {
                                Log.e("HistorySync", "Error parsing doc", e)
                            }
                        }
                    }
                    
                    withContext(Dispatchers.Main) {
                        loadDataForMetric(RecordType.HEART_RATE)
                    }
                }
            }
            .addOnFailureListener {
                loadDataForMetric(RecordType.HEART_RATE)
            }
    }

    private fun setupNavigation() {
        val navHome = findViewById<LinearLayout>(R.id.navHome)
        val navHistory = findViewById<LinearLayout>(R.id.navHistory)
        val navNotifications = findViewById<LinearLayout>(R.id.navNotifications)
        val navProfile = findViewById<LinearLayout>(R.id.navProfile)

        findViewById<ImageView>(R.id.ivHistory).setColorFilter(Color.parseColor("#004D40"))
        findViewById<TextView>(R.id.tvHistory).setTextColor(Color.parseColor("#004D40"))

        navHome.setOnClickListener {
            val intent = Intent(this, DashboardActivity::class.java)
            intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
            startActivity(intent)
            finish()
            overridePendingTransition(0, 0)
        }

        navHistory.setOnClickListener {
            rvHistoryRecords.smoothScrollToPosition(0)
        }

        navNotifications.setOnClickListener {
            val intent = Intent(this, NotificationsActivity::class.java)
            intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
            startActivity(intent)
            finish()
            overridePendingTransition(0, 0)
        }

        navProfile.setOnClickListener {
            val intent = Intent(this, ProfileActivity::class.java)
            intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
            startActivity(intent)
            finish()
            overridePendingTransition(0, 0)
        }
    }

    private fun setupChipListeners() {
        chipGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            if (checkedIds.isEmpty()) return@setOnCheckedStateChangeListener
            when (checkedIds.first()) {
                R.id.chip_heart_rate -> loadDataForMetric(RecordType.HEART_RATE)
                R.id.chip_steps -> loadDataForMetric(RecordType.STEPS)
                R.id.chip_spo2 -> loadDataForMetric(RecordType.SPO2)
            }
        }
    }

    private fun loadDataForMetric(type: RecordType) {
        when (type) {
            RecordType.HEART_RATE -> tvChartTitle.text = "Heart Rate Trends"
            RecordType.STEPS -> tvChartTitle.text = "Step Trends"
            RecordType.SPO2 -> tvChartTitle.text = "SpO2 Trends"
        }

        lifecycleScope.launch(Dispatchers.IO) {
            val savedRecords = database.historyDao().getRecordsByType(type)
            val chartEntries = ArrayList<Entry>()
            var sum = 0f
            var max = Float.MIN_VALUE
            var min = Float.MAX_VALUE

            // Filter duplicates that might have come from sync
            val uniqueRecords = savedRecords.distinctBy { it.time + it.value + it.type }

            uniqueRecords.reversed().forEachIndexed { index, record ->
                val numericValue = record.value.replace(Regex("[^0-9.]"), "").toFloatOrNull() ?: 0f
                chartEntries.add(Entry(index.toFloat(), numericValue))
                sum += numericValue
                if (numericValue > max) max = numericValue
                if (numericValue < min) min = numericValue
            }

            withContext(Dispatchers.Main) {
                recordsList.clear()
                recordsList.addAll(uniqueRecords)
                historyAdapter.notifyDataSetChanged()

                if (uniqueRecords.isNotEmpty()) {
                    val avg = sum / uniqueRecords.size
                    val unit = when(type) {
                        RecordType.HEART_RATE -> " BPM"
                        RecordType.SPO2 -> "%"
                        RecordType.STEPS -> ""
                    }
                    tvAvg.text = "Avg: ${avg.toInt()}$unit"
                    tvMax.text = "Max: ${max.toInt()}$unit"
                    tvMin.text = "Min: ${min.toInt()}$unit"
                    updateChart(chartEntries, type.name)
                } else {
                    tvAvg.text = "Avg: --"
                    tvMax.text = "Max: --"
                    tvMin.text = "Min: --"
                    lineChart.clear()
                    lineChart.invalidate()
                }
            }
        }
    }

    private fun updateChart(entries: ArrayList<Entry>, label: String) {
        val dataSet = LineDataSet(entries, label).apply {
            color = Color.parseColor("#004D40")
            lineWidth = 3f
            mode = LineDataSet.Mode.CUBIC_BEZIER
            setDrawCircles(true)
            circleRadius = 4f
            setCircleColor(Color.parseColor("#004D40"))
            setDrawCircleHole(true)
            circleHoleColor = Color.WHITE
            setDrawValues(false)
            setDrawFilled(true)
            fillDrawable = ContextCompat.getDrawable(this@HistoryActivity, R.drawable.fade_teal)
        }

        lineChart.data = LineData(dataSet)
        lineChart.invalidate()
        lineChart.animateX(800)
    }

    private fun setupChartAppearance() {
        lineChart.apply {
            description.isEnabled = false
            legend.isEnabled = false
            setTouchEnabled(true)
            isDragEnabled = true
            setScaleEnabled(false)
            setDrawGridBackground(false)

            xAxis.apply {
                position = XAxis.XAxisPosition.BOTTOM
                setDrawGridLines(false)
                setDrawAxisLine(false)
                textColor = Color.parseColor("#7A7A7A")
            }

            axisLeft.apply {
                setDrawGridLines(true)
                gridColor = Color.parseColor("#E3E3E3")
                setDrawAxisLine(false)
                textColor = Color.parseColor("#7A7A7A")
            }

            axisRight.isEnabled = false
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
