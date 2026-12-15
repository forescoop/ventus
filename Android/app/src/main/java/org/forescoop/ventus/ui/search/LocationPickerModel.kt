package org.forescoop.ventus.ui.search

import org.forescoop.ventus.data.location.ForecastLocations

import java.util.Locale

data class SearchSpot(val id: String, val name: String?, val country: String?)

data class SavedLocation(
    val name: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val spotId: String? = null,
    val placeDescription: String? = null
) {
    val key: String
        get() = spotId?.let { LocationKeys.spot(it) }
            ?: LocationKeys.coordinate(latitude ?: 0.0, longitude ?: 0.0)

    val isPrimary: Boolean
        get() = spotId == PRIMARY_SPOT_ID

    companion object {
        const val PRIMARY_SPOT_ID = "bariloche"
        val primary = SavedLocation("Bariloche", -41.1281, -71.3480, PRIMARY_SPOT_ID, "Argentina")
    }
}

enum class LocationFilter { ALL, MAP_SPOTS, DISCOVER }

sealed class PendingLocation {
    data class Saved(val location: SavedLocation) : PendingLocation()
    data class Place(val latitude: Double, val longitude: Double, val name: String, val detail: String) : PendingLocation()
    data object CurrentLocation : PendingLocation()

    val key: String
        get() = when (this) {
            is Saved -> location.key
            is Place -> LocationKeys.coordinate(latitude, longitude)
            CurrentLocation -> LocationKeys.CURRENT
        }

    val spotId: String?
        get() = when (this) {
            is Saved -> location.spotId
            else -> null
        }

    fun title(currentLocationTitle: String): String = when (this) {
        is Saved -> location.name
        is Place -> name
        CurrentLocation -> currentLocationTitle
    }

    val subtitle: String
        get() = when (this) {
            is Saved -> location.placeDescription?.takeIf { it.isNotBlank() }
                ?: LocationKeys.coordinateText(location.latitude ?: 0.0, location.longitude ?: 0.0)
            is Place -> detail
            CurrentLocation -> ""
        }
}

sealed class PickerResult {
    data class Spot(val spotId: String) : PickerResult()
    data class Coordinate(val latitude: Double, val longitude: Double, val name: String?, val country: String? = null) : PickerResult()
    data object CurrentLocation : PickerResult()
}

enum class SavedStatus { MAP_LOCATION, NEW }

object LocationKeys {
    const val CURRENT = "current"

    fun spot(id: String) = "spot:$id"

    fun coordinate(latitude: Double, longitude: Double) =
        "coord:" + String.format(Locale.US, "%.4f,%.4f", latitude, longitude)

    fun coordinateText(latitude: Double, longitude: Double) =
        String.format(Locale.US, "%.4f, %.4f", latitude, longitude)
}

object LocationPickerRules {
    fun canLocate(location: SavedLocation): Boolean =
        (location.latitude != null && location.longitude != null) ||
            location.spotId?.let { ForecastLocations.coordinate(it) != null || ForecastLocations.city(it) != null } == true

    const val MIN_REMOTE_QUERY = 2
    const val PLACE_LIMIT = 5

    fun isNumeric(query: String) = query.isNotEmpty() && query.all { it.isDigit() }

    fun runsRemoteSearch(query: String) = query.length >= MIN_REMOTE_QUERY && !isNumeric(query)

    const val NEARBY_METERS = 5_000.0

    fun hasSavedNear(fix: SavedLocation, saved: List<SavedLocation>): Boolean {
        val lat = fix.latitude ?: return false
        val lon = fix.longitude ?: return false
        return saved.any { other ->
            val oLat = other.latitude ?: return@any false
            val oLon = other.longitude ?: return@any false
            distanceMeters(lat, lon, oLat, oLon) <= NEARBY_METERS
        }
    }

    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
            Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2)
        return 6_371_000.0 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
    }

    fun status(location: PendingLocation, savedKeys: Set<String>): SavedStatus = when {
        location.key in savedKeys -> SavedStatus.MAP_LOCATION
        else -> SavedStatus.NEW
    }

    fun matches(location: SavedLocation, query: String): Boolean =
        location.name.contains(query, ignoreCase = true) ||
            location.placeDescription.orEmpty().contains(query, ignoreCase = true) ||
            location.spotId == query

    fun normalized(locations: List<SavedLocation>): List<SavedLocation> {
        val primary = locations.firstOrNull { it.isPrimary } ?: SavedLocation.primary
        return locations.filterNot { it.isPrimary }.fold(listOf(primary)) { unique, location ->
            if (unique.any { it.key == location.key }) unique else unique + location
        }
    }

    fun adding(locations: List<SavedLocation>, location: SavedLocation): List<SavedLocation> =
        locations.filterNot { it.key == location.key } + location

    fun moving(locations: List<SavedLocation>, from: Int, to: Int): List<SavedLocation> {
        if (from !in locations.indices || to !in locations.indices) return locations
        val list = locations.toMutableList()
        list.add(to, list.removeAt(from))
        return list
    }
}
