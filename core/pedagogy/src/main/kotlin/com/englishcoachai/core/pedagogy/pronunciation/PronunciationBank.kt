package com.englishcoachai.core.pedagogy.pronunciation

data class SoundDrill(
    val code: String,
    val title: String,
    val ipa: String,
    val tip: String,
    val words: List<String>,
    /** Phrases à lire, de la plus simple à la plus professionnelle. */
    val sentences: List<String>,
)

/** Sons et traits prosodiques difficiles pour les francophones, avec phrases d'entraînement originales. */
object PronunciationBank {
    val drills = listOf(
        SoundDrill("TH_VOICELESS", "« th » sourd", "/θ/", "Bout de la langue entre les dents, soufflez sans faire vibrer la voix. Ce n'est ni « s » ni « f ».",
            listOf("think", "three", "thank you", "monthly"),
            listOf("Thank you for thinking of me.", "I think the third payment is due this month.", "Your monthly payment is three thousand dollars.")),
        SoundDrill("TH_VOICED", "« th » sonore", "/ð/", "Même position que /θ/, mais la voix vibre. Ce n'est pas « d » ni « z ».",
            listOf("this", "the", "other", "whether"),
            listOf("This is the other option.", "The other option is better for them.", "Whether the rate goes up or down, the payment stays the same.")),
        SoundDrill("H", "« h » aspiré", "/h/", "Expirez un petit souffle, comme pour embuer une vitre. Ne l'omettez pas.",
            listOf("home", "house", "how", "higher"),
            listOf("How is your house?", "How high is the home equity on your house?", "Higher rates may help savers but hurt homeowners.")),
        SoundDrill("I_SHORT_LONG", "Voyelles /ɪ/ et /iː/", "/ɪ/ · /iː/", "/ɪ/ est court et détendu (live) ; /iː/ est long et tendu (leave). La différence change le sens.",
            listOf("live / leave", "fill / feel", "ship / sheep"),
            listOf("Please fill in the form.", "I feel it is time to leave.", "We will need these details before the meeting.")),
        SoundDrill("ED", "Terminaison « -ed »", "/t/ · /d/ · /ɪd/", "Après un son sourd : /t/ (worked). Après un son voisé : /d/ (called). Après t ou d : /ɪd/ (wanted).",
            listOf("worked", "called", "approved", "wanted"),
            listOf("I called the bank yesterday.", "We reviewed and approved the file you submitted.", "The client wanted a fixed rate, so we locked it in.")),
        SoundDrill("R", "Le « r » anglais", "/ɹ/", "La langue ne touche rien et recule légèrement ; aucun frottement dans la gorge.",
            listOf("rate", "renewal", "credit"),
            listOf("The rate is right.", "Your renewal rate is really competitive.", "Your credit report shows a strong repayment record.")),
        SoundDrill("STRESS", "Accent tonique", "ˈ", "Une syllabe est plus forte : MORT-gage (t muet), a-MOR-ti-za-tion, de-VEL-op-ment.",
            listOf("MORTgage", "aMORtiZAtion", "deVELopment"),
            listOf("The mortgage is approved.", "Let's review the amortization period together.", "The economic development plan affects property values.")),
        SoundDrill("RHYTHM", "Rythme et intonation", "↗ ↘", "Accentuez les mots importants, réduisez les petits mots. Question fermée ↗, question ouverte ↘.",
            listOf("Do you want to renew? ↗", "When does your term end? ↘"),
            listOf("Do you want to renew?", "When does your term end?", "I'd like to walk you through your options before you decide.")),
    )

    fun drill(code: String) = drills.firstOrNull { it.code == code }
}
