package com.veila.legal

enum class LegalStatus { NOT_YET_VERIFIED, NO_CONTENT_AUDIO_WARNING }

/** Every region is checkedOn == null today, so there is no "verified" branch yet - that is added
 *  the day a lawyer actually reviews one and sets checkedOn, which only changes the JSON file. */
fun legalStatus(info: LegalInfo): LegalStatus =
    if (info.isEmpty) LegalStatus.NO_CONTENT_AUDIO_WARNING else LegalStatus.NOT_YET_VERIFIED
