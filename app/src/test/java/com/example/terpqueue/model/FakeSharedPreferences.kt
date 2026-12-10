package com.example.terpqueue.model

import android.content.SharedPreferences

class FakeSharedPreferences : SharedPreferences {

    val values: HashMap<String, Any?> = HashMap()

    override fun getBoolean(key: String?, defValue: Boolean): Boolean {
        val value: Any? = values[key]
        if (value is Boolean) {
            return value
        }
        return defValue
    }

    override fun getString(key: String?, defValue: String?): String? {
        val value: Any? = values[key]
        if (value is String) {
            return value
        }
        return defValue
    }

    override fun edit(): SharedPreferences.Editor {
        return FakeEditor()
    }

    override fun contains(key: String?): Boolean {
        return values.containsKey(key)
    }

    override fun getAll(): MutableMap<String, *> {
        return values
    }

    override fun getInt(key: String?, defValue: Int): Int {
        return defValue
    }

    override fun getLong(key: String?, defValue: Long): Long {
        return defValue
    }

    override fun getFloat(key: String?, defValue: Float): Float {
        return defValue
    }

    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? {
        return defValues
    }

    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?
    ) {
    }

    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?
    ) {
    }

    inner class FakeEditor : SharedPreferences.Editor {

        private val changes: HashMap<String, Any?> = HashMap()

        override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor {
            if (key != null) {
                changes[key] = value
            }
            return this
        }

        override fun putString(key: String?, value: String?): SharedPreferences.Editor {
            if (key != null) {
                changes[key] = value
            }
            return this
        }

        override fun apply() {
            values.putAll(changes)
        }

        override fun commit(): Boolean {
            values.putAll(changes)
            return true
        }

        override fun putInt(key: String?, value: Int): SharedPreferences.Editor {
            return this
        }

        override fun putLong(key: String?, value: Long): SharedPreferences.Editor {
            return this
        }

        override fun putFloat(key: String?, value: Float): SharedPreferences.Editor {
            return this
        }

        override fun putStringSet(
            key: String?,
            values: MutableSet<String>?
        ): SharedPreferences.Editor {
            return this
        }

        override fun remove(key: String?): SharedPreferences.Editor {
            return this
        }

        override fun clear(): SharedPreferences.Editor {
            return this
        }
    }
}
