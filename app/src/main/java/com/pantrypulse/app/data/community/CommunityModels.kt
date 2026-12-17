package com.pantrypulse.app.data.community

import org.json.JSONArray
import org.json.JSONObject

/** Online account shared with the community backend. */
data class CommunityUser(
    val id: String,
    val email: String,
    val name: String,
    val isShop: Boolean,
    val shopName: String?,
    val shopAddress: String?,
    val openingHours: String?,
    val lat: Double?,
    val lon: Double?,
    /** 0 = no alerts. Otherwise the person is told about new giveaways within this many km. */
    val notifyRadiusKm: Double = 0.0,
)

enum class ClaimMode(val wire: String) { DIRECT("direct"), APPROVAL("approval") }

enum class ListingStatus(val wire: String, val label: String) {
    AVAILABLE("available", "Available"),
    RESERVED("reserved", "Reserved"),
    PICKED_UP("picked_up", "Picked up"),
    EXPIRED("expired", "Expired"),
    CANCELLED("cancelled", "Cancelled");

    companion object {
        fun of(wire: String) = entries.firstOrNull { it.wire == wire } ?: CANCELLED
    }
}

/** Exact pickup details: only sent to the donor and to the person whose claim was confirmed. */
data class Pickup(val lat: Double, val lon: Double, val address: String, val instructions: String, val code: String?)

data class ClaimRequest(val id: String, val name: String, val message: String, val status: String, val createdAt: Long)

data class Listing(
    val id: String,
    val title: String,
    val category: String,
    val quantityText: String,
    val notes: String,
    val itemExpiry: String?,
    val pickupDeadline: Long,
    val areaLabel: String,
    val claimMode: ClaimMode,
    val status: ListingStatus,
    val donorName: String,
    val donorIsShop: Boolean,
    val donorOpeningHours: String?,
    val approxLat: Double,
    val approxLon: Double,
    val distanceKm: Double?,
    val distanceLabel: String?,
    val isMine: Boolean,
    val claimedByMe: Boolean,
    val myRequestStatus: String?,
    val pickup: Pickup?,
    val claimedByName: String?,
    val requests: List<ClaimRequest>,
    val clientProductId: Long?,
    /** Path of the donor's photo on the server (e.g. /listings/<id>/photo?v=123), or null. */
    val photoUrl: String? = null,
) {
    /** Full address of the photo for loading, or null when there isn't one. */
    val photoFullUrl: String? get() = photoUrl?.let { com.pantrypulse.app.BuildConfig.COMMUNITY_API_URL.trimEnd('/') + it }
    val pendingRequests get() = requests.filter { it.status == "pending" }
}

data class CommunityEvent(val id: Long, val type: String, val listingId: String?, val message: String, val createdAt: Long)

data class DonorStats(val available: Int, val reserved: Int, val pickedUp: Int, val expired: Int, val pendingRequests: Int)

/** Draft sent when creating a giveaway. */
data class NewListing(
    val title: String,
    val category: String,
    val quantityText: String,
    val notes: String,
    val itemExpiry: String?,
    val pickupDeadline: Long,
    val lat: Double?,
    val lon: Double?,
    val areaLabel: String,
    val pickupAddress: String,
    val pickupInstructions: String,
    val claimMode: ClaimMode,
    val clientProductId: Long?,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("title", title); put("category", category); put("quantityText", quantityText); put("notes", notes)
        itemExpiry?.let { put("itemExpiry", it) }
        put("pickupDeadline", pickupDeadline)
        lat?.let { put("lat", it) }; lon?.let { put("lon", it) }
        put("areaLabel", areaLabel); put("pickupAddress", pickupAddress); put("pickupInstructions", pickupInstructions)
        put("claimMode", claimMode.wire)
        clientProductId?.let { put("clientProductId", it) }
    }
}

/** Parses the backend's JSON. Kept separate so it can be unit tested against real responses. */
/** Items, estimated kilograms and meals for one slice of time or one person. */
/** [value] is the estimated shop price of the food, in the server's currency. */
data class ImpactBucket(val items: Int, val kg: Double, val meals: Int, val value: Int = 0)
data class ImpactWeek(val weekStart: Long, val items: Int, val kg: Double)

/** Community impact numbers from the server (weights are estimates, see [mealKg]). */
data class Impact(
    val rescued: ImpactBucket,
    val posted: Int,
    val activeDonors: Int,
    val totalDonors: Int,
    val rescueRate: Int?,
    val firstRescueAt: Long?,
    val last30: ImpactBucket,
    val previous30: ImpactBucket,
    val weekly: List<ImpactWeek>,
    val given: ImpactBucket,
    val received: ImpactBucket,
    val mealKg: Double,
    val generatedAt: Long,
    /** People who could be fed for a whole day by the food rescued ([mealsPerPersonDay] meals each). */
    val peopleFedDay: Int = 0,
    val valuePerKg: Double = 0.0,
    val currency: String = "₹",
    val mealsPerPersonDay: Int = 3,
)

object CommunityJson {
    private fun bucket(o: JSONObject?) = ImpactBucket(o?.optInt("items") ?: 0, o?.optDouble("kg") ?: 0.0, o?.optInt("meals") ?: 0, o?.optInt("value") ?: 0)

    fun impact(o: JSONObject): Impact {
        val t = o.getJSONObject("totals")
        val weeks = o.optJSONArray("weekly")
        val mine = o.optJSONObject("mine")
        return Impact(
            rescued = bucket(t),
            posted = t.optInt("posted"),
            activeDonors = t.optInt("activeDonors"),
            totalDonors = t.optInt("totalDonors"),
            rescueRate = if (t.isNull("rescueRate") || !t.has("rescueRate")) null else t.optInt("rescueRate"),
            firstRescueAt = if (t.isNull("firstRescueAt") || !t.has("firstRescueAt")) null else t.optLong("firstRescueAt"),
            last30 = bucket(o.optJSONObject("last30")),
            previous30 = bucket(o.optJSONObject("previous30")),
            weekly = (0 until (weeks?.length() ?: 0)).map { i -> weeks!!.getJSONObject(i).let { ImpactWeek(it.optLong("weekStart"), it.optInt("items"), it.optDouble("kg")) } },
            given = bucket(mine?.optJSONObject("given")),
            received = bucket(mine?.optJSONObject("received")),
            mealKg = o.optJSONObject("assumptions")?.optDouble("mealKg") ?: 0.4,
            generatedAt = o.optLong("generatedAt"),
            peopleFedDay = t.optInt("peopleFedDay"),
            valuePerKg = o.optJSONObject("assumptions")?.optDouble("valuePerKg") ?: 0.0,
            currency = o.optJSONObject("assumptions")?.optString("currency")?.takeIf { it.isNotBlank() } ?: "₹",
            mealsPerPersonDay = o.optJSONObject("assumptions")?.optInt("mealsPerPersonDay", 3) ?: 3,
        )
    }

    private fun JSONObject.optStr(key: String): String? = if (isNull(key) || !has(key)) null else optString(key)
    private fun JSONObject.optDbl(key: String): Double? = if (isNull(key) || !has(key)) null else optDouble(key)

    fun user(o: JSONObject) = CommunityUser(
        id = o.getString("id"),
        email = o.getString("email"),
        name = o.getString("name"),
        isShop = o.optString("accountType") == "shop",
        shopName = o.optStr("shopName"),
        shopAddress = o.optStr("shopAddress"),
        openingHours = o.optStr("openingHours"),
        lat = o.optDbl("lat"),
        lon = o.optDbl("lon"),
        notifyRadiusKm = o.optDouble("notifyRadiusKm", 0.0).takeIf { !it.isNaN() } ?: 0.0,
    )

    fun listing(o: JSONObject): Listing {
        val donor = o.getJSONObject("donor")
        val pickup = o.optJSONObject("pickup")
        val reqs = o.optJSONArray("requests") ?: JSONArray()
        return Listing(
            id = o.getString("id"),
            title = o.getString("title"),
            category = o.optString("category", "OTHER"),
            quantityText = o.optString("quantityText"),
            notes = o.optString("notes"),
            itemExpiry = o.optStr("itemExpiry"),
            pickupDeadline = o.getLong("pickupDeadline"),
            areaLabel = o.optString("areaLabel"),
            claimMode = if (o.optString("claimMode") == "approval") ClaimMode.APPROVAL else ClaimMode.DIRECT,
            status = ListingStatus.of(o.getString("status")),
            donorName = donor.optString("name"),
            donorIsShop = donor.optBoolean("isShop"),
            donorOpeningHours = donor.optStr("openingHours"),
            approxLat = o.optDouble("approxLat"),
            approxLon = o.optDouble("approxLon"),
            distanceKm = o.optDbl("distanceKm"),
            distanceLabel = o.optStr("distanceLabel"),
            isMine = o.optBoolean("isMine"),
            claimedByMe = o.optBoolean("claimedByMe"),
            myRequestStatus = o.optStr("myRequestStatus"),
            pickup = pickup?.let {
                Pickup(it.getDouble("lat"), it.getDouble("lon"), it.optString("address"), it.optString("instructions"), it.optStr("code"))
            },
            claimedByName = o.optJSONObject("claimedBy")?.optString("name"),
            requests = (0 until reqs.length()).map { i ->
                val r = reqs.getJSONObject(i)
                ClaimRequest(r.getString("id"), r.optString("name"), r.optString("message"), r.optString("status"), r.optLong("createdAt"))
            },
            clientProductId = if (o.has("clientProductId") && !o.isNull("clientProductId")) o.getLong("clientProductId") else null,
            photoUrl = o.optStr("photoUrl"),
        )
    }

    fun listings(o: JSONObject): List<Listing> {
        val arr = o.optJSONArray("listings") ?: return emptyList()
        return (0 until arr.length()).map { listing(arr.getJSONObject(it)) }
    }

    fun events(o: JSONObject): List<CommunityEvent> {
        val arr = o.optJSONArray("events") ?: return emptyList()
        return (0 until arr.length()).map {
            val e = arr.getJSONObject(it)
            CommunityEvent(e.getLong("id"), e.getString("type"), e.optStr("listingId"), e.getString("message"), e.getLong("createdAt"))
        }
    }

    fun stats(o: JSONObject) = DonorStats(
        o.optInt("available"), o.optInt("reserved"), o.optInt("pickedUp"), o.optInt("expired"), o.optInt("pendingRequests"),
    )
}
