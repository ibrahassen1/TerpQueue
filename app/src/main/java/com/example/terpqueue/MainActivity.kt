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
import androidx.core.view.OnApplyWindowInsetsListener
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.terpqueue.model.CampusLocation
import com.example.terpqueue.model.TerpQueueModel
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds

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

    private var selectedFilter: String = TerpQueueModel.FILTER_ALL

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(LIGHT_SYSTEM_BARS, LIGHT_SYSTEM_BARS)
        setContentView(R.layout.activity_main)
        applySystemBarPadding(findViewById(R.id.main))

        model = getModel(this)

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

    override fun onResume() {
        super.onResume()
        adView.resume()
        model.setDataListener(this)
        updateFilterButtons()
        showLocations()
    }

    override fun onPause() {
        super.onPause()
        adView.pause()
        model.removeDataListener(this)
    }

    override fun onDestroy() {
        adView.destroy()
        super.onDestroy()
    }

    private fun loadBannerAd() {
        adContainer = findViewById(R.id.adContainer)
        adView = findViewById(R.id.adView)

        if (!adsStarted) {
            adsStarted = true
            val adsThread: Thread = Thread(AdsStarter(applicationContext))
            adsThread.start()
        }

        adView.adListener = BannerListener()
        val request: AdRequest = AdRequest.Builder().build()
        adView.loadAd(request)
    }

    class AdsStarter(private val context: Context) : Runnable {

        override fun run() {
            MobileAds.initialize(context)
        }
    }

    inner class BannerListener : AdListener() {

        override fun onAdLoaded() {
            adContainer.visibility = View.VISIBLE
        }

        override fun onAdFailedToLoad(error: LoadAdError) {
            adContainer.visibility = View.GONE
            Log.w("TerpQueue", "Banner ad failed to load: " + error.message)
        }
    }

    override fun onDataChanged() {
        showLocations()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_SELECTED_FILTER, selectedFilter)
    }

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

    private fun updateFilterButtons() {
        setFilterVisible(filterGyms, TerpQueueModel.CATEGORY_GYMS)
        setFilterVisible(filterLibraries, TerpQueueModel.CATEGORY_LIBRARIES)
        setFilterVisible(filterPublicSpaces, TerpQueueModel.CATEGORY_PUBLIC_SPACES)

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

    private fun openLocation(locationId: String) {
        val locationIntent: Intent = Intent(this, LocationActivity::class.java)
        locationIntent.putExtra(EXTRA_LOCATION_ID, locationId)
        startActivity(locationIntent)
    }

    companion object {
        const val EXTRA_LOCATION_ID: String = "com.example.terpqueue.LOCATION_ID"

        private const val KEY_SELECTED_FILTER: String = "selected_filter"

        private var adsStarted: Boolean = false

        val LIGHT_SYSTEM_BARS: SystemBarStyle =
            SystemBarStyle.light(Color.TRANSPARENT, Color.BLACK)

        private var sharedModel: TerpQueueModel? = null

        fun getModel(context: Context): TerpQueueModel {
            var currentModel: TerpQueueModel? = sharedModel
            if (currentModel == null) {
                currentModel = TerpQueueModel(context.applicationContext)
                sharedModel = currentModel
            }
            currentModel.connectToFirebase()
            return currentModel
        }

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

        fun applySystemBarPadding(rootView: View) {
            ViewCompat.setOnApplyWindowInsetsListener(rootView, SystemBarPaddingListener())
        }
    }

    class SystemBarPaddingListener : OnApplyWindowInsetsListener {

        override fun onApplyWindowInsets(view: View, insets: WindowInsetsCompat): WindowInsetsCompat {
            val types: Int = WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
            val bars: Insets = insets.getInsets(types)
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            return insets
        }
    }
}
