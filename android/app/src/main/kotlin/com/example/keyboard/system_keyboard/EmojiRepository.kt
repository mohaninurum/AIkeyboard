package com.example.keyboard.system_keyboard

data class EmojiItem(
    val emoji: String,
    val keywords: List<String>,
    val category: String
)

object EmojiRepository {

    val trendingEmojis = listOf(
        "😭", "💀", "🔥", "✨", "❤️", "🫶", "🥺", "😂", "💯", "🥳", "🫡", "🤯",
        "🤝", "👀", "💅", "🚀", "🙏", "😍", "😎", "🤩", "🫠", "🤌", "🥹", "🎉"
    )

    val curatedCombos = listOf(
        "😂💀", "✨🔥💯", "🥺👉👈", "❤️‍🔥🫶", "🎉🥳🎂", "😎🔥🚀",
        "😭💔🙏", "💅✨👑", "☕💻⚡", "🌙✨💤", "🌞🌻💛", "🤝💼🏆",
        "👀🍿🔥", "🫶🥹✨", "😤💪🔥", "🇮🇳🏏🎉"
    )

    // Animated / expressive Unicode & sticker combos for quick rich reactions
    val animatedStickerCombos = listOf(
        "💥🔥⚡", "🎉🎊🥳", "💃🕺🎶", "🚀🌕✨", "🌈🦄✨", "🫶💖💫",
        "😂🤣💀", "👑😎💎", "🍕🍔🍟", "☕🥐🌞", "🎂🕯️🎈", "🏆🥇🎯"
    )

    private val catalog = listOf(
        // Smileys & Emotions
        EmojiItem("😀", listOf("grin", "happy", "smile", "joy"), "🙂"),
        EmojiItem("😂", listOf("laugh", "lol", "haha", "funny", "tears", "comedy"), "🙂"),
        EmojiItem("🤣", listOf("rofl", "laugh", "funny", "lmao", "haha"), "🙂"),
        EmojiItem("😊", listOf("smile", "blush", "happy", "warm", "sweet"), "🙂"),
        EmojiItem("😍", listOf("love", "heart", "eyes", "crush", "adore", "cute"), "🙂"),
        EmojiItem("🥰", listOf("love", "hearts", "affection", "sweet", "care"), "🙂"),
        EmojiItem("😘", listOf("kiss", "love", "muah", "flirt", "romance"), "🙂"),
        EmojiItem("😎", listOf("cool", "swag", "attitude", "sunglasses", "boss"), "🙂"),
        EmojiItem("🤩", listOf("star", "amazing", "wow", "excited", "awesome"), "🙂"),
        EmojiItem("🥳", listOf("party", "birthday", "celebrate", "congrats", "fun"), "🙂"),
        EmojiItem("😏", listOf("smirk", "flirt", "sarcastic", "attitude", "savage"), "🙂"),
        EmojiItem("😒", listOf("unamused", "annoyed", "meh", "sideeye"), "🙂"),
        EmojiItem("🙄", listOf("eyeroll", "whatever", "sarcastic", "bruh"), "🙂"),
        EmojiItem("🤔", listOf("think", "hmm", "wonder", "question", "idea"), "🙂"),
        EmojiItem("🤭", listOf("giggle", "oops", "shy", "secret"), "🙂"),
        EmojiItem("🤫", listOf("shh", "secret", "quiet"), "🙂"),
        EmojiItem("🫠", listOf("melt", "awkward", "embarrassed", "hot"), "🙂"),
        EmojiItem("😴", listOf("sleep", "tired", "night", "nap", "zzz"), "🙂"),
        EmojiItem("😭", listOf("cry", "sad", "sob", "tears", "emotional", "laugh"), "🙂"),
        EmojiItem("🥺", listOf("pleading", "puppy", "please", "cute", "sorry"), "🙂"),
        EmojiItem("🥹", listOf("touched", "proud", "happy", "tears"), "🙂"),
        EmojiItem("😡", listOf("angry", "mad", "rage", "furious"), "🙂"),
        EmojiItem("🤯", listOf("mindblown", "shock", "wow", "crazy"), "🙂"),
        EmojiItem("🫡", listOf("salute", "respect", "yes", "sir", "roger"), "🙂"),
        EmojiItem("💀", listOf("dead", "skull", "funny", "savage", "lmao"), "🙂"),
        EmojiItem("🤡", listOf("clown", "joke", "silly", "meme"), "🙂"),
        EmojiItem("👻", listOf("ghost", "boo", "spooky", "halloween"), "🙂"),
        EmojiItem("💩", listOf("poop", "crap", "funny", "silly"), "🙂"),
        // Gestures & People
        EmojiItem("👍", listOf("ok", "yes", "good", "approve", "like", "agree"), "🙂"),
        EmojiItem("👎", listOf("no", "dislike", "bad", "nope"), "🙂"),
        EmojiItem("👏", listOf("clap", "bravo", "congrats", "applause", "well"), "🙂"),
        EmojiItem("🙌", listOf("celebrate", "hooray", "praise", "win"), "🙂"),
        EmojiItem("🙏", listOf("please", "thanks", "thank", "namaste", "pray", "sorry"), "🙂"),
        EmojiItem("🤝", listOf("deal", "handshake", "agree", "friend", "team"), "🙂"),
        EmojiItem("🫶", listOf("love", "heart", "hands", "support", "care"), "🙂"),
        EmojiItem("💪", listOf("strong", "gym", "power", "fitness", "boss"), "🙂"),
        EmojiItem("✌️", listOf("peace", "bye", "victory", "chill"), "🙂"),
        EmojiItem("🤞", listOf("luck", "hope", "wish", "fingers"), "🙂"),
        EmojiItem("👌", listOf("ok", "perfect", "nice", "super"), "🙂"),
        EmojiItem("🤌", listOf("perfect", "chef", "italian", "mood"), "🙂"),
        EmojiItem("👋", listOf("hi", "hello", "bye", "hey", "wave"), "🙂"),
        EmojiItem("👀", listOf("look", "eyes", "tea", "gossip", "watch"), "🙂"),
        EmojiItem("💅", listOf("slay", "sassy", "attitude", "queen", "fabulous"), "🙂"),
        // Hearts & Symbols
        EmojiItem("❤️", listOf("love", "heart", "red", "romance", "miss"), "❤️"),
        EmojiItem("🧡", listOf("love", "orange", "heart", "warm"), "❤️"),
        EmojiItem("💛", listOf("yellow", "friend", "heart", "sunshine"), "❤️"),
        EmojiItem("💚", listOf("green", "heart", "nature"), "❤️"),
        EmojiItem("💙", listOf("blue", "heart", "trust"), "❤️"),
        EmojiItem("💜", listOf("purple", "heart", "magic"), "❤️"),
        EmojiItem("🖤", listOf("black", "heart", "dark", "mood"), "❤️"),
        EmojiItem("💔", listOf("broken", "heartbreak", "sad", "hurt"), "❤️"),
        EmojiItem("❤️‍🔥", listOf("passion", "fire", "love", "intense"), "❤️"),
        EmojiItem("💕", listOf("love", "hearts", "sweet", "couple"), "❤️"),
        EmojiItem("💖", listOf("sparkle", "love", "heart", "cute"), "❤️"),
        EmojiItem("🔥", listOf("fire", "hot", "lit", "awesome", "savage", "amazing"), "❤️"),
        EmojiItem("✨", listOf("sparkle", "magic", "shine", "pretty", "new"), "❤️"),
        EmojiItem("💯", listOf("100", "perfect", "agree", "facts", "real", "true"), "❤️"),
        EmojiItem("⚡", listOf("fast", "energy", "bolt", "power"), "❤️"),
        EmojiItem("💥", listOf("boom", "bang", "crash", "impact"), "❤️"),
        EmojiItem("✅", listOf("done", "check", "yes", "ok", "complete"), "❤️"),
        EmojiItem("❌", listOf("no", "wrong", "cancel", "stop"), "❤️"),
        // Animals & Nature
        EmojiItem("🐶", listOf("dog", "puppy", "pet", "cute"), "🐶"),
        EmojiItem("🐱", listOf("cat", "kitty", "meow", "pet"), "🐶"),
        EmojiItem("🦁", listOf("lion", "king", "brave", "boss"), "🐶"),
        EmojiItem("🦊", listOf("fox", "clever", "smart"), "🐶"),
        EmojiItem("🐼", listOf("panda", "cute", "bear"), "🐶"),
        EmojiItem("🦋", listOf("butterfly", "pretty", "fly"), "🐶"),
        EmojiItem("🦄", listOf("unicorn", "magic", "rare"), "🐶"),
        EmojiItem("🐍", listOf("snake", "savage", "fake"), "🐶"),
        EmojiItem("🐐", listOf("goat", "greatest", "legend"), "🐶"),
        EmojiItem("🌹", listOf("rose", "flower", "love", "romantic"), "🐶"),
        EmojiItem("🌸", listOf("flower", "cherry", "spring", "pretty"), "🐶"),
        EmojiItem("☀️", listOf("sun", "morning", "bright", "hot"), "🐶"),
        EmojiItem("🌙", listOf("moon", "night", "sleep", "dream"), "🐶"),
        EmojiItem("🌈", listOf("rainbow", "color", "hope", "pride"), "🐶"),
        // Food & Drink
        EmojiItem("☕", listOf("coffee", "tea", "chai", "morning", "cafe"), "🍴"),
        EmojiItem("🍵", listOf("tea", "chai", "green", "drink"), "🍴"),
        EmojiItem("🍕", listOf("pizza", "food", "hungry", "dinner", "party"), "🍴"),
        EmojiItem("🍔", listOf("burger", "food", "lunch", "hungry"), "🍴"),
        EmojiItem("🍟", listOf("fries", "snack", "food"), "🍴"),
        EmojiItem("🎂", listOf("cake", "birthday", "bday", "party", "celebrate"), "🍴"),
        EmojiItem("🍫", listOf("chocolate", "sweet", "candy"), "🍴"),
        EmojiItem("🍦", listOf("icecream", "sweet", "summer", "dessert"), "🍴"),
        EmojiItem("🍿", listOf("popcorn", "movie", "drama", "watch"), "🍴"),
        EmojiItem("🍻", listOf("cheers", "party", "drinks", "friends", "weekend"), "🍴"),
        EmojiItem("🥂", listOf("cheers", "toast", "celebrate", "congrats"), "🍴"),
        // Celebration, Travel, Work
        EmojiItem("🎉", listOf("party", "congrats", "celebrate", "birthday", "festival", "win"), "🎉"),
        EmojiItem("🎊", listOf("confetti", "party", "celebrate", "festival"), "🎉"),
        EmojiItem("🎁", listOf("gift", "present", "birthday", "surprise"), "🎉"),
        EmojiItem("🎈", listOf("balloon", "birthday", "party"), "🎉"),
        EmojiItem("🪔", listOf("diwali", "festival", "diya", "light", "happy"), "🎉"),
        EmojiItem("🏆", listOf("trophy", "win", "winner", "champion", "best"), "🎉"),
        EmojiItem("🥇", listOf("gold", "first", "win", "best"), "🎉"),
        EmojiItem("🚀", listOf("rocket", "launch", "fast", "moon", "startup", "go"), "🎉"),
        EmojiItem("✈️", listOf("flight", "travel", "trip", "vacation"), "🎉"),
        EmojiItem("🚗", listOf("car", "drive", "omw", "ride", "road"), "🎉"),
        EmojiItem("🏠", listOf("home", "house", "family"), "🎉"),
        EmojiItem("💻", listOf("laptop", "work", "code", "office", "meeting"), "🎉"),
        EmojiItem("📱", listOf("phone", "call", "text", "mobile"), "🎉"),
        EmojiItem("🎵", listOf("music", "song", "vibe", "dance"), "🎉"),
        EmojiItem("📸", listOf("photo", "camera", "selfie", "pic", "instagram"), "🎉"),
        EmojiItem("💰", listOf("money", "rich", "cash", "salary", "paid"), "🎉"),
        EmojiItem("⏰", listOf("time", "alarm", "late", "wake", "schedule"), "🎉"),
        EmojiItem("🇮🇳", listOf("india", "indian", "desh", "cricket"), "🏳"),
        EmojiItem("🇺🇸", listOf("usa", "america", "us"), "🏳"),
        EmojiItem("🇬🇧", listOf("uk", "britain", "london"), "🏳")
    )

    val categories = listOf("🕒", "🔥", "⭐", "🧩", "🙂", "❤️", "🐶", "🍴", "🎉", "🏳")

    fun getEmojisForCategory(category: String, prefs: KeyboardPreferences): List<String> {
        return when (category) {
            "🕒" -> prefs.getRecentEmojis()
            "🔥" -> trendingEmojis
            "⭐" -> prefs.getFavoriteEmojis()
            "🧩" -> prefs.getCustomEmojiCombos() + curatedCombos
            else -> catalog.filter { it.category == category }.map { it.emoji }
        }
    }

    private val whitespaceRegex = Regex("""\s+""")
    private val nonAlnumRegex = Regex("""[^a-z0-9]""")

    private val exactKeywordIndex: Map<String, List<String>> by lazy {
        val map = HashMap<String, MutableList<String>>(256)
        for (item in catalog) {
            for (kw in item.keywords) {
                map.getOrPut(kw) { mutableListOf() }.add(item.emoji)
            }
        }
        map
    }

    private val allKeywords: List<String> by lazy { exactKeywordIndex.keys.toList() }

    fun searchEmojis(query: String): List<String> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return trendingEmojis
        exactKeywordIndex[q]?.let { if (it.isNotEmpty()) return it.distinct() }
        return catalog
            .filter { item -> item.keywords.any { it.contains(q) } || item.emoji == q }
            .map { it.emoji }
            .ifEmpty { emptyList() }
    }

    fun predictEmojisForText(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        val words = text.lowercase().split(whitespaceRegex).filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        val lastWords = words.takeLast(3)
        val matches = LinkedHashSet<String>()
        for (w in lastWords.reversed()) {
            val clean = w.replace(nonAlnumRegex, "")
            if (clean.length < 2) continue
            exactKeywordIndex[clean]?.let { matches.addAll(it) }
            if (clean.length >= 3 && matches.size < 5) {
                for (kw in allKeywords) {
                    if (kw.startsWith(clean)) {
                        exactKeywordIndex[kw]?.let { matches.addAll(it) }
                        if (matches.size >= 5) break
                    }
                }
            }
        }
        return matches.take(5)
    }
}
