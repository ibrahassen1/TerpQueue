package com.example.terpqueue

import android.os.Bundle
import android.widget.CheckBox
import android.widget.CompoundButton
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.RadioGroup
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.example.terpqueue.model.CampusLocation
import com.example.terpqueue.model.TerpQueueModel

/**
 * Controller for Settings: preferred category, which categories to show,
 * and favorite locations. Every change is passed to the Model right away,
 * and the Model saves it with SharedPreferences.
 */
class SettingsActivity : AppCompatActivity() {

    private lateinit var model: TerpQueueModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(MainActivity.LIGHT_SYSTEM_BARS, MainActivity.LIGHT_SYSTEM_BARS)
        setContentView(R.layout.activity_settings)
        MainActivity.applySystemBarPadding(findViewById(R.id.main))

        model = MainActivity.getModel(this)

        val backButton: ImageButton = findViewById(R.id.backButton)
        backButton.setOnClickListener { finish() }

        showPreferredCategory()
        showCategoryCheckBoxes()
        showFavoriteCheckBoxes()
    }

    // ---------------- Preferred category (RadioGroup) ----------------

    private fun showPreferredCategory() {
        val preferredGroup: RadioGroup = findViewById(R.id.preferredCategoryGroup)
        val preferred: String = model.getPreferredCategory()

        if (preferred == TerpQueueModel.CATEGORY_GYMS) {
            preferredGroup.check(R.id.preferGyms)
        } else if (preferred == TerpQueueModel.CATEGORY_LIBRARIES) {
            preferredGroup.check(R.id.preferLibraries)
        } else if (preferred == TerpQueueModel.CATEGORY_PUBLIC_SPACES) {
            preferredGroup.check(R.id.preferPublicSpaces)
        } else {
            preferredGroup.check(R.id.preferAll)
        }

        // Set the listener after checking the saved value, so it only runs for user taps
        preferredGroup.setOnCheckedChangeListener(PreferredCategoryListener())
    }

    inner class PreferredCategoryListener : RadioGroup.OnCheckedChangeListener {

        override fun onCheckedChanged(group: RadioGroup, checkedId: Int) {
            if (checkedId == R.id.preferGyms) {
                model.setPreferredCategory(TerpQueueModel.CATEGORY_GYMS)
            } else if (checkedId == R.id.preferLibraries) {
                model.setPreferredCategory(TerpQueueModel.CATEGORY_LIBRARIES)
            } else if (checkedId == R.id.preferPublicSpaces) {
                model.setPreferredCategory(TerpQueueModel.CATEGORY_PUBLIC_SPACES)
            } else {
                model.setPreferredCategory(TerpQueueModel.FILTER_ALL)
            }
        }
    }

    // ---------------- Show categories (CheckBoxes) ----------------

    private fun showCategoryCheckBoxes() {
        setUpCategoryCheckBox(R.id.showGymsCheckBox, TerpQueueModel.CATEGORY_GYMS)
        setUpCategoryCheckBox(R.id.showLibrariesCheckBox, TerpQueueModel.CATEGORY_LIBRARIES)
        setUpCategoryCheckBox(R.id.showPublicSpacesCheckBox, TerpQueueModel.CATEGORY_PUBLIC_SPACES)
    }

    private fun setUpCategoryCheckBox(checkBoxId: Int, category: String) {
        val checkBox: CheckBox = findViewById(checkBoxId)
        checkBox.isChecked = model.isCategoryEnabled(category)
        checkBox.setOnCheckedChangeListener(CategoryListener(category))
    }

    /** One listener object per category CheckBox; it remembers which category it controls. */
    inner class CategoryListener(private val category: String) :
        CompoundButton.OnCheckedChangeListener {

        override fun onCheckedChanged(button: CompoundButton, isChecked: Boolean) {
            model.setCategoryEnabled(category, isChecked)
        }
    }

    // ---------------- Favorite locations (CheckBoxes) ----------------

    private fun showFavoriteCheckBoxes() {
        val favoriteList: LinearLayout = findViewById(R.id.favoriteList)
        val locations: ArrayList<CampusLocation> = model.getAllLocations()

        for (location in locations) {
            val checkBox: CheckBox =
                layoutInflater.inflate(R.layout.item_favorite, favoriteList, false) as CheckBox
            // These CheckBoxes are created in code and have no ids, so we turn off
            // Android's automatic state saving for them. The Model already knows
            // the correct values and we read them right here.
            checkBox.isSaveEnabled = false
            checkBox.text = location.name
            checkBox.isChecked = model.isFavorite(location.id)
            checkBox.setOnCheckedChangeListener(FavoriteListener(location.id))
            favoriteList.addView(checkBox)
        }
    }

    /** One listener object per location CheckBox; it remembers which location it controls. */
    inner class FavoriteListener(private val locationId: String) :
        CompoundButton.OnCheckedChangeListener {

        override fun onCheckedChanged(button: CompoundButton, isChecked: Boolean) {
            model.setFavorite(locationId, isChecked)
        }
    }
}
