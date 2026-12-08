package com.example.terpqueue

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.terpqueue.model.CampusLocation
import com.example.terpqueue.model.TerpQueueModel

/**
 * Controller for submitting a crowd report.
 * The user picks a level with a SeekBar (0-100) and can add a comment.
 */
class ReportActivity : AppCompatActivity() {

    private lateinit var model: TerpQueueModel
    private lateinit var locationId: String

    private lateinit var crowdSeekBar: SeekBar
    private lateinit var levelPercentText: TextView
    private lateinit var levelLabelText: TextView
    private lateinit var commentEditText: EditText
    private lateinit var submitButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(MainActivity.LIGHT_SYSTEM_BARS, MainActivity.LIGHT_SYSTEM_BARS)
        setContentView(R.layout.activity_report)
        MainActivity.applySystemBarPadding(findViewById(R.id.main))

        model = MainActivity.getModel(this)

        val idFromIntent: String? = intent.getStringExtra(MainActivity.EXTRA_LOCATION_ID)
        var location: CampusLocation? = null
        if (idFromIntent != null) {
            location = model.getLocation(idFromIntent)
        }
        if (location == null) {
            finish()
            return
        }
        locationId = location.id

        crowdSeekBar = findViewById(R.id.crowdSeekBar)
        levelPercentText = findViewById(R.id.levelPercentText)
        levelLabelText = findViewById(R.id.levelLabelText)
        commentEditText = findViewById(R.id.commentEditText)

        val nameText: TextView = findViewById(R.id.reportLocationNameText)
        nameText.text = location.name

        val backButton: ImageButton = findViewById(R.id.backButton)
        backButton.setOnClickListener { finish() }

        submitButton = findViewById(R.id.submitButton)
        submitButton.setOnClickListener(SubmitHandler())

        crowdSeekBar.setOnSeekBarChangeListener(CrowdLevelListener())

        // Show the starting value (Android restores the SeekBar position after rotation)
        updateLevelDisplay(crowdSeekBar.progress)
    }

    /**
     * SeekBar listener: every time the user drags the bar, update the
     * percentage, the Low/Moderate/High label, and the colors.
     */
    inner class CrowdLevelListener : SeekBar.OnSeekBarChangeListener {

        override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
            updateLevelDisplay(progress)
        }

        override fun onStartTrackingTouch(seekBar: SeekBar) {
            // Not needed
        }

        override fun onStopTrackingTouch(seekBar: SeekBar) {
            // Not needed
        }
    }

    /** Submit button listener. */
    inner class SubmitHandler : View.OnClickListener {

        override fun onClick(view: View) {
            submitReport()
        }
    }

    private fun updateLevelDisplay(level: Int) {
        val color: Int = ContextCompat.getColor(this, MainActivity.getCrowdColorId(level))
        levelPercentText.text = getString(R.string.percent_format, level)
        levelPercentText.setTextColor(color)
        levelLabelText.text = model.getCrowdLabel(level)
        levelLabelText.setTextColor(color)
        crowdSeekBar.progressTintList = ColorStateList.valueOf(color)
        crowdSeekBar.thumbTintList = ColorStateList.valueOf(color)
    }

    private fun submitReport() {
        val level: Int = crowdSeekBar.progress
        val comment: String = commentEditText.text.toString()

        // Disable the button so the report cannot be sent twice while we wait
        submitButton.isEnabled = false
        submitButton.setText(R.string.submitting)

        model.submitReport(locationId, level, comment, SubmitResultHandler())
    }

    /**
     * Called by the Model when Firebase has accepted or rejected the report
     * (or right away if we are offline). We only say "submitted" on success.
     */
    inner class SubmitResultHandler : TerpQueueModel.SubmitListener {

        override fun onSubmitFinished(result: Int) {
            // The user may have left this screen while we were waiting
            if (isFinishing || isDestroyed) {
                return
            }

            if (result == TerpQueueModel.SUBMIT_SUCCESS) {
                Toast.makeText(this@ReportActivity, R.string.report_submitted, Toast.LENGTH_SHORT).show()
                finish() // Go back to LocationActivity, which already shows the new report
                return
            }

            var messageId: Int = R.string.report_failed
            if (result == TerpQueueModel.SUBMIT_OFFLINE) {
                messageId = R.string.report_offline
            } else if (result == TerpQueueModel.SUBMIT_NOT_SIGNED_IN) {
                messageId = R.string.report_not_signed_in
            } else if (result == TerpQueueModel.SUBMIT_INVALID) {
                messageId = R.string.report_invalid
            }
            Toast.makeText(this@ReportActivity, messageId, Toast.LENGTH_LONG).show()

            // Let the user try again
            submitButton.isEnabled = true
            submitButton.setText(R.string.submit_report)
        }
    }
}
