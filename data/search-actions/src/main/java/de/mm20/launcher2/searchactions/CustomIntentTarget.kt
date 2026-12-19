package de.mm20.launcher2.searchactions

enum class CustomIntentTarget {
    Activity,
    Service;

    fun toInt(): Int = when (this) {
        Activity -> 0
        Service -> 1
    }

    companion object {
        fun fromInt(value: Int?): CustomIntentTarget = when (value) {
            1 -> Service
            else -> Activity
        }
    }
}
