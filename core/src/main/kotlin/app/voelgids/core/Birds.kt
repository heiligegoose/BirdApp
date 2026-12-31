package app.voelgids.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class LocalText(val af: String? = null, val en: String? = null)

@Serializable
data class Family(val id: String, val name: LocalText, val picture: String? = null, val hint: LocalText? = null)

@Serializable
data class Group(
    val id: String,
    val name: LocalText,
    val colour: String,
    val picture: String? = null,
    val families: List<Family>,
)

@Serializable
data class BirdNames(
    val af: String,
    val en: String,
    val scientific: String,
    @SerialName("scientific_other") val scientificOther: List<String> = emptyList(),
)

@Serializable
data class ExternalIds(@SerialName("my_list_export") val myLists: Int? = null, val ebird: String? = null)

@Serializable
data class IdentifyFacts(
    @SerialName("size_step") val sizeStep: Int,
    val colours: List<BirdColour>,
    @SerialName("seen_at") val seenAt: List<SeenAt>,
)

/** Months are 1 to 12. */
@Serializable
data class BirdMonths(val present: List<Int>, val breeding: List<Int>)

@Serializable
data class BirdText(
    val sexes: String? = null,
    val juvenile: String? = null,
    val status: String? = null,
    val habitat: String? = null,
    val food: String? = null,
    val call: String? = null,
)

/** [picture] and [callAudio] are a file name in the app's data, or a web address. */
@Serializable
data class BirdMedia(
    val picture: String? = null,
    @SerialName("picture_is_outline") val pictureIsOutline: Boolean = false,
    @SerialName("call_audio") val callAudio: String? = null,
)

@Serializable
data class Bird(
    val id: String,
    val names: BirdNames,
    @SerialName("external_ids") val externalIds: ExternalIds = ExternalIds(),
    val group: String,
    val family: String,
    @SerialName("size_cm") val sizeCm: Double? = null,
    val identify: IdentifyFacts,
    val months: BirdMonths,
    val text: Map<String, BirdText> = emptyMap(),
    val media: BirdMedia = BirdMedia(),
) {
    val afrikaans get() = text["af"] ?: BirdText()
}

@Serializable
enum class BirdColour {
    @SerialName("black") BLACK,
    @SerialName("grey") GREY,
    @SerialName("white") WHITE,
    @SerialName("brown") BROWN,
    @SerialName("red") RED,
    @SerialName("orange") ORANGE,
    @SerialName("yellow") YELLOW,
    @SerialName("green") GREEN,
    @SerialName("blue") BLUE,
}

@Serializable
enum class SeenAt {
    @SerialName("ground") GROUND,
    @SerialName("tree") TREE,
    @SerialName("air") AIR,
    @SerialName("water") WATER,
    @SerialName("wire") WIRE,
    @SerialName("feeder") FEEDER,
}

@Serializable
data class PlatePicture(val file: String, val x: Float, val y: Float, val w: Float, val h: Float, val alt: String = "")

@Serializable
data class PlateLine(val x1: Float, val y1: Float, val x2: Float, val y2: Float)

@Serializable
data class PlateLabel(val text: String, val x: Float, val y: Float, val w: Float, val sign: Boolean = false)

/** One bird on a comparison page. Positions are on a panel of 412 by 237. */
@Serializable
data class PlatePanel(
    val bird: String,
    val colour: String,
    val pictures: List<PlatePicture>,
    val lines: List<PlateLine> = emptyList(),
    val labels: List<PlateLabel> = emptyList(),
)

/** Similar birds side by side, a few to a page, with the differences pointed out. */
@Serializable
data class Plate(
    val id: String,
    val name: LocalText,
    val note: LocalText = LocalText(),
    val group: String,
    val family: String,
    val pages: List<List<PlatePanel>>,
) {
    val birdIds get() = pages.flatten().map { it.bird }
}

@Serializable
data class Place(val name: String, val lon: Double, val lat: Double, val major: Boolean = false)

@Serializable
private data class BirdFile(val format: Int, val region: String, val groups: List<Group>, val birds: List<Bird>)

/** Everything the app knows about birds, read once from its data files. */
class BirdBook(
    val region: String,
    val groups: List<Group>,
    birds: List<Bird>,
    private val areas: Map<String, Area>,
    val plates: List<Plate>,
    val places: List<Place>,
    val land: List<Area>,
) {
    val birds: List<Bird> = birds.sortedWith { a, b -> compareNames(a.names.af, b.names.af) }
    private val byId = birds.associateBy { it.id }
    private val byNumber = birds.mapNotNull { b -> b.externalIds.myLists?.let { it to b } }.toMap()
    private val byName = birds.flatMap { b -> listOf(fold(b.names.en) to b, fold(b.names.af) to b) }.toMap()
    private val groupById = groups.associateBy { it.id }

    fun bird(id: String?): Bird? = byId[id]
    fun group(id: String?): Group? = groupById[id]
    fun groupOf(bird: Bird): Group = groupById.getValue(bird.group)
    fun family(groupId: String, familyId: String): Family? = groupById[groupId]?.families?.find { it.id == familyId }
    fun area(birdId: String): Area = areas[birdId] ?: Area(emptyList())
    fun plate(id: String?): Plate? = plates.find { it.id == id }
    fun plateFor(family: String): Plate? = plates.find { it.family == family }

    /** Finds a bird from another app's list: by its number there, else by its English or Afrikaans name. */
    fun match(number: Int?, name: String): Bird? = number?.let { byNumber[it] } ?: byName[fold(name)]

    /** The name of the closest place we know. */
    fun nearestPlace(lon: Double, lat: Double): Place? = places.minByOrNull { distanceM(lat, lon, it.lat, it.lon) }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** [read] gives the text of a data file, by name. */
        fun load(read: (String) -> String): BirdBook {
            val file = json.decodeFromString<BirdFile>(read("birds.json"))
            require(file.format == 1) { "birds.json has format ${file.format}, this app reads format 1" }
            return BirdBook(
                region = file.region,
                groups = file.groups,
                birds = file.birds,
                areas = readAreas(read("ranges.geojson")).mapNotNull { (id, area) -> id?.let { it to area } }.toMap(),
                plates = json.decodeFromString(read("plates.json")),
                places = json.decodeFromString(read("places.json")),
                land = readAreas(read("land.geojson")).map { it.second },
            )
        }
    }
}
