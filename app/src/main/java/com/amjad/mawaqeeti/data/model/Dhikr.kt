package com.amjad.mawaqeeti.data.model

/** When a dhikr belongs on the screen. Where two overlap, the one named first shows. */
enum class DhikrKind { AFTER_ADHAN, MORNING, EVENING, GENERAL }

/**
 * @param text always shown in Arabic, whatever the app's language is.
 * @param count how often it is said.
 */
data class Dhikr(
    val text: String,
    val translation: String,
    val source: String,
    val sourceEn: String,
    val count: Int = 1
)

/**
 * Only verses, and hadiths graded sahih or hasan. The texts follow the narration that the source
 * names. The card has room for about 130 letters, not counting the vowel signs.
 */
object AdhkarTexts {
    private val ikhlas = Dhikr(
        "قُلْ هُوَ اللَّهُ أَحَدٌ * اللَّهُ الصَّمَدُ * لَمْ يَلِدْ وَلَمْ يُولَدْ * وَلَمْ يَكُنْ لَهُ كُفُوًا أَحَدٌ",
        "Say: He is Allah, the One; Allah, the Eternal Refuge. He neither begets nor is born, and there is none equal to Him.",
        "سورة الإخلاص، رواه أبو داود (5082)", "Surah Al-Ikhlas, Abu Dawud 5082", 3
    )
    private val falaq = Dhikr(
        "قُلْ أَعُوذُ بِرَبِّ الْفَلَقِ * مِنْ شَرِّ مَا خَلَقَ * وَمِنْ شَرِّ غَاسِقٍ إِذَا وَقَبَ * وَمِنْ شَرِّ النَّفَّاثَاتِ فِي الْعُقَدِ * وَمِنْ شَرِّ حَاسِدٍ إِذَا حَسَدَ",
        "Say: I seek refuge in the Lord of daybreak, from the evil of what He created, of darkness when it settles, of those who blow on knots, and of an envier when he envies.",
        "سورة الفلق، رواه أبو داود (5082)", "Surah Al-Falaq, Abu Dawud 5082", 3
    )
    private val nas = Dhikr(
        "قُلْ أَعُوذُ بِرَبِّ النَّاسِ * مَلِكِ النَّاسِ * إِلَٰهِ النَّاسِ * مِنْ شَرِّ الْوَسْوَاسِ الْخَنَّاسِ * الَّذِي يُوَسْوِسُ فِي صُدُورِ النَّاسِ * مِنَ الْجِنَّةِ وَالنَّاسِ",
        "Say: I seek refuge in the Lord, the King, the God of mankind, from the evil of the retreating whisperer who whispers in people's hearts, from among jinn and people.",
        "سورة الناس، رواه أبو داود (5082)", "Surah An-Nas, Abu Dawud 5082", 3
    )
    private val bismillah = Dhikr(
        "بِسْمِ اللَّهِ الَّذِي لَا يَضُرُّ مَعَ اسْمِهِ شَيْءٌ فِي الْأَرْضِ وَلَا فِي السَّمَاءِ وَهُوَ السَّمِيعُ الْعَلِيمُ",
        "In the name of Allah, with whose name nothing on earth or in heaven can cause harm. He is the All-Hearing, the All-Knowing.",
        "رواه الترمذي (3388)", "Tirmidhi 3388", 3
    )
    private val subhanAllah = Dhikr(
        "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ",
        "Glory and praise be to Allah.",
        "رواه مسلم (2692)", "Muslim 2692", 100
    )
    private val salawat = Dhikr(
        "اللَّهُمَّ صَلِّ وَسَلِّمْ عَلَى نَبِيِّنَا مُحَمَّدٍ",
        "O Allah, send blessings and peace upon our Prophet Muhammad.",
        "فضل الصلاة عليه: رواه مسلم (408)", "On its virtue: Muslim 408"
    )
    private val dunyaAndAkhira = Dhikr(
        "رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ",
        "Our Lord, give us good in this world and good in the Hereafter, and protect us from the punishment of the Fire.",
        "سورة البقرة (201)", "Quran 2:201"
    )
    private val guidance = Dhikr(
        "اللَّهُمَّ إِنِّي أَسْأَلُكَ الْهُدَى وَالتُّقَى وَالْعَفَافَ وَالْغِنَى",
        "O Allah, I ask You for guidance, piety, chastity and contentment.",
        "رواه مسلم (2721)", "Muslim 2721"
    )
    private val firmHeart = Dhikr(
        "يَا مُقَلِّبَ الْقُلُوبِ ثَبِّتْ قَلْبِي عَلَى دِينِكَ",
        "O Turner of hearts, keep my heart firm upon Your religion.",
        "رواه الترمذي (2140)", "Tirmidhi 2140"
    )

    fun of(kind: DhikrKind): List<Dhikr> = when (kind) {
        DhikrKind.AFTER_ADHAN -> afterAdhan
        DhikrKind.MORNING -> morning
        DhikrKind.EVENING -> evening
        DhikrKind.GENERAL -> general
    }

    /** Starts at the adhan with the first one, so what is said right after it comes first. */
    private val afterAdhan = listOf(
        salawat.copy(source = "رواه مسلم (384)", sourceEn = "After the adhan: Muslim 384"),
        Dhikr(
            "اللَّهُمَّ رَبَّ هَذِهِ الدَّعْوَةِ التَّامَّةِ، وَالصَّلَاةِ الْقَائِمَةِ، آتِ مُحَمَّدًا الْوَسِيلَةَ وَالْفَضِيلَةَ، وَابْعَثْهُ مَقَامًا مَحْمُودًا الَّذِي وَعَدْتَهُ",
            "O Allah, Lord of this perfect call and established prayer, grant Muhammad the intercession and favour, and raise him to the praised station You promised him.",
            "رواه البخاري (614)", "Bukhari 614"
        ),
        Dhikr(
            "أَشْهَدُ أَنْ لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، وَأَنَّ مُحَمَّدًا عَبْدُهُ وَرَسُولُهُ، رَضِيتُ بِاللَّهِ رَبًّا، وَبِمُحَمَّدٍ رَسُولًا، وَبِالْإِسْلَامِ دِينًا",
            "I bear witness that there is no god but Allah alone, without partner, and that Muhammad is His servant and messenger. I am pleased with Allah as Lord, Muhammad as messenger and Islam as religion.",
            "رواه مسلم (386)", "Muslim 386"
        ),
        Dhikr(
            "قال رسول الله ﷺ: «الدُّعَاءُ لَا يُرَدُّ بَيْنَ الْأَذَانِ وَالْإِقَامَةِ»",
            "The Messenger of Allah ﷺ said: \"A supplication made between the adhan and the iqama is not turned away.\"",
            "رواه الترمذي (212)", "Tirmidhi 212"
        ),
        dunyaAndAkhira,
        guidance,
        firmHeart
    )

    private val morning = listOf(
        Dhikr(
            "اللَّهُمَّ بِكَ أَصْبَحْنَا، وَبِكَ أَمْسَيْنَا، وَبِكَ نَحْيَا، وَبِكَ نَمُوتُ، وَإِلَيْكَ النُّشُورُ",
            "O Allah, by You we reach the morning and the evening, by You we live and die, and to You is the resurrection.",
            "رواه أبو داود (5068)", "Abu Dawud 5068"
        ),
        ikhlas, falaq, nas, bismillah,
        Dhikr(
            "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، عَدَدَ خَلْقِهِ، وَرِضَا نَفْسِهِ، وَزِنَةَ عَرْشِهِ، وَمِدَادَ كَلِمَاتِهِ",
            "Glory and praise be to Allah, as many times as the number of His creation, as pleases Him, as the weight of His Throne and the ink of His words.",
            "رواه مسلم (2726)", "Muslim 2726", 3
        ),
        subhanAllah,
        Dhikr(
            "اللَّهُمَّ إِنِّي أَسْأَلُكَ عِلْمًا نَافِعًا، وَرِزْقًا طَيِّبًا، وَعَمَلًا مُتَقَبَّلًا",
            "O Allah, I ask You for beneficial knowledge, good provision and accepted deeds.",
            "بعد صلاة الفجر، رواه ابن ماجه (925)", "After the Fajr prayer, Ibn Majah 925"
        ),
        Dhikr(
            "لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ، وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ",
            "There is no god but Allah alone, without partner. His is the dominion and His is the praise, and He has power over all things.",
            "رواه البخاري (3293) ومسلم (2691)", "Bukhari 3293, Muslim 2691", 100
        )
    )

    private val evening = listOf(
        Dhikr(
            "اللَّهُمَّ بِكَ أَمْسَيْنَا، وَبِكَ أَصْبَحْنَا، وَبِكَ نَحْيَا، وَبِكَ نَمُوتُ، وَإِلَيْكَ الْمَصِيرُ",
            "O Allah, by You we reach the evening and the morning, by You we live and die, and to You is the return.",
            "رواه ابن ماجه (3868)", "Ibn Majah 3868"
        ),
        ikhlas, falaq, nas, bismillah,
        Dhikr(
            "أَعُوذُ بِكَلِمَاتِ اللَّهِ التَّامَّاتِ مِنْ شَرِّ مَا خَلَقَ",
            "I seek refuge in the perfect words of Allah from the evil of what He has created.",
            "رواه مسلم (2709)", "Muslim 2709"
        ),
        subhanAllah
    )

    private val general = listOf(
        Dhikr(
            "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ",
            "Glory and praise be to Allah. Glory be to Allah, the Magnificent.",
            "رواه البخاري (6682) ومسلم (2694)", "Bukhari 6682, Muslim 2694"
        ),
        Dhikr(
            "أَسْتَغْفِرُ اللَّهَ وَأَتُوبُ إِلَيْهِ",
            "I ask Allah for forgiveness and turn to Him in repentance.",
            "رواه البخاري (6307)", "Bukhari 6307"
        ),
        salawat,
        Dhikr(
            "سُبْحَانَ اللَّهِ، وَالْحَمْدُ لِلَّهِ، وَلَا إِلَهَ إِلَّا اللَّهُ، وَاللَّهُ أَكْبَرُ",
            "Glory be to Allah, praise be to Allah, there is no god but Allah, and Allah is the Greatest.",
            "رواه مسلم (2695)", "Muslim 2695"
        ),
        Dhikr(
            "لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ",
            "There is no might and no power except with Allah.",
            "رواه مسلم (2704)", "Muslim 2704"
        ),
        Dhikr(
            "رَضِيتُ بِاللَّهِ رَبًّا، وَبِالْإِسْلَامِ دِينًا، وَبِمُحَمَّدٍ رَسُولًا",
            "I am pleased with Allah as Lord, Islam as religion and Muhammad as messenger.",
            "رواه أبو داود (1529)", "Abu Dawud 1529"
        ),
        dunyaAndAkhira,
        Dhikr(
            "اللَّهُمَّ أَعِنِّي عَلَى ذِكْرِكَ وَشُكْرِكَ وَحُسْنِ عِبَادَتِكَ",
            "O Allah, help me to remember You, to thank You and to worship You well.",
            "رواه أبو داود (1522)", "Abu Dawud 1522"
        ),
        Dhikr(
            "لَا إِلَٰهَ إِلَّا أَنْتَ سُبْحَانَكَ إِنِّي كُنْتُ مِنَ الظَّالِمِينَ",
            "There is no god but You, glory be to You. I was among the wrongdoers.",
            "سورة الأنبياء (87)", "Quran 21:87"
        ),
        firmHeart,
        Dhikr(
            "رَبَّنَا لَا تُزِغْ قُلُوبَنَا بَعْدَ إِذْ هَدَيْتَنَا وَهَبْ لَنَا مِنْ لَدُنْكَ رَحْمَةً إِنَّكَ أَنْتَ الْوَهَّابُ",
            "Our Lord, do not let our hearts stray after You have guided us, and grant us mercy from You. You are the Giver.",
            "سورة آل عمران (8)", "Quran 3:8"
        ),
        guidance,
        Dhikr(
            "حَسْبُنَا اللَّهُ وَنِعْمَ الْوَكِيلُ",
            "Allah is enough for us, and He is the best to trust in.",
            "سورة آل عمران (173)", "Quran 3:173"
        )
    )
}
