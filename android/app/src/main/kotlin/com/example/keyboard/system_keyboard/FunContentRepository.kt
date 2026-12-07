package com.example.keyboard.system_keyboard

object FunContentRepository {

    val categories: LinkedHashMap<String, List<String>> = linkedMapOf(
        "Funny Replies" to listOf(
            "I'm not ignoring you, I'm just in airplane mode mentally ✈️",
            "My brain has too many tabs open right now 🧠💻",
            "I'll think about it (spoiler: I'm going to nap) 😴",
            "Wait, let me pretend I'm a responsible adult for 5 minutes 😂",
            "I came, I saw, I forgot what I was doing 💀",
            "Error 404: Motivation not found today 🤷‍♂️"
        ),
        "Savage" to listOf(
            "I'd agree with you, but then we'd both be wrong 😌🔥",
            "Silence is the best answer for nonsense 💅",
            "Not everyone deserves a seat at my table 👑",
            "I don't chase, I attract. What belongs to me will simply find me ✨",
            "Keep rolling your eyes, maybe you'll find a brain back there 🙄💀",
            "Too busy watering my own grass to notice yours 🌱😎"
        ),
        "Attitude" to listOf(
            "Focused, unbothered, and leveling up 🚀",
            "Built different. Zero apologies 💯",
            "Standards high, vibes higher ✨😎",
            "Quiet moves, loud results 🏆",
            "Born to stand out, never to blend in ⚡",
            "Peace over drama, every single time ✌️"
        ),
        "Flirty" to listOf(
            "So... are you always this cute, or is today special? 😉✨",
            "Just checking in — did you miss me yet? 😏❤️",
            "You're my favorite notification of the day 📱💛",
            "Careful, keep smiling like that and I'll fall even faster 😍",
            "Coffee or tea? Actually, I'd rather just hang out with you ☕💫"
        ),
        "Starters" to listOf(
            "Quick question: what's the highlight of your week so far? ✨",
            "Unpopular opinion time — hit me with your hottest take 👀🍿",
            "If you could teleport anywhere right now, where are we going? 🌍✈️",
            "Rate your energy today from 1 to 10! ⚡",
            "What song has been stuck in your head lately? 🎵"
        ),
        "Birthday" to listOf(
            "Happy Birthday!! Wishing you endless joy, health, and cake 🎂🥳🎉",
            "Cheers to another amazing trip around the sun! Happy Birthday ✨🥂",
            "May all your biggest dreams come true this year! Have a blast 🎁🎈",
            "Happy Birthday legend! Stay awesome always 🔥👑"
        ),
        "Morning & Night" to listOf(
            "Good morning! Rise, shine, and conquer today ☀️☕✨",
            "Morning vibes! Wishing you a productive and peaceful day 🌻",
            "Good night! Rest well and recharge for tomorrow 🌙💤",
            "Sweet dreams! Catch you tomorrow 🌟🫶"
        ),
        "Festivals" to listOf(
            "Wishing you and your family happiness, peace, and prosperity! ✨🪔🎉",
            "Happy Diwali! May your life shine bright with joy and success 🪔💛",
            "Happy Holi! Wishing you a festival full of vibrant colors and laughter 🎨🌈",
            "Eid Mubarak! Wishing you peace, blessings, and joy 🌙✨",
            "Merry Christmas & Happy New Year! 🎄❄️🥳"
        ),
        "Captions" to listOf(
            "Main character energy only ✨📸",
            "Collecting moments, not things 🌍💫",
            "Proof that good vibes actually exist ✌️💛",
            "Less perfection, more authenticity 🌿✨",
            "Weekend mood: officially activated 🔥😎"
        ),
        "Slang" to listOf(
            "No cap, that's actually fire 🔥💯",
            "Say less, I'm already in 🤝",
            "It's giving main character energy 💅✨",
            "Rent free in my head 💀😂",
            "Let him cook!! 👨‍🍳🔥",
            "Big W! Love to see it 🏆"
        )
    )

    fun search(query: String): List<String> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return categories.values.flatten().take(20)
        return categories.entries
            .flatMap { (cat, items) ->
                if (cat.lowercase().contains(q)) items
                else items.filter { it.lowercase().contains(q) }
            }
            .distinct()
    }
}
