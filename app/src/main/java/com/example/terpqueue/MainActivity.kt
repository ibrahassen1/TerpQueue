package com.example.terpqueue

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.terpqueue.model.CampusLocation
import com.example.terpqueue.model.TerpQueueModel
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds

/**
 * Controller for the home screen.
 * Shows every campus location with its current crowd level and lets the user
 * filter by category, open a location, or open Settings.
 */
class MainActivity : AppCompatActivity(), TerpQueueModel.DataListener {

    private lateinit var model: TerpQueueModel

    private lateinit var locationList: LinearLayout
    private lateinit var emptyText: TextView
    private lateinit var statusBanner: TextView
    private lateinit var filterGroup: RadioGroup
    private lateinit var filterGyms: RadioButton
    private lateinit var filterLibraries: RadioButton
    private lateinit var filterPublicSpaces: RadioButton
    private lateinit var adContainer: LinearLayout
    private lateinit var adView: AdView

    // Which filter is selected: FILTER_ALL or a category name
    private var selectedFilter: String = TerpQueueModel.FILTER_ALL

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(LIGHT_SYSTEM_BARS, LIGHT_SYSTEM_BARS)
        setContentView(R.layout.activity_main)
        applySystemBarPadding(findViewById(R.id.main))

        model = getModel(this)

        // First launch: start on the preferred category from Settings.
        // After a rotation: keep whatever filter the user had selected.
        if (savedInstanceState == null) {
            selectedFilter = model.getPreferredCategory()
        } else {
            val savedFilter: String? = savedInstanceState.getString(KEY_SELECTED_FILTER)
            if (savedFilter != null) {
                selectedFilter = savedFilter
            }
        }

        locationList = findViewById(R.id.locationList)
        emptyText = findViewById(R.id.emptyText)
        statusBanner = findViewById(R.id.statusBanner)
        filterGroup = findViewById(R.id.filterGroup)
        filterGyms = findViewById(R.id.filterGyms)
        filterLibraries = findViewById(R.id.filterLibraries)
        filterPublicSpaces = findViewById(R.id.filterPublicSpaces)

        filterGroup.setOnCheckedChangeListener(FilterListener())

        loadBannerAd()

        val settingsButton: ImageButton = findViewById(R.id.settingsButton)
        settingsButton.setOnClickListener {
            val settingsIntent: Intent = Intent(this, SettingsActivity::class.java)
            startActivity(settingsIntent)
        }
    }

    /**
     * onResume runs every time this screen becomes visible again, e.g. after
     * returning from Settings or after a report was submitted. Refreshing here
     * keeps the list up to date. We also ask the Model to tell us about new
     * Firebase data while this screen is visible.
     */
    override fun onResume() {
        super.onResume()
        adView.resume()
        model.setDataListener(this)
        updateFilterButtons()
        showLocations()
    }

    /** Stop listening when the screen is hidden, so the Model does not keep this Activity. */
    override fun onPause() {
        super.onPause()
        adView.pause()
        model.removeDataListener(this)
    }

    /** The ad must be destroyed with the Activity so it stops using memory and network. */
    override fun onDestroy() {
        adView.destroy()
        super.onDestroy()
    }

    // ---------------- Google AdMob test banner ----------------

    /**
     * Starts the Mobile Ads SDK and requests a test banner. The ad stays hidden
     * until it has loaded, so a failure (e.g. offline) just leaves no ad.
     */
    private fun loadBannerAd() {
        adContainer = findViewById(R.id.adContainer)
        adView = findViewById(R.id.adView)

        // Google recommends starting the SDK on a background thread because it
        // does slow setup work. It only needs to happen once per app launch.
        if (!adsStarted) {
            adsStarted = true
            val adsThread: Thread = Thread(AdsStarter(applicationContext))
            adsThread.start()
        }

        adView.adListener = BannerListener()
        val request: AdRequest = AdRequest.Builder().build()
        adView.loadAd(request)
    }

    /** Runs on the background thread. */
    class AdsStarter(private val context: Context) : Runnable {

        override fun run() {
            MobileAds.initialize(context)
        }
    }

    /** AdListener is an abstract class: we override only the methods we need. */
    inner class BannerListener : AdListener() {

        override fun onAdLoaded() {
            adContainer.visibility = View.VISIBLE
        }

        override fun onAdFailedToLoad(error: LoadAdError) {
            // No ad (offline, no fill, ...). Keep the space hidden; the app works the same.
            adContainer.visibility = View.GONE
            Log.w("TerpQueue", "Banner ad failed to load: " + error.message)
        }
    }

    /** Called by the Model when reports change in Firebase or the connection changes. */
    override fun onDataChanged() {
        showLocations()
    }

    /** Saves the selected filter so it is not lost when the phone is rotated. */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_SELECTED_FILTER, selectedFilter)
    }

    /** Called when the user taps one of the filter buttons. */
    inner class FilterListener : RadioGroup.OnCheckedChangeListener {

        override fun onCheckedChanged(group: RadioGroup, checkedId: Int) {
            if (checkedId == R.id.filterGyms) {
                selectedFilter = TerpQueueModel.CATEGORY_GYMS
            } else if (checkedId == R.id.filterLibraries) {
                selectedFilter = TerpQueueModel.CATEGORY_LIBRARIES
            } else if (checkedId == R.id.filterPublicSpaces) {
                selectedFilter = TerpQueueModel.CATEGORY_PUBLIC_SPACES
            } else {
                selectedFilter = TerpQueueModel.FILTER_ALL
            }
            showLocations()
        }
    }

    /** Hides filters for categories turned off in Settings and checks the right one. */
    private fun updateFilterButtons() {
        setFilterVisible(filterGyms, TerpQueueModel.CATEGORY_GYMS)
        setFilterVisible(filterLibraries, TerpQueueModel.CATEGORY_LIBRARIES)
        setFilterVisible(filterPublicSpaces, TerpQueueModel.CATEGORY_PUBLIC_SPACES)

        // If the selected category is turned off, go back to "All"
        if (selectedFilter != TerpQueueModel.FILTER_ALL
            && !model.isCategoryEnabled(selectedFilter)
        ) {
            selectedFilter = TerpQueueModel.FILTER_ALL
        }

        if (selectedFilter == TerpQueueModel.CATEGORY_GYMS) {
            filterGroup.check(R.id.filterGyms)
        } else if (selectedFilter == TerpQueueModel.CATEGORY_LIBRARIES) {
            filterGroup.check(R.id.filterLibraries)
        } else if (selectedFilter == TerpQueueModel.CATEGORY_PUBLIC_SPACES) {
            filterGroup.check(R.id.filterPublicSpaces)
        } else {
            filterGroup.check(R.id.filterAll)
        }
    }

    private fun setFilterVisible(button: RadioButton, category: String) {
        if (model.isCategoryEnabled(category)) {
            button.visibility = View.VISIBLE
        } else {
            button.visibility = View.GONE
        }
    }

    /** Rebuilds the list of location cards from the Model. */
    private fun showLocations() {
        updateStatusBanner(statusBanner, model)
        locationList.removeAllViews()
        val currentTime: Long = model.getCurrentTime()
        val locationsToShow: ArrayList<CampusLocation> = model.getLocationsToDisplay(selectedFilter)

        if (locationsToShow.size == 0) {
            emptyText.visibility = View.VISIBLE
        } else {
            emptyText.visibility = View.GONE
        }

        for (location in locationsToShow) {
            // Create a new card View from item_location.xml
            val card: View = layoutInflater.inflate(R.layout.item_location, locationList, false)
            fillLocationCard(card, location, currentTime)
            card.setOnClickListener { openLocation(location.id) }
            locationList.addView(card)
        }
    }

    private fun fillLocationCard(card: View, location: CampusLocation, currentTime: Long) {
        val nameText: TextView = card.findViewById(R.id.locationNameText)
        val categoryText: TextView = card.findViewById(R.id.locationCategoryText)
        val favoriteIcon: ImageView = card.findViewById(R.id.favoriteIcon)
        val percentText: TextView = card.findViewById(R.id.crowdPercentText)
        val progressBar: ProgressBar = card.findViewById(R.id.crowdProgressBar)
        val statusText: TextView = card.findViewById(R.id.crowdStatusText)

        nameText.text = location.name
        categoryText.text = location.category
        if (model.isFavorite(location.id)) {
            favoriteIcon.visibility = View.VISIBLE
        } else {
            favoriteIcon.visibility = View.GONE
        }

        val averageLevel: Int = model.getAverageCrowdLevel(location.id, currentTime)
        val color: Int = ContextCompat.getColor(this, getCrowdColorId(averageLevel))
        percentText.setTextColor(color)
        progressBar.progressTintList = ColorStateList.valueOf(color)

        if (averageLevel == TerpQueueModel.NO_REPORTS) {
            percentText.text = getString(R.string.no_level)
            progressBar.progress = 0
            statusText.text = getString(R.string.no_recent_reports)
        } else {
            val reportCount: Int = model.getRecentReports(location.id, currentTime).size
            val reportCountText: String = resources.getQuantityString(
                R.plurals.reports_in_last_hour, reportCount, reportCount
            )
            percentText.text = getString(R.string.percent_format, averageLevel)
            progressBar.progress = averageLevel
            statusText.text = getString(
                R.string.crowd_status, model.getCrowdLabel(averageLevel), reportCountText
            )
        }
    }

    /** Opens the details screen and passes the location id inside the Intent. */
    private fun openLocation(locationId: String) {
        val locationIntent: Intent = Intent(this, LocationActivity::class.java)
        locationIntent.putExtra(EXTRA_LOCATION_ID, locationId)
        startActivity(locationIntent)
    }

    companion object {
        /** Key used to pass a location id between Activities in an Intent. */
        const val EXTRA_LOCATION_ID: String = "com.example.terpqueue.LOCATION_ID"

        private const val KEY_SELECTED_FILTER: String = "selected_filter"

        // MobileAds.initialize() should only run once while the app is open
        private var adsStarted: Boolean = false

        /**
         * Our app always has a light background, so the status bar and
         * navigation bar icons should always be dark (even in dark mode).
         */
        val LIGHT_SYSTEM_BARS: SystemBarStyle =
            SystemBarStyle.light(Color.TRANSPARENT, Color.BLACK)

        // The single Model shared by all Activities (null until first needed)
        private var sharedModel: TerpQueueModel? = null

        /**
         * Returns the shared Model, creating it the first time. Every Activity
         * calls this in onCreate, so it works no matter which screen Android
         * opens first. applicationContext is used because it lives as long as
         * the app (an Activity's context would be destroyed with the Activity).
         * connectToFirebase() only does work that has not been done yet, so
         * calling it each time also retries after an earlier error.
         */
        fun getModel(context: Context): TerpQueueModel {
            var currentModel: TerpQueueModel? = sharedModel
            if (currentModel == null) {
                currentModel = TerpQueueModel(context.applicationContext)
                sharedModel = currentModel
            }
            currentModel.connectToFirebase()
            return currentModel
        }

        /** Shows a banner while loading, while offline, or after an error. */
        fun updateStatusBanner(banner: TextView, model: TerpQueueModel) {
            val status: Int = model.getStatus()
            if (status == TerpQueueModel.STATUS_LOADING) {
                banner.setText(R.string.status_loading)
                banner.visibility = View.VISIBLE
            } else if (status == TerpQueueModel.STATUS_OFFLINE) {
                banner.setText(R.string.status_offline)
                banner.visibility = View.VISIBLE
            } else if (status == TerpQueueModel.STATUS_ERROR) {
                banner.text = model.getErrorMessage()
                banner.visibility = View.VISIBLE
            } else {
                banner.visibility = View.GONE
            }
        }

        /** Green for Low, amber for Moderate, red for High, gray for no data. */
        fun getCrowdColorId(crowdLevel: Int): Int {
            if (crowdLevel == TerpQueueModel.NO_REPORTS) {
                return R.color.crowd_none
            } else if (crowdLevel < TerpQueueModel.MODERATE_THRESHOLD) {
                return R.color.crowd_low
            } else if (crowdLevel < TerpQueueModel.HIGH_THRESHOLD) {
                return R.color.crowd_moderate
            } else {
                return R.color.crowd_high
            }
        }

        /**
         * Edge-to-edge: the app draws behind the status and navigation bars.
         * This adds padding equal to the bar sizes so content is not hidden
         * underneath them. The keyboard (ime) height is included too, so a
         * screen with a text box can scroll it above the keyboard.
         * Shared by all four Activities.
         */
        fun applySystemBarPadding(rootView: View) {
            ViewCompat.setOnApplyWindowInsetsListener(rootView) { view, insets ->
                val bars: Insets = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
                )
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                insets
            }
        }
    }
}
