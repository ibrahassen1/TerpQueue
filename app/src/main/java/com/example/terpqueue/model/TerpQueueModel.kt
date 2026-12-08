package com.example.terpqueue.model

import android.content.Context
import android.content.SharedPreferences

/**
 * The Model in our MVC design. It owns all of the app's data:
 * campus locations, crowd reports, and the user's settings.
 *
 * Activities (Controllers) never store this data themselves. They ask the
 * Model for it and then put it on screen (the View = our XML layouts).
 *
 * Crowd reports are kept in memory for now (Firebase comes later).
 * Settings (favorites and category preferences) are saved with SharedPreferences
 * so they survive closing and reopening the app.
 */
class TerpQueueModel {

    private val locations: ArrayList<CampusLocation> = ArrayList()
    private val reports: ArrayList<CrowdReport> = ArrayList()

    // User settings
    private val favoriteIds: ArrayList<String> = ArrayList()
    private val hiddenCategories: ArrayList<String> = ArrayList()
    private var preferredCategory: String = FILTER_ALL

    // null means "do not save settings" (used by unit tests)
    private var preferences: SharedPreferences? = null

    /** Creates a Model that keeps settings in memory only. */
    constructor() {
        addCampusLocations()
    }

    /** Creates a Model that loads and saves settings with SharedPreferences. */
    constructor(preferences: SharedPreferences) : this() {
        this.preferences = preferences
        loadPreferences()
    }

    /** Convenience constructor used by the app: opens our preferences file. */
    constructor(context: Context) :
            this(context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE))

    private fun addCampusLocations() {
        locations.add(
            CampusLocation(
                "eppley", "Eppley Recreation Center", CATEGORY_GYMS,
                "Main campus gym with weight rooms, courts, pools, and group fitness studios.",
                38.9934, -76.9453
            )
        )
        locations.add(
            CampusLocation(
                "ritchie", "Ritchie Coliseum", CATEGORY_GYMS,
                "Recreation facility near Route 1 with fitness equipment and open court space.",
                38.9856, -76.9369
            )
        )
        locations.add(
            CampusLocation(
                "mckeldin", "McKeldin Library", CATEGORY_LIBRARIES,
                "Main library on McKeldin Mall with quiet floors, group study rooms, and computers.",
                38.9860, -76.9451
            )
        )
        locations.add(
            CampusLocation(
                "stem", "STEM Library", CATEGORY_LIBRARIES,
                "Science and engineering library with study spaces and technical collections.",
                38.9888, -76.9390
            )
        )
        locations.add(
            CampusLocation(
                "stamp", "STAMP Student Union", CATEGORY_PUBLIC_SPACES,
                "Student union with dining, lounges, meeting rooms, and study spaces.",
                38.9880, -76.9446
            )
        )
        locations.add(
            CampusLocation(
                "esj", "Edward St. John", CATEGORY_PUBLIC_SPACES,
                "Learning and teaching center with classrooms and open study areas.",
                38.9870, -76.9416
            )
        )
    }

    // ---------------- Locations ----------------

    fun getCategories(): ArrayList<String> {
        val categories: ArrayList<String> = ArrayList()
        categories.add(CATEGORY_GYMS)
        categories.add(CATEGORY_LIBRARIES)
        categories.add(CATEGORY_PUBLIC_SPACES)
        return categories
    }

    /** Returns a copy so other classes cannot change the Model's list directly. */
    fun getAllLocations(): ArrayList<CampusLocation> {
        return ArrayList(locations)
    }

    /** Returns the location with this id, or null if there is none. */
    fun getLocation(locationId: String): CampusLocation? {
        for (location in locations) {
            if (location.id == locationId) {
                return location
            }
        }
        return null
    }

    fun getLocationsByCategory(category: String): ArrayList<CampusLocation> {
        val result: ArrayList<CampusLocation> = ArrayList()
        for (location in locations) {
            if (location.category == category) {
                result.add(location)
            }
        }
        return result
    }

    /**
     * The list shown on the home screen.
     * - filter is FILTER_ALL or one category name (from the filter buttons).
     * - Categories turned off in Settings are skipped.
     * - Favorite locations are listed first.
     */
    fun getLocationsToDisplay(filter: String): ArrayList<CampusLocation> {
        val favorites: ArrayList<CampusLocation> = ArrayList()
        val others: ArrayList<CampusLocation> = ArrayList()

        for (location in locations) {
            if (!isCategoryEnabled(location.category)) {
                continue
            }
            if (filter != FILTER_ALL && location.category != filter) {
                continue
            }
            if (isFavorite(location.id)) {
                favorites.add(location)
            } else {
                others.add(location)
            }
        }

        favorites.addAll(others)
        return favorites
    }

    // ---------------- Crowd reports ----------------

    /**
     * Saves a new report. Returns false (and saves nothing) if the location
     * does not exist or the level is outside 0-100.
     */
    fun addReport(locationId: String, crowdLevel: Int, comment: String, timestamp: Long): Boolean {
        if (getLocation(locationId) == null) {
            return false
        }
        if (crowdLevel < MIN_LEVEL || crowdLevel > MAX_LEVEL) {
            return false
        }
        val report: CrowdReport = CrowdReport(locationId, crowdLevel, comment.trim(), timestamp)
        reports.add(report)
        return true
    }

    /**
     * Reports for one location from the last hour, newest first.
     * currentTime is a parameter (instead of reading the clock here) so unit
     * tests can use a fixed time.
     */
    fun getRecentReports(locationId: String, currentTime: Long): ArrayList<CrowdReport> {
        val oneHourAgo: Long = currentTime - ONE_HOUR_MILLIS
        val result: ArrayList<CrowdReport> = ArrayList()

        for (report in reports) {
            val isThisLocation: Boolean = report.locationId == locationId
            val isRecent: Boolean = report.timestamp >= oneHourAgo && report.timestamp <= currentTime

            if (isThisLocation && isRecent) {
                // Insert the report so the list stays sorted from newest to oldest:
                // skip past every report that is newer, then insert here.
                var index: Int = 0
                while (index < result.size && result[index].timestamp >= report.timestamp) {
                    index++
                }
                result.add(index, report)
            }
        }
        return result
    }

    /**
     * Average crowd level (0-100) of the reports from the last hour.
     * Returns NO_REPORTS (-1) when there are no recent reports, so the app can
     * tell "no data" apart from a real 0% (empty) average.
     */
    fun getAverageCrowdLevel(locationId: String, currentTime: Long): Int {
        val recentReports: ArrayList<CrowdReport> = getRecentReports(locationId, currentTime)
        if (recentReports.size == 0) {
            return NO_REPORTS
        }

        var total: Int = 0
        for (report in recentReports) {
            total += report.crowdLevel
        }

        val average: Double = total.toDouble() / recentReports.size
        return Math.round(average).toInt()
    }

    /** Turns a 0-100 level into "Low", "Moderate", or "High". */
    fun getCrowdLabel(crowdLevel: Int): String {
        if (crowdLevel == NO_REPORTS) {
            return "No data"
        } else if (crowdLevel < MODERATE_THRESHOLD) {
            return "Low"
        } else if (crowdLevel < HIGH_THRESHOLD) {
            return "Moderate"
        } else {
            return "High"
        }
    }

    // ---------------- Settings ----------------

    fun isFavorite(locationId: String): Boolean {
        return favoriteIds.contains(locationId)
    }

    fun setFavorite(locationId: String, favorite: Boolean) {
        if (favorite && !favoriteIds.contains(locationId)) {
            favoriteIds.add(locationId)
        } else if (!favorite) {
            favoriteIds.remove(locationId)
        }
        savePreferences()
    }

    fun isCategoryEnabled(category: String): Boolean {
        return !hiddenCategories.contains(category)
    }

    fun setCategoryEnabled(category: String, enabled: Boolean) {
        if (enabled) {
            hiddenCategories.remove(category)
        } else if (!hiddenCategories.contains(category)) {
            hiddenCategories.add(category)
        }
        savePreferences()
    }

    /** The category the home screen starts on: FILTER_ALL or a category name. */
    fun getPreferredCategory(): String {
        return preferredCategory
    }

    fun setPreferredCategory(category: String) {
        preferredCategory = category
        savePreferences()
    }

    // ---------------- SharedPreferences ----------------

    /**
     * Reads saved settings. Each favorite and each category is stored as its
     * own true/false value, e.g. "favorite_eppley" = true.
     */
    private fun loadPreferences() {
        val prefs: SharedPreferences? = preferences
        if (prefs == null) {
            return
        }

        favoriteIds.clear()
        for (location in locations) {
            val isFavorite: Boolean = prefs.getBoolean(FAVORITE_KEY_PREFIX + location.id, false)
            if (isFavorite) {
                favoriteIds.add(location.id)
            }
        }

        hiddenCategories.clear()
        for (category in getCategories()) {
            val isEnabled: Boolean = prefs.getBoolean(CATEGORY_KEY_PREFIX + category, true)
            if (!isEnabled) {
                hiddenCategories.add(category)
            }
        }

        val savedCategory: String? = prefs.getString(PREFERRED_CATEGORY_KEY, FILTER_ALL)
        if (savedCategory != null) {
            preferredCategory = savedCategory
        }
    }

    /** Writes every setting. Called each time a setting changes. */
    private fun savePreferences() {
        val prefs: SharedPreferences? = preferences
        if (prefs == null) {
            return
        }

        val editor: SharedPreferences.Editor = prefs.edit()
        for (location in locations) {
            editor.putBoolean(FAVORITE_KEY_PREFIX + location.id, isFavorite(location.id))
        }
        for (category in getCategories()) {
            editor.putBoolean(CATEGORY_KEY_PREFIX + category, isCategoryEnabled(category))
        }
        editor.putString(PREFERRED_CATEGORY_KEY, preferredCategory)
        editor.apply() // saves in the background without blocking the UI
    }

    // ---------------- Temporary sample data ----------------

    /**
     * TEMPORARY: fake reports so the app has something to show before Firebase
     * is connected. Ritchie only gets an old report and the STEM Library gets
     * none, so the "No recent reports" state can be demonstrated too.
     */
    fun loadSampleReports(currentTime: Long) {
        val minute: Long = 60 * 1000L
        addReport("eppley", 85, "Weight room is packed", currentTime - 5 * minute)
        addReport("eppley", 70, "", currentTime - 25 * minute)
        addReport("eppley", 90, "Waiting for squat racks", currentTime - 50 * minute)
        addReport("mckeldin", 45, "Plenty of seats on the 4th floor", currentTime - 10 * minute)
        addReport("mckeldin", 30, "", currentTime - 40 * minute)
        addReport("stamp", 65, "Food court lines are long", currentTime - 15 * minute)
        addReport("esj", 20, "Lots of open tables", currentTime - 30 * minute)
        addReport("ritchie", 50, "", currentTime - 120 * minute)
    }

    companion object {
        const val CATEGORY_GYMS: String = "Gyms"
        const val CATEGORY_LIBRARIES: String = "Libraries"
        const val CATEGORY_PUBLIC_SPACES: String = "Public Spaces"
        const val FILTER_ALL: String = "All"

        const val MIN_LEVEL: Int = 0
        const val MAX_LEVEL: Int = 100
        const val NO_REPORTS: Int = -1

        // Below 40 is Low, 40-69 is Moderate, 70 and above is High
        const val MODERATE_THRESHOLD: Int = 40
        const val HIGH_THRESHOLD: Int = 70

        const val ONE_HOUR_MILLIS: Long = 60 * 60 * 1000L

        // SharedPreferences file name and keys
        const val PREFERENCES_NAME: String = "terpqueue_settings"
        const val FAVORITE_KEY_PREFIX: String = "favorite_"
        const val CATEGORY_KEY_PREFIX: String = "category_enabled_"
        const val PREFERRED_CATEGORY_KEY: String = "preferred_category"
    }
}
