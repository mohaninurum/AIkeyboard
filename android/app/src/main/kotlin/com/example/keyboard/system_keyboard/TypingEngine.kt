package com.example.keyboard.system_keyboard

import android.graphics.PointF
import android.graphics.RectF
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

data class SuggestionResult(
    val words: List<String>,
    val autoCorrectReplacement: String? = null,
    val emojis: List<String> = emptyList(),
    val shortcutExpansion: String? = null,
    val detectedLanguage: String? = null
)

class TypingEngine(private val prefs: KeyboardPreferences) {

    private val whitespaceRegex = Regex("""\s+""")
    private val nonAzRegex = Regex("""[^a-z]""")
    private val lastTokenRegex = Regex("""([^\s]+)$""")
    private val prevWordAfterSpaceRegex = Regex("""([a-zA-Z\u0900-\u097F]+)\s+$""")
    private val composingWordRegex = Regex("""([a-zA-Z'\u0900-\u097F]+)$""")
    private val prevWordBeforeComposingRegex = Regex("""([a-zA-Z]+)\s+[a-zA-Z']+$""")

    private var cachedVocabLang: String? = null
    private var cachedVocabVersion: Int = -1
    private var cachedVocab: List<String> = emptyList()
    private var cachedVocabLowerSet: Set<String> = emptySet()

    private val englishWords = listOf(
        "the", "be", "to", "of", "and", "a", "in", "that", "have", "I", "it", "for", "not", "on", "with",
        "he", "as", "you", "do", "at", "this", "but", "his", "by", "from", "they", "we", "say", "her",
        "she", "or", "an", "will", "my", "one", "all", "would", "there", "their", "what", "so", "up",
        "out", "if", "about", "who", "get", "which", "go", "me", "when", "make", "can", "like", "time",
        "no", "just", "him", "know", "take", "people", "into", "year", "your", "good", "some", "could",
        "them", "see", "other", "than", "then", "now", "look", "only", "come", "its", "over", "think",
        "also", "back", "after", "use", "two", "how", "our", "work", "first", "well", "way", "even",
        "new", "want", "because", "any", "these", "give", "day", "most", "us", "hello", "hey", "hi",
        "morning", "night", "evening", "afternoon", "thanks", "thank", "please", "sorry", "love", "miss",
        "happy", "birthday", "congratulations", "awesome", "amazing", "great", "nice", "cool", "super",
        "funny", "laugh", "smile", "friend", "friends", "family", "home", "office", "meeting", "call",
        "message", "reply", "send", "wait", "soon", "today", "tomorrow", "yesterday", "tonight", "weekend",
        "busy", "free", "ready", "done", "sure", "okay", "yes", "yeah", "nope", "maybe", "always", "never",
        "really", "actually", "literally", "definitely", "probably", "honestly", "seriously", "seriously",
        "please", "welcome", "excuse", "problem", "issue", "help", "support", "question", "answer", "idea",
        "plan", "party", "dinner", "lunch", "breakfast", "coffee", "tea", "water", "food", "pizza",
        "movie", "music", "song", "game", "play", "watch", "read", "write", "sleep", "wake", "drive",
        "travel", "trip", "flight", "train", "car", "bike", "phone", "laptop", "email", "address",
        "number", "name", "place", "city", "country", "india", "world", "life", "heart", "dream",
        "success", "peace", "joy", "hope", "luck", "wish", "bless", "festival", "diwali", "holi",
        "celebrate", "weekend", "monday", "tuesday", "wednesday", "thursday", "friday", "saturday",
        "sunday", "January", "February", "March", "April", "May", "June", "July", "August",
        "September", "October", "November", "December", "beautiful", "wonderful", "fantastic", "perfect",
        "understand", "remember", "forget", "believe", "agree", "disagree", "promise", "check", "update",
        "share", "photo", "video", "status", "story", "post", "comment", "follow", "trending", "viral"
    )

    private val hinglishAndRegionalWords = listOf(
        "hi", "bro", "bhai", "yaar", "dost", "kya", "kar", "raha", "rahi", "hai", "hain", "kaise",
        "ho", "aaj", "kal", "parso", "mera", "meri", "tera", "teri", "nahi", "haan", "hanji", "accha",
        "theek", "chal", "chalo", "kaha", "kahan", "idhar", "udhar", "jaldi", "aao", "karo", "mujhe",
        "tujhe", "hum", "tum", "aap", "baat", "batao", "bata", "sun", "suno", "dekho", "milte", "milo",
        "khana", "khaya", "paani", "chai", "ghar", "kaam", "paisa", "mast", "zabardast", "bahut",
        "badiya", "shukriya", "dhanyawad", "namaste", "subah", "raat", "shaam", "pyaar", "dil",
        "khush", "udaas", "mazak", "maza", "sahi", "galat", "bilkul", "zaroor", "abhi", "baad",
        // Nimadi & Malvi preserved from original KeyboardService
        "kai", "kathe", "jaano", "aayo", "choro", "chori", "kha", "pivo", "bhari", "motiyar", "dikra",
        "kahu", "padio", "jaye", "karto", "kay", "katha", "jana", "aana", "bhaya", "dada", "bhiya",
        "bataw", "riyo", "he", "ni", "tharo", "maro", "hove", "aai", "gai", "dikro", "rayu"
    )

    private val hindiWords = listOf(
        "नमस्ते", "नमस्कार", "कैसे", "क्या", "मैं", "तुम", "आप", "हम", "है", "हैं", "हूँ", "था", "थी", "थे",
        "नहीं", "हाँ", "ठीक", "अच्छा", "बहुत", "बढ़िया", "धन्यवाद", "शुक्रिया", "कृपया", "माफ़", "ज़रूर",
        "बिल्कुल", "सुप्रभात", "शुभ", "रात्रि", "प्रभात", "जन्मदिन", "बधाई", "प्यार", "दोस्त", "भाई", "बहन",
        "परिवार", "घर", "काम", "आज", "कल", "अभी", "समय", "खुशी", "मज़ा", "ईश्वर", "भगवान", "दीवाली", "होली",
        "भारत", "हिन्दी", "हिंदी", "चाय", "पानी", "खाना", "मिलते", "बात", "करो", "रहा", "रही", "रहे", "मेरा", "तेरा"
    )

    private val hindiTranslitMap = mapOf(
        "namaste" to "नमस्ते",
        "kya" to "क्या",
        "kaise" to "कैसे",
        "hai" to "है",
        "haan" to "हाँ",
        "nahi" to "नहीं",
        "theek" to "ठीक",
        "shukriya" to "शुक्रिया",
        "dhanyawad" to "धन्यवाद",
        "bhai" to "भाई",
        "dost" to "दोस्त",
        "pyaar" to "प्यार",
        "ghar" to "घर",
        "aaj" to "आज",
        "kal" to "कल",
        "subah" to "सुबह",
        "raat" to "रात",
        "khana" to "खाना",
        "paani" to "पानी",
        "chai" to "चाय",
        "accha" to "अच्छा",
        "bahut" to "बहुत",
        "badiya" to "बढ़िया",
        "dil" to "दिल",
        "khush" to "खुश"
    )

    private val hinglishToHindiMap = mapOf(
        "namaste" to "नमस्ते",
        "namaskar" to "नमस्कार",
        "pranam" to "प्रणाम",
        "kya" to "क्या",
        "kaise" to "कैसे",
        "kaisa" to "कैसा",
        "kaisi" to "कैसी",
        "hai" to "है",
        "hain" to "हैं",
        "hoon" to "हूँ",
        "hu" to "हूँ",
        "ho" to "हो",
        "tha" to "था",
        "thi" to "थी",
        "the" to "थे",
        "haan" to "हाँ",
        "han" to "हाँ",
        "hanji" to "हाँजी",
        "nahi" to "नहीं",
        "nhi" to "नहीं",
        "na" to "ना",
        "theek" to "ठीक",
        "thik" to "ठीक",
        "accha" to "अच्छा",
        "acha" to "अच्छा",
        "acchi" to "अच्छी",
        "shukriya" to "शुक्रिया",
        "dhanyawad" to "धन्यवाद",
        "dhanyavad" to "धन्यवाद",
        "bhai" to "भाई",
        "bhaiya" to "भैया",
        "bhiya" to "भिया",
        "behen" to "बहन",
        "dost" to "दोस्त",
        "yaar" to "यार",
        "pyaar" to "प्यार",
        "pyar" to "प्यार",
        "dil" to "दिल",
        "ghar" to "घर",
        "aaj" to "आज",
        "kal" to "कल",
        "parso" to "परसों",
        "abhi" to "अभी",
        "baad" to "बाद",
        "subah" to "सुबह",
        "shaam" to "शाम",
        "sham" to "शाम",
        "raat" to "रात",
        "suprabhat" to "सुप्रभात",
        "shubh" to "शुभ",
        "ratriy" to "रात्रि",
        "ratri" to "रात्रि",
        "khana" to "खाना",
        "paani" to "पानी",
        "pani" to "पानी",
        "chai" to "चाय",
        "bahut" to "बहुत",
        "bht" to "बहुत",
        "badiya" to "बढ़िया",
        "badhiya" to "बढ़िया",
        "mast" to "मस्त",
        "maza" to "मज़ा",
        "khush" to "खुश",
        "khushi" to "खुशी",
        "main" to "मैं",
        "mein" to "मैं",
        "hum" to "हम",
        "tum" to "तुम",
        "aap" to "आप",
        "mera" to "मेरा",
        "meri" to "मेरी",
        "mere" to "मेरे",
        "tera" to "तेरा",
        "teri" to "तेरी",
        "tere" to "तेरे",
        "hamara" to "हमारा",
        "tumhara" to "तुम्हारा",
        "aapka" to "आपका",
        "mujhe" to "मुझे",
        "mjhe" to "मुझे",
        "tujhe" to "तुझे",
        "kar" to "कर",
        "karo" to "करो",
        "karna" to "करना",
        "raha" to "रहा",
        "rahi" to "रही",
        "rahe" to "रहे",
        "chal" to "चल",
        "chalo" to "चलो",
        "aao" to "आओ",
        "aaya" to "आया",
        "aayi" to "आयी",
        "gaya" to "गया",
        "gayi" to "गयी",
        "jao" to "जाओ",
        "jana" to "जाना",
        "kaha" to "कहा",
        "kahan" to "कहाँ",
        "yahan" to "यहाँ",
        "wahan" to "वहाँ",
        "idhar" to "इधर",
        "udhar" to "उधर",
        "jaldi" to "जल्दी",
        "baat" to "बात",
        "batao" to "बताओ",
        "suno" to "सुनो",
        "dekho" to "देखो",
        "samajh" to "समझ",
        "pata" to "पता",
        "kaam" to "काम",
        "samay" to "समय",
        "paisa" to "पैसा",
        "zindagi" to "ज़िंदगी",
        "duniya" to "दुनिया",
        "bhagwan" to "भगवान",
        "ishwar" to "ईश्वर",
        "janamdin" to "जन्मदिन",
        "badhai" to "बधाई",
        "mubarak" to "मुबारक",
        "diwali" to "दीवाली",
        "holi" to "होली",
        "bharat" to "भारत",
        "hindi" to "हिन्दी",
        "maaf" to "माफ़",
        "kripya" to "कृपया",
        "zaroor" to "ज़रूर",
        "bilkul" to "बिल्कुल",
        "sahi" to "सही",
        "galat" to "गलत",
        "thoda" to "थोड़ा",
        "zyada" to "ज़्यादा",
        "bada" to "बड़ा",
        "chhota" to "छोटा",
        "naya" to "नया",
        "purana" to "पुराना",
        "ji" to "जी",
        "ram" to "राम",
        "krishna" to "कृष्ण",
        "eesu" to "ईसु",
        "isu" to "ईसु",
        "lajarya" to "लाजर्या",
        "laajarya" to "लाजर्या",
        "yeshu" to "यीशु",
        "surya" to "सूर्य",
        "ladka" to "लड़का",
        "ladki" to "लड़की",
        "parivar" to "परिवार",
        "subh" to "शुभ",
        "milte" to "मिलते",
        "milo" to "मिलो",
        "ja" to "जा",
        "aa" to "आ",
        "le" to "ले",
        "de" to "दे",
        "se" to "से",
        "ko" to "को",
        "ka" to "का",
        "ki" to "की",
        "ke" to "के",
        "me" to "में",
        "par" to "पर",
        "aur" to "और",
        "ya" to "या",
        "bhi" to "भी",
        "hi" to "ही",
        "to" to "तो",
        "ab" to "अब",
        "kab" to "कब",
        "jab" to "जब",
        "tab" to "तब",
        "kyu" to "क्यूँ",
        "kyun" to "क्यूँ",
        "kyunki" to "क्योंकि",
        "isliye" to "इसलिए",
        "lekin" to "लेकिन",
        "agar" to "अगर",
        "phir" to "फिर",
        "fir" to "फिर",
        "sab" to "सब",
        "kuch" to "कुछ",
        "koi" to "कोई"
    )

    private val commonTypos = mapOf(
        "teh" to "the",
        "adn" to "and",
        "taht" to "that",
        "waht" to "what",
        "hwat" to "what",
        "hte" to "the",
        "recieve" to "receive",
        "seperate" to "separate",
        "occured" to "occurred",
        "definately" to "definitely",
        "definatly" to "definitely",
        "tommorow" to "tomorrow",
        "tomorow" to "tomorrow",
        "becuase" to "because",
        "becasue" to "because",
        "beacuse" to "because",
        "untill" to "until",
        "wich" to "which",
        "whcih" to "which",
        "thier" to "their",
        "freind" to "friend",
        "frend" to "friend",
        "im" to "I'm",
        "i'm" to "I'm",
        "dont" to "don't",
        "didnt" to "didn't",
        "cant" to "can't",
        "wont" to "won't",
        "isnt" to "isn't",
        "arent" to "aren't",
        "wasnt" to "wasn't",
        "werent" to "weren't",
        "couldnt" to "couldn't",
        "wouldnt" to "wouldn't",
        "shouldnt" to "shouldn't",
        "ive" to "I've",
        "ill" to "I'll",
        "id" to "I'd",
        "youre" to "you're",
        "theyre" to "they're",
        "theres" to "there's",
        "whats" to "what's",
        "thats" to "that's",
        "lets" to "let's",
        "helllo" to "hello",
        "helo" to "hello",
        "thnks" to "thanks",
        "thx" to "thanks",
        "plz" to "please",
        "pls" to "please",
        "msg" to "message",
        "bday" to "birthday",
        "gud" to "good",
        "mrng" to "morning",
        "nyt" to "night",
        "luv" to "love",
        "u" to "you",
        "r" to "are",
        "kese" to "kaise",
        "nhi" to "nahi",
        "h" to "hai",
        "mjhe" to "mujhe",
        "bht" to "bahut"
    )

    private val nextWordBigrams = mapOf(
        "good" to listOf("morning", "night", "evening", "job", "luck", "idea"),
        "happy" to listOf("birthday", "new", "anniversary", "weekend", "to"),
        "thank" to listOf("you", "god", "so"),
        "thanks" to listOf("a", "so", "for", "bro", "yaar"),
        "how" to listOf("are", "is", "was", "about", "much"),
        "are" to listOf("you", "we", "they", "doing"),
        "see" to listOf("you", "ya", "tomorrow", "soon"),
        "on" to listOf("my", "the", "time", "it"),
        "my" to listOf("way", "friend", "love", "phone", "home"),
        "i" to listOf("am", "will", "have", "love", "think", "know"),
        "i'm" to listOf("on", "good", "busy", "sorry", "happy", "ready"),
        "what" to listOf("are", "is", "happened", "about", "time"),
        "where" to listOf("are", "is", "you", "we"),
        "call" to listOf("me", "you", "later", "now"),
        "let" to listOf("me", "us", "know"),
        "let's" to listOf("go", "meet", "do", "talk"),
        "kya" to listOf("kar", "hal", "hua", "baat", "scene"),
        "kaise" to listOf("ho", "hain", "aap", "bro"),
        "kar" to listOf("raha", "rahi", "rahe", "do", "lo"),
        "theek" to listOf("hai", "hoon", "tha", "bro"),
        "bahut" to listOf("badiya", "accha", "mast", "shukriya"),
        "aaj" to listOf("kya", "kal", "sham", "raat"),
        "buenos" to listOf("dias", "tardes"),
        "buenas" to listOf("noches", "tardes"),
        "bonjour" to listOf("comment", "mon", "tout"),
        "merci" to listOf("beaucoup", "bien", "mon")
    )

    fun detectLanguage(text: String): String? {
        if (text.isBlank()) return null
        if (text.any { it in '\u0900'..'\u097F' }) return "hi_IN"

        val words = text.lowercase()
            .split(whitespaceRegex)
            .map { it.replace(nonAzRegex, "") }
            .filter { it.length >= 2 }
            .takeLast(6)
        if (words.isEmpty()) return null

        val hinglishMarkers = setOf(
            "kya", "kaise", "hai", "hain", "haan", "nahi", "nhi", "bhai", "yaar", "dost",
            "aaj", "kal", "mera", "meri", "tera", "teri", "theek", "kar", "raha", "rahi",
            "chalo", "chal", "kaha", "kahan", "mujhe", "tujhe", "hum", "tum", "aap", "baat",
            "batao", "suno", "dekho", "accha", "bahut", "badiya", "shukriya", "namaste",
            "kai", "kathe", "jaano", "aayo", "choro", "chori", "bhaya", "bhiya", "dikra", "tharo", "maro"
        )

        var hingScore = 0
        for (w in words) {
            if (hinglishMarkers.contains(w)) hingScore++
        }
        return if (hingScore > 0) "hinglish" else null
    }

    fun transliterateRomanToHindi(input: String): String {
        val clean = input.trim().lowercase()
        if (clean.isEmpty() || !clean.all { it in 'a'..'z' }) return input
        hinglishToHindiMap[clean]?.let { return it }

        val sb = StringBuilder()
        var i = 0
        var prevWasConsonant = false

        val multiConsonants = listOf(
            "ksh" to "क्ष", "gy" to "ज्ञ", "sh" to "श", "chh" to "छ", "ch" to "च",
            "kh" to "ख", "gh" to "घ", "jh" to "झ", "th" to "थ", "dh" to "ध",
            "ph" to "फ", "bh" to "भ"
        )
        val singleConsonants = mapOf(
            'k' to "क", 'g' to "ग", 'c' to "च", 'j' to "ज", 't' to "त", 'd' to "द",
            'n' to "न", 'p' to "प", 'f' to "फ", 'b' to "ब", 'm' to "म", 'y' to "य",
            'r' to "र", 'l' to "ल", 'v' to "व", 'w' to "व", 's' to "स", 'h' to "ह",
            'z' to "ज़", 'q' to "क", 'x' to "क्स"
        )
        val multiVowelsInd = listOf("aa" to "आ", "ai" to "ऐ", "au" to "औ", "ee" to "ई", "oo" to "ऊ", "ri" to "ऋ")
        val singleVowelsInd = mapOf('a' to "अ", 'i' to "इ", 'u' to "उ", 'e' to "ए", 'o' to "ओ")
        val multiMatras = listOf("aa" to "ा", "ai" to "ै", "au" to "ौ", "ee" to "ी", "oo" to "ू", "ri" to "ृ")
        val singleMatras = mapOf('i' to "ि", 'u' to "ु", 'e' to "े", 'o' to "ो")

        while (i < clean.length) {
            val rest = clean.substring(i)

            // 1. Check multi-char vowel
            val mvMatch = if (prevWasConsonant) multiMatras.firstOrNull { rest.startsWith(it.first) }
            else multiVowelsInd.firstOrNull { rest.startsWith(it.first) }
            if (mvMatch != null) {
                sb.append(mvMatch.second)
                i += mvMatch.first.length
                prevWasConsonant = false
                continue
            }

            // 2. Check single vowel
            val ch = clean[i]
            if (ch in "aeiou") {
                if (prevWasConsonant) {
                    if (ch == 'a') {
                        // Trailing 'a' after consonant in 3+ letter words usually represents 'ा' (e.g. mera, lajarya)
                        if (i == clean.length - 1 && clean.length >= 3) {
                            sb.append("ा")
                        }
                    } else {
                        sb.append(singleMatras[ch] ?: "")
                    }
                } else {
                    sb.append(singleVowelsInd[ch] ?: "")
                }
                i++
                prevWasConsonant = false
                continue
            }

            // 3. Check multi-char consonant
            val mcMatch = multiConsonants.firstOrNull { rest.startsWith(it.first) }
            if (mcMatch != null) {
                if (prevWasConsonant) sb.append("्")
                sb.append(mcMatch.second)
                i += mcMatch.first.length
                prevWasConsonant = true
                continue
            }

            // 4. Single consonant
            val sc = singleConsonants[ch]
            if (sc != null) {
                if (prevWasConsonant) sb.append("्")
                sb.append(sc)
                i++
                prevWasConsonant = true
                continue
            }

            i++
            prevWasConsonant = false
        }
        return sb.toString()
    }

    fun activeVocabulary(overrideLanguage: String? = null): List<String> {
        val cfg = prefs.getConfig()
        val lang = overrideLanguage ?: cfg.activeLanguage
        val version = prefs.vocabVersion
        if (cachedVocabLang == lang && cachedVocabVersion == version && cachedVocab.isNotEmpty()) {
            return cachedVocab
        }
        val combined = LinkedHashSet<String>()
        combined.addAll(prefs.getCustomDictionary())
        when (lang) {
            "hinglish" -> {
                combined.addAll(hindiWords)
                combined.addAll(hinglishToHindiMap.values)
                combined.addAll(hinglishAndRegionalWords)
                combined.addAll(englishWords)
            }
            "hi_IN" -> {
                combined.addAll(hindiWords)
                combined.addAll(hindiTranslitMap.values)
                combined.addAll(hinglishAndRegionalWords)
                combined.addAll(englishWords)
            }
            else -> {
                combined.addAll(englishWords)
                combined.addAll(hinglishAndRegionalWords)
            }
        }
        val list = combined.toList()
        cachedVocabLang = lang
        cachedVocabVersion = version
        cachedVocab = list
        cachedVocabLowerSet = list.mapTo(HashSet(list.size * 2)) { it.lowercase() }
        return list
    }

    fun getSuggestions(textBeforeCursor: String): SuggestionResult {
        val cfg = prefs.getConfig()
        val shortcuts = prefs.getShortcuts()
        // Respect explicit Hinglish/Hindi mode; only auto-detect when in English mode
        val detectedLang = if (cfg.autoDetectLanguage && cfg.activeLanguage == "en_IN") detectLanguage(textBeforeCursor) else null
        val effectiveLang = if (cfg.activeLanguage == "hinglish" || cfg.activeLanguage == "hi_IN") {
            cfg.activeLanguage
        } else {
            detectedLang ?: cfg.activeLanguage
        }

        val trimmedEnd = textBeforeCursor.trimEnd()
        val lastToken = lastTokenRegex.find(textBeforeCursor)?.value ?: ""

        if (lastToken == "/date") {
            val today = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())
            return SuggestionResult(words = listOf(today), shortcutExpansion = today, detectedLanguage = detectedLang)
        }
        if (lastToken == "/time") {
            val now = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
            return SuggestionResult(words = listOf(now), shortcutExpansion = now, detectedLanguage = detectedLang)
        }
        if (lastToken == "/dt") {
            val dt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
            return SuggestionResult(words = listOf(dt), shortcutExpansion = dt, detectedLanguage = detectedLang)
        }
        if (lastToken.isNotEmpty() && shortcuts.containsKey(lastToken)) {
            val expanded = shortcuts[lastToken]!!
            return SuggestionResult(words = listOf(expanded), shortcutExpansion = expanded, detectedLanguage = detectedLang)
        }

        // Next-word prediction after Space
        if (textBeforeCursor.endsWith(" ")) {
            if (!cfg.nextWordPredictionEnabled) return SuggestionResult(emptyList(), detectedLanguage = detectedLang)
            val prevWord = prevWordAfterSpaceRegex.find(textBeforeCursor)?.groupValues?.getOrNull(1)?.lowercase()
            if (prevWord == null) {
                val starter = when (effectiveLang) {
                    "hinglish", "hi_IN" -> listOf("क्या", "हाँ", "कैसे", "आज")
                    else -> listOf("I", "Hi", "Yes", "Thanks")
                }
                return SuggestionResult(starter, detectedLanguage = detectedLang)
            }

            val combinedNext = LinkedHashSet<String>()
            combinedNext.addAll(prefs.getLearnedNextWords(prevWord))
            nextWordBigrams[prevWord]?.let { combinedNext.addAll(it) }
            if (combinedNext.size < 4) {
                val personalTop = prefs.getWordFrequencies().entries.sortedByDescending { it.value }.map { it.key }.take(3)
                combinedNext.addAll(personalTop)
                val defaults = when (effectiveLang) {
                    "hinglish", "hi_IN" -> listOf("है", "हो", "रहा", "भाई")
                    else -> listOf("and", "the", "to", "for")
                }
                combinedNext.addAll(defaults)
            }
            val emojis = if (cfg.emojiPredictionEnabled) EmojiRepository.predictEmojisForText(prevWord) else emptyList()
            return SuggestionResult(words = combinedNext.take(4), emojis = emojis.take(2), detectedLanguage = detectedLang)
        }

        // Composing current word (Latin or Hindi Devanagari)
        val wordMatch = composingWordRegex.find(textBeforeCursor)
        if (wordMatch == null) {
            return SuggestionResult(emptyList(), detectedLanguage = detectedLang)
        }

        val composing = wordMatch.value
        val lower = composing.lowercase()
        val vocab = activeVocabulary(effectiveLang)
        val freqs = prefs.getWordFrequencies()

        // In Hinglish mode, always put Hindi Devanagari transliteration first!
        if (cfg.activeLanguage == "hinglish" && lower.all { it in 'a'..'z' }) {
            val hindiWord = transliterateRomanToHindi(lower)
            val candidates = LinkedHashSet<String>()
            candidates.add(hindiWord)
            hinglishToHindiMap.entries
                .filter { it.key.startsWith(lower) && it.key != lower }
                .take(3)
                .forEach { candidates.add(it.value) }
            candidates.add(composing)
            val predictedEmojis = if (cfg.emojiPredictionEnabled) EmojiRepository.predictEmojisForText(trimmedEnd) else emptyList()
            return SuggestionResult(
                words = candidates.take(4),
                autoCorrectReplacement = hindiWord,
                emojis = predictedEmojis.take(2),
                detectedLanguage = "hinglish"
            )
        }

        val prevWordMatch = prevWordBeforeComposingRegex.find(textBeforeCursor)
        val prevWord = prevWordMatch?.groupValues?.getOrNull(1)?.lowercase()
        val learnedFollowers = if (prevWord != null) prefs.getLearnedNextWords(prevWord).toSet() else emptySet()
        val builtInFollowers = if (prevWord != null) (nextWordBigrams[prevWord]?.toSet() ?: emptySet()) else emptySet()

        var autoCorrect: String? = null
        if (cfg.autoCorrectEnabled) {
            autoCorrect = commonTypos[lower]
            if (autoCorrect == null && lower.length >= 4 && !cachedVocabLowerSet.contains(lower)) {
                autoCorrect = findClosestWord(lower, vocab)
            }
        }

        val candidates = LinkedHashSet<String>()
        if ((effectiveLang == "hi_IN" || effectiveLang == "hinglish") && hindiTranslitMap.containsKey(lower)) {
            candidates.add(hindiTranslitMap[lower]!!)
        }
        if (autoCorrect != null) {
            candidates.add(autoCorrect)
        }

        val prefixMatches = vocab
            .filter { it.lowercase().startsWith(lower) && !it.equals(lower, ignoreCase = true) }
            .sortedByDescending { w ->
                val lw = w.lowercase()
                val learnedBoost = if (learnedFollowers.contains(lw)) 1000 else 0
                val bigramBoost = if (builtInFollowers.contains(lw)) 500 else 0
                learnedBoost + bigramBoost + (freqs[lw] ?: 0)
            }

        candidates.addAll(prefixMatches)

        val formatted = candidates.take(4).map { w ->
            if (composing.isNotEmpty() && composing[0].isUpperCase() && w.isNotEmpty() && w[0].isLetter()) {
                w.replaceFirstChar { it.titlecase(Locale.getDefault()) }
            } else {
                w
            }
        }

        val predictedEmojis = if (cfg.emojiPredictionEnabled) {
            EmojiRepository.predictEmojisForText(trimmedEnd)
        } else emptyList()

        return SuggestionResult(
            words = formatted,
            autoCorrectReplacement = autoCorrect,
            emojis = predictedEmojis.take(2),
            detectedLanguage = detectedLang
        )
    }

    fun getAutoCorrectOnSpace(wordBeforeSpace: String): String? {
        val cfg = prefs.getConfig()
        if (wordBeforeSpace.isBlank()) return null

        val shortcuts = prefs.getShortcuts()
        if (shortcuts.containsKey(wordBeforeSpace)) return shortcuts[wordBeforeSpace]

        // In Hinglish mode, convert typed Roman word directly into Hindi Devanagari!
        if (cfg.activeLanguage == "hinglish" && wordBeforeSpace.all { it in 'a'..'z' || it in 'A'..'Z' }) {
            return transliterateRomanToHindi(wordBeforeSpace)
        }

        if (!cfg.autoCorrectEnabled) return null

        val lower = wordBeforeSpace.lowercase()
        if (commonTypos.containsKey(lower)) {
            val fixed = commonTypos[lower]!!
            return if (wordBeforeSpace[0].isUpperCase() && fixed[0].isLowerCase()) {
                fixed.replaceFirstChar { it.titlecase(Locale.getDefault()) }
            } else fixed
        }

        val vocab = activeVocabulary()
        if (lower.length >= 4 && !vocab.any { it.equals(lower, ignoreCase = true) }) {
            val closest = findClosestWord(lower, vocab)
            if (closest != null) {
                return if (wordBeforeSpace[0].isUpperCase()) {
                    closest.replaceFirstChar { it.titlecase(Locale.getDefault()) }
                } else closest
            }
        }
        return null
    }

    private fun findClosestWord(input: String, vocab: List<String>): String? {
        var best: String? = null
        var bestDist = 2 // max edit distance 1 for crisp auto-correct
        for (word in vocab) {
            if (abs(word.length - input.length) > 1) continue
            val d = editDistance(input, word.lowercase())
            if (d < bestDist) {
                bestDist = d
                best = word
                if (d == 1) break
            }
        }
        return best
    }

    private fun editDistance(a: String, b: String): Int {
        val dp = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) dp[i][0] = i
        for (j in 0..b.length) dp[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[i][j] = min(
                    min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                    dp[i - 1][j - 1] + cost
                )
            }
        }
        return dp[a.length][b.length]
    }

    // --- Swipe / Glide Typing ---
    fun decodeSwipePath(points: List<PointF>, keyBounds: Map<String, RectF>): List<String> {
        if (points.size < 3 || keyBounds.isEmpty()) return emptyList()

        // Convert raw touch points into sequence of distinct hovered letters
        val keySequence = mutableListOf<Char>()
        for (pt in points) {
            val hit = findNearestLetterKey(pt, keyBounds) ?: continue
            if (keySequence.isEmpty() || keySequence.last() != hit) {
                keySequence.add(hit)
            }
        }
        if (keySequence.size < 2) return emptyList()

        val firstChar = keySequence.first()
        val lastChar = keySequence.last()
        val seqStr = keySequence.joinToString("")
        val freqs = prefs.getWordFrequencies()

        val scored = mutableListOf<Pair<String, Float>>()
        for (word in activeVocabulary()) {
            val w = word.lowercase()
            if (w.length < 2 || !w.all { it in 'a'..'z' }) continue
            if (w.first() != firstChar && !isAdjacentKey(w.first(), firstChar, keyBounds)) continue
            if (w.last() != lastChar && !isAdjacentKey(w.last(), lastChar, keyBounds)) continue

            // Subsequence match score + length similarity
            var idx = 0
            for (ch in seqStr) {
                if (idx < w.length && w[idx] == ch) idx++
            }
            val coverage = idx.toFloat() / w.length.toFloat()
            val lenPenalty = abs(w.length - keySequence.size) * 0.08f
            val startBonus = if (w.first() == firstChar) 0.35f else 0f
            val endBonus = if (w.last() == lastChar) 0.35f else 0f
            val freqBonus = ((freqs[w] ?: 0).coerceAtMost(20)) * 0.01f
            val score = coverage + startBonus + endBonus + freqBonus - lenPenalty

            if (score > 0.75f) {
                scored.add(word to score)
            }
        }

        return scored
            .sortedByDescending { it.second }
            .map { it.first }
            .distinct()
            .take(4)
    }

    private fun findNearestLetterKey(pt: PointF, keyBounds: Map<String, RectF>): Char? {
        var bestChar: Char? = null
        var bestDist = Float.MAX_VALUE
        for ((label, rect) in keyBounds) {
            if (label.length != 1) continue
            val ch = label[0].lowercaseChar()
            if (ch !in 'a'..'z') continue
            if (rect.contains(pt.x, pt.y)) return ch
            val dist = hypot((pt.x - rect.centerX()).toDouble(), (pt.y - rect.centerY()).toDouble()).toFloat()
            if (dist < bestDist) {
                bestDist = dist
                bestChar = ch
            }
        }
        return bestChar
    }

    private fun isAdjacentKey(a: Char, b: Char, keyBounds: Map<String, RectF>): Boolean {
        val r1 = keyBounds[a.toString()] ?: keyBounds[a.uppercase()] ?: return false
        val r2 = keyBounds[b.toString()] ?: keyBounds[b.uppercase()] ?: return false
        val dist = hypot((r1.centerX() - r2.centerX()).toDouble(), (r1.centerY() - r2.centerY()).toDouble())
        return dist <= r1.width() * 1.6f
    }
}
