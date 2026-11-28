package com.veila.region

/** A jurisdiction whose rules the entry screens show. The UI calls this "place". */
enum class Region { GERMANY, SPAIN, US_CALIFORNIA, US_FLORIDA, NETHERLANDS, FRANCE }

enum class CardTopic { AUDIO, PHOTOS, MEDICAL }

/**
 * How risky this kind of evidence is in this region. Drives behaviour (offering a written
 * note instead), not just wording. Missing data is [UNKNOWN], which counts as risky.
 */
enum class Risk { OK, LIMITED, RISKY, UNKNOWN }

/** One topic in one region. [status] and [text] are the exact approved wording. */
data class LegalCard(
    val topic: CardTopic,
    val risk: Risk,
    val status: String,
    val text: String,
    val sources: List<String> = emptyList(),
    /** Used instead of [sources] when there is no URL, e.g. "General practice". */
    val sourceNote: String? = null,
    val lastChecked: String,
    val reviewedByLawyer: Boolean = false,
)

data class HelpNumber(val label: String, val number: String)

/** One object per region. Adding a region needs no new screen. */
data class RegionGuide(
    val id: Region,
    val name: String,
    val cards: List<LegalCard>,
    val help: List<HelpNumber>,
) {
    fun card(topic: CardTopic): LegalCard? = cards.firstOrNull { it.topic == topic }
}

/** Invented sample content for the HackaTUM demo. Not lawyer-reviewed. */
object RegionGuides {
    private const val CHECKED = "28 Nov 2026"

    private val germany = RegionGuide(
        id = Region.GERMANY,
        name = "Germany",
        cards = listOf(
            LegalCard(
                topic = CardTopic.AUDIO, risk = Risk.RISKY,
                status = "Can be a crime",
                text = "Recording private speech without permission, or sharing that recording, " +
                    "can mean up to 3 years in prison. A court may still use it in some cases. " +
                    "Get advice first.",
                sources = listOf(
                    "https://www.gesetze-im-internet.de/stgb/__201.html",
                    "https://dost-rechtsanwalt.de/heimliche-tonaufnahme-beweismittel/",
                ),
                lastChecked = CHECKED,
            ),
            LegalCard(
                topic = CardTopic.PHOTOS, risk = Risk.OK,
                status = "Can help",
                text = "Photos can be evidence. A medical record may carry more weight.",
                sources = listOf(
                    "https://mieterschutz.bund.de/WebS/hilfeinfo/DE/EigeneRechteKennen/Strafverfahren/Strafverfahren_node.html",
                ),
                lastChecked = CHECKED,
            ),
            LegalCard(
                topic = CardTopic.MEDICAL, risk = Risk.OK,
                status = "As soon as you can",
                text = "Injuries and traces can be secured without reporting to police first.",
                sources = listOf(
                    "https://tu-dresden.de/med/mf/rem/das-institut/gewaltschutzambulanz/vertrauliche-spurensicherung",
                ),
                lastChecked = CHECKED,
            ),
        ),
        help = listOf(
            HelpNumber("Police", "110"),
            HelpNumber("Emergency", "112"),
            HelpNumber("Violence against women", "116 016"),
            HelpNumber("Violence against men", "0800 1239900"),
        ),
    )

    private val spain = RegionGuide(
        id = Region.SPAIN,
        name = "Spain",
        cards = listOf(
            LegalCard(
                topic = CardTopic.AUDIO, risk = Risk.LIMITED,
                status = "Your own conversations",
                text = "Recording a conversation you take part in does not break communication " +
                    "secrecy. Do not record others or publish it.",
                sources = listOf("https://abogadaviolenciadegenero.com/en/how-to-prove-gender-violence-evidence-guide/"),
                lastChecked = CHECKED,
            ),
            LegalCard(
                topic = CardTopic.PHOTOS, risk = Risk.OK,
                status = "Can help",
                text = "Keep the original photos. Also ask a doctor for an injury report.",
                sources = listOf("https://abogadaviolenciadegenero.com/en/how-to-prove-gender-violence-evidence-guide/"),
                lastChecked = CHECKED,
            ),
            LegalCard(
                topic = CardTopic.MEDICAL, risk = Risk.OK,
                status = "As soon as you can",
                text = "Designated hospitals can do forensic examinations. Ask whether you must " +
                    "report first.",
                sources = listOf("https://violencia-sexual.info/en/where-to-go/"),
                lastChecked = CHECKED,
            ),
        ),
        help = listOf(
            HelpNumber("Emergency", "112"),
            HelpNumber("Violence against women", "016"),
            HelpNumber("WhatsApp", "600 000 016"),
        ),
    )

    private val californiaPhotos = LegalCard(
        topic = CardTopic.PHOTOS, risk = Risk.OK,
        status = "Can help",
        text = "Keep the originals, with date and time.",
        sourceNote = "General practice",
        lastChecked = CHECKED,
    )
    private val californiaMedical = LegalCard(
        topic = CardTopic.MEDICAL, risk = Risk.OK,
        status = "As soon as you can",
        text = "You can have a forensic exam before deciding to report. You should not be " +
            "charged for it.",
        sources = listOf("https://www.survivorrightscenter.org/articles/sexual-assault-forensic-exam-cost-and-evidence-kit-rights/"),
        lastChecked = CHECKED,
    )
    private val usHelp = listOf(
        HelpNumber("Emergency", "911"),
        HelpNumber("Sexual assault", "800-656-4673"),
        HelpNumber("Domestic violence", "800-799-7233"),
    )

    private val california = RegionGuide(
        id = Region.US_CALIFORNIA,
        name = "United States › California",
        cards = listOf(
            LegalCard(
                topic = CardTopic.AUDIO, risk = Risk.LIMITED,
                status = "Allowed in certain cases",
                text = "You may record a conversation you are part of to get evidence of a " +
                    "violent felony against you or of domestic violence. Otherwise everyone " +
                    "usually has to agree.",
                sources = listOf("https://legiscan.com/CA/text/AB413/id/1570310/California-2017-AB413-Amended.html"),
                lastChecked = CHECKED,
            ),
            californiaPhotos,
            californiaMedical,
        ),
        help = usHelp,
    )

    // Florida reuses California's photos, medical and help, per the brief.
    private val florida = RegionGuide(
        id = Region.US_FLORIDA,
        name = "United States › Florida",
        cards = listOf(
            LegalCard(
                topic = CardTopic.AUDIO, risk = Risk.RISKY,
                status = "Can be a crime",
                text = "Everyone usually has to agree. There are limited exceptions, for example " +
                    "for under-18s facing abuse or violence, or messages that break a protective " +
                    "injunction. Unlawful recordings cannot be used as evidence.",
                sources = listOf("https://www.flsenate.gov/Laws/Statutes/2026/Chapter934/All"),
                lastChecked = CHECKED,
            ),
            californiaPhotos,
            californiaMedical,
        ),
        help = usHelp,
    )

    private val netherlands = RegionGuide(
        id = Region.NETHERLANDS,
        name = "Netherlands",
        cards = listOf(
            LegalCard(
                topic = CardTopic.AUDIO, risk = Risk.LIMITED,
                status = "Allowed in certain cases",
                text = "If you take part in the conversation, you may usually record it even " +
                    "without the other person's permission. Recording a conversation you are " +
                    "not part of without permission can be a crime, with up to 6 months in " +
                    "prison. A court may still decide whether to allow it as evidence.",
                sources = listOf(
                    "https://lexlint.io/l/nl-wetboek-van-strafrecht-artt-139a-139c",
                    "https://recordinglaw.com/netherlands-recording-laws/",
                ),
                lastChecked = CHECKED,
            ),
            LegalCard(
                topic = CardTopic.PHOTOS, risk = Risk.OK,
                status = "Can help",
                text = "Photos of injuries can support a report, especially kept with their " +
                    "original file so the date stays attached. A doctor's injury statement may " +
                    "carry more weight.",
                sources = listOf("https://lawandmore.nl/mishandeling/"),
                lastChecked = CHECKED,
            ),
            LegalCard(
                topic = CardTopic.MEDICAL, risk = Risk.OK,
                status = "As soon as you can",
                text = "Centrum Seksueel Geweld can do a forensic exam and store the evidence " +
                    "without you reporting to the police first; you can decide whether to " +
                    "report later.",
                sources = listOf("https://centrumseksueelgeweld.nl/en/faqs-about-sexual-violence/"),
                lastChecked = CHECKED,
            ),
        ),
        help = listOf(
            HelpNumber("Emergency", "112"),
            HelpNumber("Police (non-emergency)", "0900-8844"),
            HelpNumber("Domestic violence (Veilig Thuis)", "0800-2000"),
        ),
    )

    private val france = RegionGuide(
        id = Region.FRANCE,
        name = "France",
        cards = listOf(
            LegalCard(
                topic = CardTopic.AUDIO, risk = Risk.RISKY,
                status = "Can be a crime",
                text = "Recording private or confidential words without the other person's " +
                    "consent can be a crime, even if you took part in the conversation - up to " +
                    "1 year in prison and a €45,000 fine (2 years between spouses or with " +
                    "sexual content). Consent can be presumed if you recorded openly and no one " +
                    "objected. Get advice first.",
                sources = listOf("https://www.legifrance.gouv.fr/codes/article_lc/LEGIARTI000049312755"),
                lastChecked = CHECKED,
            ),
            LegalCard(
                topic = CardTopic.PHOTOS, risk = Risk.OK,
                status = "Can help",
                text = "Dated photos of injuries, kept with a doctor's certificate describing " +
                    "them, carry more weight together than photos alone.",
                sources = listOf("https://kohenavocats.com/certificat-medical-violences-conjugales-preuve-plainte-2026/"),
                lastChecked = CHECKED,
            ),
            LegalCard(
                topic = CardTopic.MEDICAL, risk = Risk.OK,
                status = "As soon as you can",
                text = "A hospital's forensic unit (unité médico-judiciaire) can examine you " +
                    "and collect evidence without you filing a police report first.",
                sources = listOf("https://www.aphp.fr/actualites/violences-sexuelles-respecter-la-temporalite-des-victimes-grace-au-recueil-de-preuves"),
                lastChecked = CHECKED,
            ),
        ),
        help = listOf(
            HelpNumber("Police", "17"),
            HelpNumber("Emergency", "112"),
            HelpNumber("Violence against women", "3919"),
            HelpNumber("Emergency by SMS", "114"),
        ),
    )

    val all: List<RegionGuide> = listOf(germany, spain, california, florida, netherlands, france)

    fun of(id: Region?): RegionGuide? = all.firstOrNull { it.id == id }

    /** Null when the region is unchosen or has no card for the topic. */
    fun card(id: Region?, topic: CardTopic): LegalCard? = of(id)?.card(topic)

    /** Rule: a region or item without data treats audio as risky. */
    fun audioRisk(id: Region?): Risk = card(id, CardTopic.AUDIO)?.risk ?: Risk.UNKNOWN

    /** Offer a written note instead wherever audio is not plainly fine. */
    fun offerWrittenAlternative(id: Region?): Boolean = audioRisk(id) != Risk.OK
}

fun regionOrNull(name: String?): Region? = Region.entries.firstOrNull { it.name == name }
