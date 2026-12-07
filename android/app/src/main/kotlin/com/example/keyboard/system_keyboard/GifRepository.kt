package com.example.keyboard.system_keyboard

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

data class GifItem(
    val id: String,
    val url: String,
    val title: String,
    val category: String,
    val tags: List<String>,
    val isSticker: Boolean = false
)

class GifRepository(private val context: Context, private val prefs: KeyboardPreferences) {

    companion object {
        val gifCategories = listOf(
            "For You",
            "Trending",
            "Most Used",
            "Funny",
            "Reactions",
            "Savage",
            "Love",
            "Friendship",
            "Attitude",
            "Memes",
            "Festival",
            "Recent",
            "Favorites"
        )

        val stickerCategories = listOf(
            "Trending Stickers",
            "Funny Stickers",
            "Reaction Stickers",
            "Love Stickers",
            "Favorites"
        )
    }

    // Curated reliable GIF & Sticker catalog with rich tags for instant offline/zero-key discovery
    private val curatedCatalog = listOf(
        // Trending & Funny (includes original 6 preserved + expanded set)
        GifItem("g1", "https://media.giphy.com/media/JIX9t2j0ZTN9S/giphy.gif", "Cat Typing Fast", "Trending", listOf("cat", "typing", "work", "busy", "funny", "meme")),
        GifItem("g2", "https://media.giphy.com/media/13CoXDiaCcCoyk/giphy.gif", "Shaq Shimmy", "Funny", listOf("dance", "happy", "funny", "excited", "comedy", "party")),
        GifItem("g3", "https://media.giphy.com/media/l3vR4CdLInXOhr3O0/giphy.gif", "Interstellar Cry", "Reactions", listOf("cry", "emotional", "sad", "reaction", "tears")),
        GifItem("g4", "https://media.giphy.com/media/26AHONQ79FdWZhAI0/giphy.gif", "Mind Blown", "Reactions", listOf("mind", "blown", "wow", "shock", "crazy", "trending")),
        GifItem("g5", "https://media.giphy.com/media/3o7TKSjRrfIPjeiVyM/giphy.gif", "Shocked Reaction", "Reactions", listOf("omg", "shock", "reaction", "what", "viral")),
        GifItem("g6", "https://media.giphy.com/media/xT0xeJpnrWC4XWblWQ/giphy.gif", "Popcorn Watching", "Memes", listOf("popcorn", "drama", "watching", "meme", "funny")),
        GifItem("g7", "https://media.giphy.com/media/10JhviFuU2gWD6/giphy.gif", "Laughing Hard", "Funny", listOf("laugh", "lol", "haha", "lmao", "comedy", "funny")),
        GifItem("g8", "https://media.giphy.com/media/ZqlvCTNHpqrio/giphy.gif", "Minions Laughing", "Funny", listOf("laugh", "minions", "haha", "comedy", "funny")),
        GifItem("g9", "https://media.giphy.com/media/3oz8xIsloV7zOmt81G/giphy.gif", "Thank You Claps", "Trending", listOf("thanks", "thank you", "clap", "appreciate", "respect")),
        GifItem("g10", "https://media.giphy.com/media/l0MYt5jPR6QX5pnqM/giphy.gif", "Celebration Dance", "Festival", listOf("party", "celebrate", "happy", "birthday", "festival", "dance")),
        GifItem("g11", "https://media.giphy.com/media/g5R9dok94mrIvplmZd/giphy.gif", "Happy Birthday", "Festival", listOf("birthday", "bday", "cake", "celebrate", "wish")),
        GifItem("g12", "https://media.giphy.com/media/26u4cqiYI30juCOGY/giphy.gif", "Winner Trophy", "Trending", listOf("win", "trophy", "congrats", "best", "success")),
        // Savage & Attitude
        GifItem("g13", "https://media.giphy.com/media/3o7btPCcdNniyf0ArS/giphy.gif", "Math Confused", "Memes", listOf("confused", "what", "math", "meme", "thinking")),
        GifItem("g14", "https://media.giphy.com/media/5xtDarqlsEW6F7F14Fq/giphy.gif", "Mic Drop", "Savage", listOf("savage", "mic drop", "attitude", "boss", "roast", "boom")),
        GifItem("g15", "https://media.giphy.com/media/62PP2yEIAZF6g/giphy.gif", "Deal With It", "Attitude", listOf("attitude", "cool", "deal with it", "swag", "boss", "savage")),
        GifItem("g16", "https://media.giphy.com/media/3oEduOnl5IHM5NRodO/giphy.gif", "Sarcastic Clap", "Savage", listOf("sarcastic", "savage", "clap", "slow clap", "roast")),
        GifItem("g17", "https://media.giphy.com/media/l0HlvtIPzPdt2usKs/giphy.gif", "Side Eye Sip", "Attitude", listOf("attitude", "tea", "sarcastic", "side eye", "okay")),
        GifItem("g18", "https://media.giphy.com/media/3o6Zt481isNVuQI1l6/giphy.gif", "Thumbs Up Cat", "Reactions", listOf("ok", "yes", "thumbs up", "cool", "good", "approved")),
        // Love & Friendship
        GifItem("g19", "https://media.giphy.com/media/l4pTdcifPZLpDjL1e/giphy.gif", "Sending Love Heart", "Love", listOf("love", "heart", "miss", "kiss", "hug", "care")),
        GifItem("g20", "https://media.giphy.com/media/3oriO0OEd9QIDdllqo/giphy.gif", "Cute Cat Hug", "Love", listOf("love", "hug", "cute", "cat", "sweet")),
        GifItem("g21", "https://media.giphy.com/media/VbawWIGNtKYwOFXF7U/giphy.gif", "Best Friends Hug", "Friendship", listOf("friend", "friendship", "hug", "bro", "bestie", "yaar")),
        GifItem("g22", "https://media.giphy.com/media/l3q2FnW3yZRJVZH2g/giphy.gif", "Bro Fist Bump", "Friendship", listOf("bro", "friend", "friendship", "respect", "team")),
        GifItem("g23", "https://media.giphy.com/media/26BRv0ThflsHCqDrG/giphy.gif", "Heart Eyes", "Love", listOf("love", "crush", "flirt", "heart", "cute")),
        GifItem("g24", "https://media.giphy.com/media/10dU7AN7xsi1I4/giphy.gif", "Fireworks Festival", "Festival", listOf("festival", "diwali", "new year", "fireworks", "celebration")),
        // Animated Stickers (transparent / sticker style)
        GifItem("s1", "https://media.giphy.com/media/fxsqOYnIMEefC/giphy.gif", "Party Parrot Sticker", "Trending Stickers", listOf("party", "dance", "parrot", "sticker", "funny"), isSticker = true),
        GifItem("s2", "https://media.giphy.com/media/3o7abKhOpu0NwenH3O/giphy.gif", "Ok Cool Sticker", "Reaction Stickers", listOf("ok", "cool", "yes", "sticker", "reaction"), isSticker = true),
        GifItem("s3", "https://media.giphy.com/media/l0MYEqEzwMWFCg8rm/giphy.gif", "Haha Laugh Sticker", "Funny Stickers", listOf("haha", "lol", "funny", "sticker"), isSticker = true),
        GifItem("s4", "https://media.giphy.com/media/26xBwdIuRJiAIqHwA/giphy.gif", "Love Heart Sticker", "Love Stickers", listOf("love", "heart", "kiss", "sticker"), isSticker = true),
        GifItem("s5", "https://media.giphy.com/media/xT5LMHxhOfscxPfIfm/giphy.gif", "Celebration Star", "Trending Stickers", listOf("celebrate", "congrats", "win", "sticker"), isSticker = true),
        GifItem("s6", "https://media.giphy.com/media/3o6ozvv0zsJskzOCbu/giphy.gif", "ROFL Sticker", "Funny Stickers", listOf("rofl", "laugh", "comedy", "sticker"), isSticker = true),
        GifItem("s7", "https://media.giphy.com/media/l41lFw057lAJQMwg0/giphy.gif", "Fire Lit Sticker", "Reaction Stickers", listOf("fire", "lit", "savage", "hot", "sticker"), isSticker = true),
        GifItem("s8", "https://media.giphy.com/media/3oEjI6SIIHBdRxXI40/giphy.gif", "Loading Think Sticker", "Funny Stickers", listOf("wait", "loading", "think", "sticker"), isSticker = true)
    )

    fun getItemsForCategory(category: String, isStickerMode: Boolean): List<GifItem> {
        if (isStickerMode) {
            return when (category) {
                "Favorites" -> {
                    val favs = prefs.getFavoriteGifs()
                    curatedCatalog.filter { it.isSticker && favs.contains(it.url) }
                        .ifEmpty { favs.mapIndexed { idx, u -> GifItem("fav_$idx", u, "Favorite", "Favorites", emptyList(), true) } }
                }
                else -> {
                    val items = curatedCatalog.filter { it.isSticker && it.category.equals(category, ignoreCase = true) }
                    if (items.isNotEmpty()) items else curatedCatalog.filter { it.isSticker }
                }
            }
        }

        val allGifs = curatedCatalog.filter { !it.isSticker }
        return when (category) {
            "Trending" -> allGifs.filter { it.category == "Trending" || it.category == "Reactions" }
            "Most Used" -> {
                val counts = prefs.getGifUsageCounts()
                if (counts.isEmpty()) allGifs.take(8)
                else {
                    val sortedUrls = counts.entries.sortedByDescending { it.value }.map { it.key }
                    sortedUrls.mapIndexed { i, url ->
                        allGifs.firstOrNull { it.url == url }
                            ?: GifItem("used_$i", url, "Most Used", "Most Used", emptyList())
                    }
                }
            }
            "Recent" -> {
                prefs.getRecentGifs().mapIndexed { i, url ->
                    curatedCatalog.firstOrNull { it.url == url }
                        ?: GifItem("rec_$i", url, "Recent GIF", "Recent", emptyList())
                }
            }
            "Favorites" -> {
                prefs.getFavoriteGifs().mapIndexed { i, url ->
                    curatedCatalog.firstOrNull { it.url == url }
                        ?: GifItem("fav_$i", url, "Favorite GIF", "Favorites", emptyList())
                }
            }
            "For You" -> {
                val counts = prefs.getGifUsageCounts()
                val favUrls = prefs.getFavoriteGifs().toSet()
                val topCategories = allGifs
                    .filter { (counts[it.url] ?: 0) > 0 || favUrls.contains(it.url) }
                    .map { it.category }
                    .toSet()
                if (topCategories.isEmpty()) allGifs
                else allGifs.sortedByDescending {
                    (counts[it.url] ?: 0) * 3 + (if (topCategories.contains(it.category)) 5 else 0) + (if (favUrls.contains(it.url)) 4 else 0)
                }
            }
            else -> allGifs.filter { it.category.equals(category, ignoreCase = true) }
        }
    }

    private val whitespaceRegex = Regex("""\s+""")
    private val tagIndex: Map<String, List<GifItem>> by lazy {
        val map = HashMap<String, MutableList<GifItem>>(128)
        for (item in curatedCatalog) {
            for (tag in item.tags) {
                map.getOrPut(tag.lowercase()) { mutableListOf() }.add(item)
            }
        }
        map
    }

    fun suggestForConversation(textBeforeCursor: String): List<GifItem> {
        val q = textBeforeCursor.lowercase().trim()
        if (q.isEmpty()) return emptyList()
        val words = q.split(whitespaceRegex).takeLast(6)
        val result = LinkedHashSet<GifItem>()
        for (w in words) {
            if (w.length < 2) continue
            tagIndex[w]?.let { result.addAll(it) }
            if (result.size >= 6) break
        }
        return result.take(6)
    }

    fun search(query: String, isStickerMode: Boolean, onResult: (List<GifItem>, String?) -> Unit) {
        val q = query.trim()
        val localMatches = curatedCatalog.filter { item ->
            (!isStickerMode || item.isSticker) &&
                (q.isEmpty() || item.title.contains(q, ignoreCase = true) || item.tags.any { it.contains(q, ignoreCase = true) } || item.category.contains(q, ignoreCase = true))
        }

        val cfg = prefs.getConfig()
        val hasGiphy = cfg.giphyApiKey.isNotBlank()
        val hasTenor = cfg.tenorApiKey.isNotBlank()

        if (q.isEmpty() || (!hasGiphy && !hasTenor)) {
            onResult(localMatches, null)
            return
        }

        Thread {
            try {
                val remote = if (hasGiphy) {
                    fetchGiphySearch(q, cfg.giphyApiKey, isStickerMode)
                } else {
                    fetchTenorSearch(q, cfg.tenorApiKey, isStickerMode)
                }
                val combined = (remote + localMatches).distinctBy { it.url }
                onResult(combined, null)
            } catch (e: Exception) {
                onResult(localMatches, "Offline or API error — showing cached matches")
            }
        }.start()
    }

    fun fetchTrendingRemote(isStickerMode: Boolean, onResult: (List<GifItem>, String?) -> Unit) {
        val cfg = prefs.getConfig()
        if (cfg.giphyApiKey.isBlank() && cfg.tenorApiKey.isBlank()) {
            onResult(getItemsForCategory(if (isStickerMode) "Trending Stickers" else "Trending", isStickerMode), null)
            return
        }
        Thread {
            try {
                val remote = if (cfg.giphyApiKey.isNotBlank()) {
                    fetchGiphyTrending(cfg.giphyApiKey, isStickerMode)
                } else {
                    fetchTenorTrending(cfg.tenorApiKey, isStickerMode)
                }
                val fallback = getItemsForCategory(if (isStickerMode) "Trending Stickers" else "Trending", isStickerMode)
                onResult((remote + fallback).distinctBy { it.url }, null)
            } catch (_: Exception) {
                onResult(getItemsForCategory(if (isStickerMode) "Trending Stickers" else "Trending", isStickerMode), "Network unavailable — showing cached GIFs")
            }
        }.start()
    }

    private fun fetchGiphySearch(query: String, apiKey: String, isSticker: Boolean): List<GifItem> {
        val endpoint = if (isSticker) "stickers/search" else "gifs/search"
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://api.giphy.com/v1/$endpoint?api_key=$apiKey&q=$encoded&limit=16&rating=pg-13"
        return parseGiphyResponse(httpGet(url), isSticker)
    }

    private fun fetchGiphyTrending(apiKey: String, isSticker: Boolean): List<GifItem> {
        val endpoint = if (isSticker) "stickers/trending" else "gifs/trending"
        val url = "https://api.giphy.com/v1/$endpoint?api_key=$apiKey&limit=16&rating=pg-13"
        return parseGiphyResponse(httpGet(url), isSticker)
    }

    private fun parseGiphyResponse(jsonStr: String, isSticker: Boolean): List<GifItem> {
        val obj = JSONObject(jsonStr)
        val data = obj.getJSONArray("data")
        val list = mutableListOf<GifItem>()
        for (i in 0 until data.length()) {
            val item = data.getJSONObject(i)
            val images = item.getJSONObject("images")
            val fixed = images.optJSONObject("fixed_height") ?: images.optJSONObject("original") ?: continue
            val url = fixed.optString("url")
            if (url.isNotBlank()) {
                list.add(
                    GifItem(
                        id = item.optString("id"),
                        url = url,
                        title = item.optString("title", "GIF"),
                        category = if (isSticker) "Trending Stickers" else "Trending",
                        tags = emptyList(),
                        isSticker = isSticker
                    )
                )
            }
        }
        return list
    }

    private fun fetchTenorSearch(query: String, apiKey: String, isSticker: Boolean): List<GifItem> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val filter = if (isSticker) "&searchfilter=sticker" else ""
        val url = "https://tenor.googleapis.com/v2/search?q=$encoded&key=$apiKey&limit=16$filter"
        return parseTenorResponse(httpGet(url), isSticker)
    }

    private fun fetchTenorTrending(apiKey: String, isSticker: Boolean): List<GifItem> {
        val filter = if (isSticker) "&searchfilter=sticker" else ""
        val url = "https://tenor.googleapis.com/v2/featured?key=$apiKey&limit=16$filter"
        return parseTenorResponse(httpGet(url), isSticker)
    }

    private fun parseTenorResponse(jsonStr: String, isSticker: Boolean): List<GifItem> {
        val obj = JSONObject(jsonStr)
        val results = obj.getJSONArray("results")
        val list = mutableListOf<GifItem>()
        for (i in 0 until results.length()) {
            val item = results.getJSONObject(i)
            val media = item.optJSONObject("media_formats") ?: continue
            val gifObj = media.optJSONObject("tinygif") ?: media.optJSONObject("gif") ?: continue
            val url = gifObj.optString("url")
            if (url.isNotBlank()) {
                list.add(
                    GifItem(
                        id = item.optString("id"),
                        url = url,
                        title = item.optString("content_description", "GIF"),
                        category = if (isSticker) "Trending Stickers" else "Trending",
                        tags = emptyList(),
                        isSticker = isSticker
                    )
                )
            }
        }
        return list
    }

    private fun httpGet(urlStr: String): String {
        val conn = URL(urlStr).openConnection() as HttpURLConnection
        conn.connectTimeout = 6000
        conn.readTimeout = 6000
        conn.requestMethod = "GET"
        return conn.inputStream.bufferedReader().use { it.readText() }
    }

    // --- Disk Cache for instant sharing & offline reuse ---
    fun getOrDownloadMediaFile(mediaUrl: String, isSticker: Boolean): File {
        val dir = File(context.cacheDir, if (isSticker) "stickers" else "gifs")
        if (!dir.exists()) dir.mkdirs()

        val ext = when {
            mediaUrl.contains(".webp", ignoreCase = true) -> "webp"
            mediaUrl.contains(".png", ignoreCase = true) -> "png"
            else -> "gif"
        }
        val hash = sha256(mediaUrl).take(20)
        val cachedFile = File(dir, "media_$hash.$ext")
        if (cachedFile.exists() && cachedFile.length() > 100) {
            cachedFile.setLastModified(System.currentTimeMillis())
            return cachedFile
        }

        val conn = URL(mediaUrl).openConnection() as HttpURLConnection
        conn.connectTimeout = 8000
        conn.readTimeout = 10000
        conn.connect()
        conn.inputStream.use { input ->
            FileOutputStream(cachedFile).use { output ->
                input.copyTo(output)
            }
        }
        trimCacheIfNeeded(dir, maxBytes = 40L * 1024L * 1024L)
        return cachedFile
    }

    private fun trimCacheIfNeeded(dir: File, maxBytes: Long) {
        val files = dir.listFiles()?.toList() ?: return
        var total = files.sumOf { it.length() }
        if (total <= maxBytes) return
        val oldestFirst = files.sortedBy { it.lastModified() }
        for (f in oldestFirst) {
            val len = f.length()
            if (f.delete()) {
                total -= len
                if (total <= maxBytes * 0.8) break
            }
        }
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
