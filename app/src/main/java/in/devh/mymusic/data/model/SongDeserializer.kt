package `in`.devh.mymusic.data.model

import com.google.gson.*
import com.google.gson.reflect.TypeToken
import java.lang.reflect.Type

class SongDeserializer : JsonDeserializer<Song> {
    override fun deserialize(
        json: JsonElement,
        typeOfT: Type,
        context: JsonDeserializationContext
    ): Song {
        val jsonObject = json.asJsonObject

        // Handle album field - can be string or object
        val album: Album? = when {
            jsonObject.has("album") && jsonObject.get("album").isJsonObject -> {
                context.deserialize(jsonObject.get("album"), Album::class.java)
            }
            jsonObject.has("album") && jsonObject.get("album").isJsonPrimitive -> {
                // If album is a string, create an Album object with just the name
                val albumName = jsonObject.get("album").asString
                Album(id = null, name = albumName, url = null)
            }
            else -> null
        }

        // Handle artists - global search has primaryArtists and singers as strings
        val artists: Artists? = if (jsonObject.has("artists")) {
            context.deserialize(jsonObject.get("artists"), Artists::class.java)
        } else if (jsonObject.has("primaryArtists") || jsonObject.has("singers")) {
            // Construct Artists from string fields
            val primaryArtistsStr = jsonObject.get("primaryArtists")?.asString ?: ""
            val singersStr = jsonObject.get("singers")?.asString ?: ""

            val artistNames = if (primaryArtistsStr.isNotEmpty()) {
                primaryArtistsStr.split(",").map { it.trim() }
            } else {
                singersStr.split(",").map { it.trim() }
            }

            val artistList = artistNames.map { name ->
                Artist(
                    id = "",
                    name = name,
                    role = null,
                    type = null,
                    image = null,
                    url = null
                )
            }

            Artists(primary = artistList, featured = emptyList(), all = artistList)
        } else {
            null
        }

        // Handle name vs title field
        val name = when {
            jsonObject.has("name") -> jsonObject.get("name").asString
            jsonObject.has("title") -> jsonObject.get("title").asString
            else -> ""
        }

        // Parse images
        val imageListType = object : TypeToken<List<Image>>() {}.type
        val images: List<Image>? = if (jsonObject.has("image")) {
            context.deserialize(jsonObject.get("image"), imageListType)
        } else null

        // Parse download URLs
        val downloadUrlListType = object : TypeToken<List<DownloadUrl>>() {}.type
        val downloadUrls: List<DownloadUrl>? = if (jsonObject.has("downloadUrl")) {
            context.deserialize(jsonObject.get("downloadUrl"), downloadUrlListType)
        } else null

        return Song(
            id = jsonObject.get("id").asString,
            name = name,
            type = jsonObject.get("type")?.takeIf { !it.isJsonNull }?.asString,
            year = jsonObject.get("year")?.takeIf { !it.isJsonNull }?.asString,
            releaseDate = jsonObject.get("releaseDate")?.takeIf { !it.isJsonNull }?.asString,
            duration = jsonObject.get("duration")?.takeIf { !it.isJsonNull }?.asLong,
            label = jsonObject.get("label")?.takeIf { !it.isJsonNull }?.asString,
            explicitContent = jsonObject.get("explicitContent")?.takeIf { !it.isJsonNull }?.asBoolean,
            playCount = jsonObject.get("playCount")?.takeIf { !it.isJsonNull }?.asLong,
            language = jsonObject.get("language")?.takeIf { !it.isJsonNull }?.asString,
            hasLyrics = jsonObject.get("hasLyrics")?.takeIf { !it.isJsonNull }?.asBoolean,
            url = jsonObject.get("url")?.takeIf { !it.isJsonNull }?.asString,
            copyright = jsonObject.get("copyright")?.takeIf { !it.isJsonNull }?.asString,
            album = album,
            artists = artists,
            image = images,
            downloadUrl = downloadUrls,
            isFavorite = false,
            isDownloaded = false,
            localPath = null,
            downloadedAt = null
        )
    }
}

