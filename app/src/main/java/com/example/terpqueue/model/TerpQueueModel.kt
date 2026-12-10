package com.example.terpqueue.model

import android.content.Context
import android.content.SharedPreferences
import com.google.android.gms.tasks.OnCompleteListener
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseException
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener

class TerpQueueModel {

    private val locations: ArrayList<CampusLocation> = ArrayList()
    private val reports: ArrayList<CrowdReport> = ArrayList()

    private val favoriteIds: ArrayList<String> = ArrayList()
    private val hiddenCategories: ArrayList<String> = ArrayList()
    private var preferredCategory: String = FILTER_ALL

    private var preferences: SharedPreferences? = null

    private var database: FirebaseDatabase? = null
    private var reportsReference: DatabaseReference? = null
    private var reportsListener: ReportsListener? = null
    private var signingIn: Boolean = false
    private var connected: Boolean = false
    private var reportsLoaded: Boolean = false
    private var serverTimeOffset: Long = 0
    private var errorMessage: String = ""

    private var dataListener: DataListener? = null

    interface DataListener {
        fun onDataChanged()
    }

    interface SubmitListener {
        fun onSubmitFinished(result: Int)
    }

    constructor() {
        addCampusLocations()
    }

    constructor(preferences: SharedPreferences) : this() {
        this.preferences = preferences
        loadPreferences()
    }

    constructor(context: Context) :
            this(context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE))

    private fun addCampusLocations() {
        locations.add(
            CampusLocation(
                "eppley", "Eppley Recreation Center", CATEGORY_GYMS,
                "Main campus gym with weight rooms, courts, pools, and group fitness studios.",
                "Eppley Recreation Center"
            )
        )
        locations.add(
            CampusLocation(
                "ritchie", "Ritchie Coliseum", CATEGORY_GYMS,
                "Recreation facility near Route 1 with fitness equipment and open court space.",
                "Ritchie Coliseum"
            )
        )
        locations.add(
            CampusLocation(
                "mckeldin", "McKeldin Library", CATEGORY_LIBRARIES,
                "Main library on McKeldin Mall with quiet floors, group study rooms, and computers.",
                "McKeldin Library"
            )
        )
        locations.add(
            CampusLocation(
                "stem", "STEM Library", CATEGORY_LIBRARIES,
                "Science and engineering library with study spaces and technical collections.",
                "STEM Library"
            )
        )
        locations.add(
            CampusLocation(
                "stamp", "STAMP Student Union", CATEGORY_PUBLIC_SPACES,
                "Student union with dining, lounges, meeting rooms, and study spaces.",
                "Adele H. Stamp Student Union"
            )
        )
        locations.add(
            CampusLocation(
                "esj", "Edward St. John", CATEGORY_PUBLIC_SPACES,
                "Learning and teaching center with classrooms and open study areas.",
                "Edward St. John Learning and Teaching Center"
            )
        )
    }

    fun getCategories(): ArrayList<String> {
        val categories: ArrayList<String> = ArrayList()
        categories.add(CATEGORY_GYMS)
        categories.add(CATEGORY_LIBRARIES)
        categories.add(CATEGORY_PUBLIC_SPACES)
        return categories
    }

    fun getAllLocations(): ArrayList<CampusLocation> {
        return ArrayList(locations)
    }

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

    fun getRecentReports(locationId: String, currentTime: Long): ArrayList<CrowdReport> {
        val oneHourAgo: Long = currentTime - ONE_HOUR_MILLIS
        val result: ArrayList<CrowdReport> = ArrayList()

        for (report in reports) {
            val isThisLocation: Boolean = report.locationId == locationId
            val isRecent: Boolean = report.timestamp >= oneHourAgo

            if (isThisLocation && isRecent) {
                var index: Int = 0
                while (index < result.size && result[index].timestamp >= report.timestamp) {
                    index++
                }
                result.add(index, report)
            }
        }
        return result
    }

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

    fun getPreferredCategory(): String {
        return preferredCategory
    }

    fun setPreferredCategory(category: String) {
        preferredCategory = category
        savePreferences()
    }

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
        editor.apply()
    }

    fun connectToFirebase() {
        if (database == null) {
            val firebase: FirebaseDatabase = FirebaseDatabase.getInstance(DATABASE_URL)
            database = firebase
            reportsReference = firebase.getReference(REPORTS_PATH)

            val connectedReference: DatabaseReference = firebase.getReference(".info/connected")
            connectedReference.addValueEventListener(ConnectionListener())

            val offsetReference: DatabaseReference = firebase.getReference(".info/serverTimeOffset")
            offsetReference.addValueEventListener(ServerTimeListener())
        }

        val user: FirebaseUser? = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            signIn()
        } else {
            startReadingReports()
        }
    }

    private fun signIn() {
        if (signingIn) {
            return
        }
        signingIn = true
        FirebaseAuth.getInstance().signInAnonymously().addOnCompleteListener(SignInListener())
    }

    private fun startReadingReports() {
        val reference: DatabaseReference? = reportsReference
        if (reference == null || reportsListener != null) {
            return
        }
        val listener: ReportsListener = ReportsListener()
        reportsListener = listener
        reference.addValueEventListener(listener)
    }

    inner class SignInListener : OnCompleteListener<AuthResult> {

        override fun onComplete(task: Task<AuthResult>) {
            signingIn = false
            if (task.isSuccessful) {
                errorMessage = ""
                startReadingReports()
            } else {
                errorMessage = "Could not sign in to TerpQueue."
            }
            notifyDataChanged()
        }
    }

    inner class ConnectionListener : ValueEventListener {

        override fun onDataChange(snapshot: DataSnapshot) {
            val value: Boolean? = snapshot.getValue(Boolean::class.java)
            if (value != null && value) {
                connected = true
                if (FirebaseAuth.getInstance().currentUser == null) {
                    signIn()
                }
            } else {
                connected = false
            }
            notifyDataChanged()
        }

        override fun onCancelled(error: DatabaseError) {
            connected = false
            notifyDataChanged()
        }
    }

    inner class ServerTimeListener : ValueEventListener {

        override fun onDataChange(snapshot: DataSnapshot) {
            val offset: Double? = snapshot.getValue(Double::class.java)
            if (offset != null) {
                serverTimeOffset = offset.toLong()
            }
        }

        override fun onCancelled(error: DatabaseError) {
            serverTimeOffset = 0
        }
    }

    fun getCurrentTime(): Long {
        return System.currentTimeMillis() + serverTimeOffset
    }

    inner class ReportsListener : ValueEventListener {

        override fun onDataChange(snapshot: DataSnapshot) {
            reports.clear()

            for (locationSnapshot in snapshot.children) {
                for (reportSnapshot in locationSnapshot.children) {
                    readReport(reportSnapshot)
                }
            }

            reportsLoaded = true
            errorMessage = ""
            notifyDataChanged()
        }

        override fun onCancelled(error: DatabaseError) {
            reportsListener = null
            errorMessage = "Could not load reports: " + error.message
            notifyDataChanged()
        }
    }

    private fun readReport(reportSnapshot: DataSnapshot) {
        try {
            val locationId: String? = reportSnapshot.child("locationId").getValue(String::class.java)
            val crowdLevel: Long? = reportSnapshot.child("crowdLevel").getValue(Long::class.java)
            val comment: String? = reportSnapshot.child("comment").getValue(String::class.java)
            val timestamp: Long? = reportSnapshot.child("timestamp").getValue(Long::class.java)

            if (locationId != null && crowdLevel != null && timestamp != null) {
                var commentText: String = ""
                if (comment != null) {
                    commentText = comment
                }
                addReport(locationId, crowdLevel.toInt(), commentText, timestamp)
            }
        } catch (e: DatabaseException) {
        }
    }

    fun submitReport(locationId: String, crowdLevel: Int, comment: String, submitListener: SubmitListener) {
        if (getLocation(locationId) == null || crowdLevel < MIN_LEVEL || crowdLevel > MAX_LEVEL) {
            submitListener.onSubmitFinished(SUBMIT_INVALID)
            return
        }
        val trimmedComment: String = comment.trim()
        if (trimmedComment.length > MAX_COMMENT_LENGTH) {
            submitListener.onSubmitFinished(SUBMIT_INVALID)
            return
        }

        val reference: DatabaseReference? = reportsReference
        if (reference == null) {
            submitListener.onSubmitFinished(SUBMIT_NOT_SIGNED_IN)
            return
        }
        val user: FirebaseUser? = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            submitListener.onSubmitFinished(SUBMIT_NOT_SIGNED_IN)
            return
        }
        if (!connected) {
            submitListener.onSubmitFinished(SUBMIT_OFFLINE)
            return
        }

        val newReportReference: DatabaseReference = reference.child(locationId).push()

        val values: HashMap<String, Any> = HashMap()
        values["locationId"] = locationId
        values["crowdLevel"] = crowdLevel
        values["comment"] = trimmedComment
        values["timestamp"] = ServerValue.TIMESTAMP
        values["userId"] = user.uid

        newReportReference.setValue(values).addOnCompleteListener(SubmitCompleteListener(submitListener))
    }

    inner class SubmitCompleteListener(private val submitListener: SubmitListener) :
        OnCompleteListener<Void> {

        override fun onComplete(task: Task<Void>) {
            if (task.isSuccessful) {
                submitListener.onSubmitFinished(SUBMIT_SUCCESS)
            } else {
                submitListener.onSubmitFinished(SUBMIT_FAILED)
            }
        }
    }

    fun setDataListener(listener: DataListener) {
        dataListener = listener
    }

    fun removeDataListener(listener: DataListener) {
        if (dataListener == listener) {
            dataListener = null
        }
    }

    private fun notifyDataChanged() {
        val listener: DataListener? = dataListener
        if (listener != null) {
            listener.onDataChanged()
        }
    }

    fun getStatus(): Int {
        if (errorMessage != "") {
            return STATUS_ERROR
        } else if (!reportsLoaded) {
            return STATUS_LOADING
        } else if (!connected) {
            return STATUS_OFFLINE
        } else {
            return STATUS_READY
        }
    }

    fun getErrorMessage(): String {
        return errorMessage
    }

    companion object {
        const val CATEGORY_GYMS: String = "Gyms"
        const val CATEGORY_LIBRARIES: String = "Libraries"
        const val CATEGORY_PUBLIC_SPACES: String = "Public Spaces"
        const val FILTER_ALL: String = "All"

        const val MIN_LEVEL: Int = 0
        const val MAX_LEVEL: Int = 100
        const val NO_REPORTS: Int = -1

        const val MODERATE_THRESHOLD: Int = 40
        const val HIGH_THRESHOLD: Int = 70

        const val ONE_HOUR_MILLIS: Long = 60 * 60 * 1000L
        const val MAX_COMMENT_LENGTH: Int = 200

        const val DATABASE_URL: String = "https://terpqueue-91c3e-default-rtdb.firebaseio.com"
        const val REPORTS_PATH: String = "reports"

        const val SUBMIT_SUCCESS: Int = 0
        const val SUBMIT_FAILED: Int = 1
        const val SUBMIT_OFFLINE: Int = 2
        const val SUBMIT_NOT_SIGNED_IN: Int = 3
        const val SUBMIT_INVALID: Int = 4

        const val STATUS_READY: Int = 0
        const val STATUS_LOADING: Int = 1
        const val STATUS_OFFLINE: Int = 2
        const val STATUS_ERROR: Int = 3

        const val PREFERENCES_NAME: String = "terpqueue_settings"
        const val FAVORITE_KEY_PREFIX: String = "favorite_"
        const val CATEGORY_KEY_PREFIX: String = "category_enabled_"
        const val PREFERRED_CATEGORY_KEY: String = "preferred_category"
    }
}
