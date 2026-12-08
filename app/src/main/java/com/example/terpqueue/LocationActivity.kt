package com.example.terpqueue

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.terpqueue.model.CampusLocation
import com.example.terpqueue.model.CrowdReport
import com.example.terpqueue.model.TerpQueueModel

/**
 * Controller for one location's details: description, crowd estimate,
 * recent reports, and buttons to report or get directions.
 */
class LocationActivity : AppCompatActivity(), TerpQueueModel.DataListener {

    private lateinit var model: TerpQueueModel
    private lateinit var location: CampusLocation

    private lateinit var estimatePercentText: TextView
    private lateinit var estimateLabelText: TextView
    private lateinit var estimateProgressBar: ProgressBar
    private lateinit var estimateDetailText: TextView
    private lateinit var reportList: LinearLayout
    private lateinit var noReportsText: TextView
    private lateinit var statusBanner: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(MainActivity.LIGHT_SYSTEM_BARS, MainActivity.LIGHT_SYSTEM_BARS)
        setContentView(R.layout.activity_location)
        MainActivity.applySystemBarPadding(findViewById(R.id.main))

        model = MainActivity.getModel(this)

        // Read the location id that MainActivity put in the Intent
        val locationId: String? = intent.getStringExtra(MainActivity.EXTRA_LOCATION_ID)
        var foundLocation: CampusLocation? = null
        if (locationId != null) {
            foundLocation = model.getLocation(locationId)
        }
        if (foundLocation == null) {
            finish() // Should not happen, but never show a screen with no data
            return
        }
        location = foundLocation

        estimatePercentText = findViewById(R.id.estimatePercentText)
        estimateLabelText = findViewById(R.id.estimateLabelText)
        estimateProgressBar = findViewById(R.id.estimateProgressBar)
        estimateDetailText = findViewById(R.id.estimateDetailText)
        reportList = findViewById(R.id.reportList)
        noReportsText = findViewById(R.id.noReportsText)
        statusBanner = findViewById(R.id.statusBanner)

        val nameText: TextView = findViewById(R.id.nameText)
        val categoryText: TextView = findViewById(R.id.categoryText)
        val descriptionText: TextView = findViewById(R.id.descriptionText)
        nameText.text = location.name
        categoryText.text = location.category
        descriptionText.text = location.description

        val backButton: ImageButton = findViewById(R.id.backButton)
        backButton.setOnClickListener { finish() }

        val reportButton: Button = findViewById(R.id.reportButton)
        reportButton.setOnClickListener {
            val reportIntent: Intent = Intent(this, ReportActivity::class.java)
            reportIntent.putExtra(MainActivity.EXTRA_LOCATION_ID, location.id)
            startActivity(reportIntent)
        }

        val directionsButton: Button = findViewById(R.id.directionsButton)
        directionsButton.setOnClickListener { openDirections() }
    }

    /** Refresh every time we come back, e.g. right after submitting a report. */
    override fun onResume() {
        super.onResume()
        model.setDataListener(this)
        updateView()
    }

    /** Stop listening when the screen is hidden, so the Model does not keep this Activity. */
    override fun onPause() {
        super.onPause()
        model.removeDataListener(this)
    }

    /** Called by the Model when reports change in Firebase (e.g. another phone reported). */
    override fun onDataChanged() {
        updateView()
    }

    private fun updateView() {
        val currentTime: Long = model.getCurrentTime()
        MainActivity.updateStatusBanner(statusBanner, model)
        showCrowdEstimate(currentTime)
        showRecentReports(currentTime)
    }

    private fun showCrowdEstimate(currentTime: Long) {
        val averageLevel: Int = model.getAverageCrowdLevel(location.id, currentTime)
        val color: Int = ContextCompat.getColor(this, MainActivity.getCrowdColorId(averageLevel))
        estimatePercentText.setTextColor(color)
        estimateLabelText.setTextColor(color)
        estimateProgressBar.progressTintList = ColorStateList.valueOf(color)
        estimateLabelText.text = model.getCrowdLabel(averageLevel)

        if (averageLevel == TerpQueueModel.NO_REPORTS) {
            estimatePercentText.text = getString(R.string.no_level)
            estimateProgressBar.progress = 0
            estimateDetailText.text = getString(R.string.be_first_to_report)
        } else {
            val reportCount: Int = model.getRecentReports(location.id, currentTime).size
            estimatePercentText.text = getString(R.string.percent_format, averageLevel)
            estimateProgressBar.progress = averageLevel
            estimateDetailText.text = resources.getQuantityString(
                R.plurals.based_on_reports, reportCount, reportCount
            )
        }
    }

    private fun showRecentReports(currentTime: Long) {
        reportList.removeAllViews()
        val recentReports: ArrayList<CrowdReport> = model.getRecentReports(location.id, currentTime)

        if (recentReports.size == 0) {
            noReportsText.visibility = View.VISIBLE
            return
        }
        noReportsText.visibility = View.GONE

        for (report in recentReports) {
            val reportView: View = layoutInflater.inflate(R.layout.item_report, reportList, false)
            fillReportView(reportView, report, currentTime)
            reportList.addView(reportView)
        }
    }

    private fun fillReportView(reportView: View, report: CrowdReport, currentTime: Long) {
        val percentText: TextView = reportView.findViewById(R.id.reportPercentText)
        val labelText: TextView = reportView.findViewById(R.id.reportLabelText)
        val timeText: TextView = reportView.findViewById(R.id.reportTimeText)
        val commentText: TextView = reportView.findViewById(R.id.reportCommentText)

        val color: Int = ContextCompat.getColor(this, MainActivity.getCrowdColorId(report.crowdLevel))
        percentText.text = getString(R.string.percent_format, report.crowdLevel)
        percentText.setTextColor(color)
        labelText.text = model.getCrowdLabel(report.crowdLevel)

        val minutesAgo: Long = (currentTime - report.timestamp) / 60000
        if (minutesAgo < 1) {
            timeText.text = getString(R.string.just_now)
        } else {
            timeText.text = getString(R.string.minutes_ago, minutesAgo)
        }

        if (report.comment.isEmpty()) {
            commentText.visibility = View.GONE
        } else {
            commentText.visibility = View.VISIBLE
            commentText.text = report.comment
        }
    }

    /**
     * Implicit Intent: we ask Android for "any app that can show this map
     * location" instead of naming a specific app. If no maps app is installed,
     * startActivity throws ActivityNotFoundException, so we show a message.
     */
    private fun openDirections() {
        val coordinates: String = location.latitude.toString() + "," + location.longitude
        val mapAddress: String = "geo:" + coordinates + "?q=" + coordinates +
                "(" + Uri.encode(location.name) + ")"
        val mapIntent: Intent = Intent(Intent.ACTION_VIEW, Uri.parse(mapAddress))
        try {
            startActivity(mapIntent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_maps_app, Toast.LENGTH_SHORT).show()
        }
    }
}
