package com.example.terpqueue.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for the Model. These run on the computer (no emulator needed).
 * A fixed "now" time is used so the results never depend on the real clock.
 */
class TerpQueueModelTest {

    private lateinit var model: TerpQueueModel
    private val now = 1_000_000_000L
    private val minute = 60 * 1000L

    @Before
    fun setUp() {
        model = TerpQueueModel()
    }

    @Test
    fun startsWithSixLocations() {
        assertEquals(6, model.getAllLocations().size)
    }

    @Test
    fun locationsAreGroupedIntoCategories() {
        assertEquals(2, model.getLocationsByCategory(TerpQueueModel.CATEGORY_GYMS).size)
        assertEquals(2, model.getLocationsByCategory(TerpQueueModel.CATEGORY_LIBRARIES).size)
        assertEquals(2, model.getLocationsByCategory(TerpQueueModel.CATEGORY_PUBLIC_SPACES).size)
    }

    @Test
    fun getLocationFindsByIdOrReturnsNull() {
        assertEquals("McKeldin Library", model.getLocation("mckeldin")?.name)
        assertNull(model.getLocation("not-a-real-id"))
    }

    @Test
    fun noReportsGivesNoReportsValue() {
        assertEquals(TerpQueueModel.NO_REPORTS, model.getAverageCrowdLevel("stem", now))
        assertTrue(model.getRecentReports("stem", now).isEmpty())
    }

    @Test
    fun averageUsesOnlyReportsFromLastHour() {
        model.addReport("eppley", 80, "", now - 10 * minute)
        model.addReport("eppley", 60, "", now - 59 * minute)
        model.addReport("eppley", 0, "", now - 61 * minute) // too old, ignored

        assertEquals(70, model.getAverageCrowdLevel("eppley", now))
        assertEquals(2, model.getRecentReports("eppley", now).size)
    }

    @Test
    fun averageIsRounded() {
        model.addReport("stamp", 50, "", now)
        model.addReport("stamp", 51, "", now)
        assertEquals(51, model.getAverageCrowdLevel("stamp", now)) // 50.5 rounds to 51
    }

    @Test
    fun reportsFromOtherLocationsAreNotCounted() {
        model.addReport("eppley", 90, "", now)
        assertEquals(TerpQueueModel.NO_REPORTS, model.getAverageCrowdLevel("ritchie", now))
    }

    @Test
    fun zeroPercentIsDifferentFromNoReports() {
        model.addReport("esj", 0, "Completely empty", now)
        assertEquals(0, model.getAverageCrowdLevel("esj", now))
        assertEquals("Low", model.getCrowdLabel(0))
        assertEquals("No data", model.getCrowdLabel(TerpQueueModel.NO_REPORTS))
    }

    @Test
    fun reportSlightlyAheadOfPhoneClockIsCounted() {
        // The server's clock can be a little ahead of the phone's clock
        model.addReport("stamp", 60, "", now + 500)
        assertEquals(60, model.getAverageCrowdLevel("stamp", now))
    }

    @Test
    fun recentReportsAreNewestFirst() {
        // Added out of order on purpose
        model.addReport("esj", 10, "middle", now - 30 * minute)
        model.addReport("esj", 20, "newest", now - 5 * minute)
        model.addReport("esj", 30, "oldest", now - 50 * minute)

        val reports: ArrayList<CrowdReport> = model.getRecentReports("esj", now)
        assertEquals("newest", reports[0].comment)
        assertEquals("middle", reports[1].comment)
        assertEquals("oldest", reports[2].comment)
    }

    @Test
    fun invalidReportsAreRejected() {
        assertFalse(model.addReport("not-a-real-id", 50, "", now))
        assertFalse(model.addReport("eppley", -1, "", now))
        assertFalse(model.addReport("eppley", 101, "", now))
        assertTrue(model.addReport("eppley", 100, "", now))
    }

    @Test
    fun commentIsTrimmed() {
        model.addReport("mckeldin", 40, "  quiet floor  ", now)
        assertEquals("quiet floor", model.getRecentReports("mckeldin", now)[0].comment)
    }

    @Test
    fun crowdLabelsMatchThresholds() {
        assertEquals("Low", model.getCrowdLabel(0))
        assertEquals("Low", model.getCrowdLabel(39))
        assertEquals("Moderate", model.getCrowdLabel(40))
        assertEquals("Moderate", model.getCrowdLabel(69))
        assertEquals("High", model.getCrowdLabel(70))
        assertEquals("High", model.getCrowdLabel(100))
    }

    @Test
    fun filterShowsOnlyChosenCategory() {
        val libraries = model.getLocationsToDisplay(TerpQueueModel.CATEGORY_LIBRARIES)
        assertEquals(2, libraries.size)
        for (location in libraries) {
            assertEquals(TerpQueueModel.CATEGORY_LIBRARIES, location.category)
        }
    }

    @Test
    fun disabledCategoriesAreHidden() {
        model.setCategoryEnabled(TerpQueueModel.CATEGORY_GYMS, false)
        assertEquals(4, model.getLocationsToDisplay(TerpQueueModel.FILTER_ALL).size)

        model.setCategoryEnabled(TerpQueueModel.CATEGORY_GYMS, true)
        assertEquals(6, model.getLocationsToDisplay(TerpQueueModel.FILTER_ALL).size)
    }

    @Test
    fun favoritesAreListedFirst() {
        model.setFavorite("esj", true)
        assertTrue(model.isFavorite("esj"))
        assertEquals("esj", model.getLocationsToDisplay(TerpQueueModel.FILTER_ALL)[0].id)

        model.setFavorite("esj", false)
        assertFalse(model.isFavorite("esj"))
    }

    @Test
    fun preferredCategoryDefaultsToAll() {
        assertEquals(TerpQueueModel.FILTER_ALL, model.getPreferredCategory())
        model.setPreferredCategory(TerpQueueModel.CATEGORY_LIBRARIES)
        assertEquals(TerpQueueModel.CATEGORY_LIBRARIES, model.getPreferredCategory())
    }

    // ---------- SharedPreferences: a second Model acts like the app restarting ----------

    @Test
    fun favoritesAreSavedAndLoaded() {
        val preferences: FakeSharedPreferences = FakeSharedPreferences()
        val firstModel: TerpQueueModel = TerpQueueModel(preferences)
        firstModel.setFavorite("mckeldin", true)
        firstModel.setFavorite("eppley", true)
        firstModel.setFavorite("eppley", false)

        val restartedModel: TerpQueueModel = TerpQueueModel(preferences)
        assertTrue(restartedModel.isFavorite("mckeldin"))
        assertFalse(restartedModel.isFavorite("eppley"))
        assertFalse(restartedModel.isFavorite("stamp"))
    }

    @Test
    fun categoryPreferencesAreSavedAndLoaded() {
        val preferences: FakeSharedPreferences = FakeSharedPreferences()
        val firstModel: TerpQueueModel = TerpQueueModel(preferences)
        firstModel.setPreferredCategory(TerpQueueModel.CATEGORY_GYMS)
        firstModel.setCategoryEnabled(TerpQueueModel.CATEGORY_PUBLIC_SPACES, false)

        val restartedModel: TerpQueueModel = TerpQueueModel(preferences)
        assertEquals(TerpQueueModel.CATEGORY_GYMS, restartedModel.getPreferredCategory())
        assertFalse(restartedModel.isCategoryEnabled(TerpQueueModel.CATEGORY_PUBLIC_SPACES))
        assertTrue(restartedModel.isCategoryEnabled(TerpQueueModel.CATEGORY_GYMS))
    }

    @Test
    fun newInstallUsesDefaults() {
        val restartedModel: TerpQueueModel = TerpQueueModel(FakeSharedPreferences())
        assertEquals(TerpQueueModel.FILTER_ALL, restartedModel.getPreferredCategory())
        assertEquals(6, restartedModel.getLocationsToDisplay(TerpQueueModel.FILTER_ALL).size)
    }

    // ---------- Submitting (Firebase is not connected in unit tests) ----------

    /** Remembers the result the Model reports, so the test can check it. */
    class FakeSubmitListener : TerpQueueModel.SubmitListener {
        var result: Int = -1

        override fun onSubmitFinished(result: Int) {
            this.result = result
        }
    }

    @Test
    fun invalidSubmissionsAreRejectedBeforeSending() {
        val listener: FakeSubmitListener = FakeSubmitListener()

        model.submitReport("not-a-real-id", 50, "", listener)
        assertEquals(TerpQueueModel.SUBMIT_INVALID, listener.result)

        model.submitReport("eppley", 101, "", listener)
        assertEquals(TerpQueueModel.SUBMIT_INVALID, listener.result)

        var longComment: String = ""
        for (i in 1..201) {
            longComment += "a"
        }
        model.submitReport("eppley", 50, longComment, listener)
        assertEquals(TerpQueueModel.SUBMIT_INVALID, listener.result)
    }

    @Test
    fun submittingWithoutFirebaseFailsAndSavesNothing() {
        val listener: FakeSubmitListener = FakeSubmitListener()
        model.submitReport("eppley", 50, "", listener)

        assertEquals(TerpQueueModel.SUBMIT_NOT_SIGNED_IN, listener.result)
        assertEquals(TerpQueueModel.NO_REPORTS, model.getAverageCrowdLevel("eppley", now))
    }

    @Test
    fun statusIsLoadingBeforeFirstData() {
        assertEquals(TerpQueueModel.STATUS_LOADING, model.getStatus())
    }

    @Test
    fun noReportsAtStart() {
        for (location in model.getAllLocations()) {
            assertEquals(TerpQueueModel.NO_REPORTS, model.getAverageCrowdLevel(location.id, now))
        }
    }
}
