package com.holysteps.app.data

import androidx.datastore.preferences.core.Preferences

/**
 * Walking journeys for Wellness mode: the same mechanic as the Bible journeys (your lifetime steps carry you along a
 * real route, each stop unlocks when you reach it) but along well-known walks, with a short fact at each stop.
 * Distances are the usual published lengths of the route, rounded; stop positions are approximate.
 * The stop's `reference` line holds a short fact tag (an altitude, a date) instead of a verse.
 */
val WELLNESS_JOURNEYS = listOf(
    BibleJourney(
        id = "central_park", title = "Central Park Grand Loop", emoji = "🌳",
        subtitle = "A morning in New York's famous park · about 10 km", distanceKm = 10.0, premium = false,
        stops = listOf(
            JourneyStop(0.0, "Grand Army Plaza", "You set off from the park's southeast corner, with the city traffic fading behind you.", "Fifth Avenue & 59th Street"),
            JourneyStop(2.0, "The Mall", "A long, straight promenade lined with elm trees, built for walking and being seen.", "One of the largest stands of American elms"),
            JourneyStop(3.5, "Bethesda Terrace", "A stone terrace above the lake, one of the park's best-loved meeting places.", "Opened in the 1860s"),
            JourneyStop(5.0, "Bow Bridge & The Ramble", "A graceful cast-iron bridge, then a tangle of woodland paths that is a haven for birdwatchers.", "Bow Bridge dates from 1862"),
            JourneyStop(7.0, "Belvedere Castle", "A little stone castle on a rocky outcrop, with wide views across the park.", "Designed by Calvert Vaux"),
            JourneyStop(8.8, "The Reservoir", "A long, flat water loop where the city skyline rises above the trees.", "A 2.5 km track circles it"),
            JourneyStop(10.0, "Back to the start", "You have walked a full circuit of one of the world's best-known parks.", "The park covers 843 acres")
        )
    ),
    BibleJourney(
        id = "inca_trail", title = "Inca Trail to Machu Picchu", emoji = "🏔️",
        subtitle = "Four days through the Andes · about 43 km", distanceKm = 43.0, premium = false,
        stops = listOf(
            JourneyStop(0.0, "Kilometre 82", "The trailhead in the Urubamba valley, where porters, guides and walkers set out together.", "Starting point of the classic route"),
            JourneyStop(11.0, "Wayllabamba", "A farming village and the last place with proper facilities before the big climb.", "Camp at the end of day one"),
            JourneyStop(16.0, "Dead Woman's Pass", "The highest point of the route and the hardest climb. From here it is downhill to the cloud forest.", "4,215 m above sea level"),
            JourneyStop(22.0, "Runkuraqay", "A small round stone lookout post, built to watch the trail below.", "Inca-era ruins"),
            JourneyStop(28.0, "Phuyupatamarca", "The name means town above the clouds, and on a clear morning it earns it.", "Day three, with terraces and stone baths"),
            JourneyStop(37.0, "Wiñay Wayna", "Terraces cut into a steep hillside, and the last campsite before the finish.", "Its name means forever young"),
            JourneyStop(43.0, "Sun Gate and Machu Picchu", "You come through the Sun Gate at dawn and the lost city appears below you.", "The Inca citadel, 2,430 m")
        )
    ),
    BibleJourney(
        id = "hadrians_wall", title = "Hadrian's Wall Path", emoji = "🧱",
        subtitle = "Coast to coast across northern England · about 135 km", distanceKm = 135.0, premium = false,
        stops = listOf(
            JourneyStop(0.0, "Wallsend", "The eastern end of the wall, with a reconstructed Roman fort beside the river Tyne.", "Segedunum Roman Fort"),
            JourneyStop(20.0, "Heddon-on-the-Wall", "One of the first lengths of original wall you can walk beside, still standing after nearly two thousand years.", "Built from about AD 122"),
            JourneyStop(40.0, "Chesters", "A cavalry fort on the river North Tyne, with the ruins of a Roman bathhouse.", "One of the best-preserved Roman forts in Britain"),
            JourneyStop(58.0, "Housesteads", "A fort on a high ridge, with the wall rolling away along the crags on both sides.", "The most complete Roman fort in Britain"),
            JourneyStop(76.0, "Walltown Crags", "Dramatic cliffs where the wall follows the edge of the Whin Sill.", "Some of the highest surviving sections"),
            JourneyStop(88.0, "Birdoswald", "The last Roman fort before the Solway lowlands, on a bluff above a river gorge.", "Close to the end of the wall's stone section"),
            JourneyStop(115.0, "Carlisle", "A walled city that was a Roman base long before it was a market town.", "Founded by the Romans as Luguvalium"),
            JourneyStop(135.0, "Bowness-on-Solway", "The path ends at the sea, looking across the Solway Firth to Scotland.", "The western end of the wall")
        )
    ),
    BibleJourney(
        id = "tour_du_mont_blanc", title = "Tour du Mont Blanc", emoji = "⛰️",
        subtitle = "France, Italy and Switzerland in one loop · about 170 km", distanceKm = 170.0, premium = true,
        stops = listOf(
            JourneyStop(0.0, "Les Houches", "The loop starts in the Chamonix valley with Western Europe's highest peak towering overhead.", "France"),
            JourneyStop(25.0, "Col du Bonhomme", "A high pass on the first big day, with a long view back down the valley.", "2,329 m"),
            JourneyStop(50.0, "Col de la Seigne", "You step across the border from France into Italy on an open grassy saddle.", "2,516 m, France to Italy"),
            JourneyStop(75.0, "Courmayeur", "A mountain town on the Italian side, good for a rest day and an espresso.", "Italy"),
            JourneyStop(100.0, "Grand Col Ferret", "The highest point of the Italian leg, and the border into Switzerland.", "2,537 m, Italy to Switzerland"),
            JourneyStop(125.0, "Champex-Lac", "A small lake village in the Swiss Alps with pine woods all around.", "Switzerland"),
            JourneyStop(150.0, "Col de Balme", "The last pass, where the whole Mont Blanc range comes into view in one sweep.", "2,191 m, Switzerland to France"),
            JourneyStop(170.0, "Back at Les Houches", "You close the loop after crossing three countries on foot.", "A full circuit of the Mont Blanc massif")
        )
    ),
    BibleJourney(
        id = "appalachian_trail", title = "The Appalachian Trail", emoji = "🥾",
        subtitle = "Georgia to Maine · about 3,520 km", distanceKm = 3520.0, premium = true,
        stops = listOf(
            JourneyStop(0.0, "Springer Mountain, Georgia", "The southern end of the trail, marked by a bronze plaque set into the rock.", "Start of the 14-state route"),
            JourneyStop(320.0, "Clingmans Dome", "In the Great Smoky Mountains, the highest point on the entire trail.", "2,025 m"),
            JourneyStop(1450.0, "Shenandoah National Park", "A ridge-top stretch through Virginia, with views over farmland on both sides.", "Skyline Drive runs alongside"),
            JourneyStop(1650.0, "Harpers Ferry, West Virginia", "A historic river town and the trail's unofficial halfway point, home of the Appalachian Trail Conservancy.", "Where the Potomac and Shenandoah rivers meet"),
            JourneyStop(2250.0, "Bear Mountain, New York", "The lowest point on the whole trail sits close to here, within sight of the Hudson.", "Roughly 38 m above sea level"),
            JourneyStop(2950.0, "White Mountains, New Hampshire", "Rocky, exposed peaks above the treeline, with some of the toughest and most beautiful walking on the trail.", "Mount Washington is nearby"),
            JourneyStop(3520.0, "Mount Katahdin, Maine", "The end of the trail on a bare granite summit. Thousands of walkers have touched the sign here.", "1,600 m")
        )
    )
)

/** Every journey in the app: the Bible ones and the Wellness ones. */
val ALL_JOURNEYS: List<BibleJourney> get() = BIBLE_JOURNEYS + WELLNESS_JOURNEYS

/** The journeys offered in [mode]. */
fun journeysFor(mode: ContentMode): List<BibleJourney> =
    if (mode.isFaith) BIBLE_JOURNEYS else WELLNESS_JOURNEYS

fun defaultJourneyId(mode: ContentMode): String = journeysFor(mode).first().id

// Each mode keeps its own active journey so flipping Faith on and off loses no progress.
internal fun Preferences.contentMode(): ContentMode = ContentMode.fromName(this[PrefKeys.CONTENT_MODE])
internal fun Preferences.journeyIdKey() = if (contentMode().isFaith) PrefKeys.JOURNEY_ID else PrefKeys.WELLNESS_JOURNEY_ID
internal fun Preferences.journeyStartKey() = if (contentMode().isFaith) PrefKeys.JOURNEY_START_TOTAL else PrefKeys.WELLNESS_JOURNEY_START_TOTAL
internal fun Preferences.activeJourneyId(): String = this[journeyIdKey()] ?: defaultJourneyId(contentMode())

/** Faith mode keeps the prayer list; Wellness mode keeps its own intentions list under a separate key, so neither leaks into the other. */
internal fun Preferences.requestsKey() = if (contentMode().isFaith) PrefKeys.PRAYER_REQUESTS else PrefKeys.INTENTIONS
internal fun Preferences.chatKey() = if (contentMode().isFaith) PrefKeys.CHAT_HISTORY else PrefKeys.WELLNESS_CHAT_HISTORY
internal fun Preferences.journalKey() = if (contentMode().isFaith) PrefKeys.JOURNAL_ENTRIES else PrefKeys.WELLNESS_JOURNAL_ENTRIES
