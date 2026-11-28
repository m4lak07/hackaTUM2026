package com.veila.legal

import android.content.Context
import com.veila.region.Region

/** Reads legal/<code>.json from assets. The only piece of this package that touches Context. */
class LegalInfoRepository(private val context: Context) {
    fun load(region: Region): LegalInfo = runCatching {
        parseLegalInfo(context.assets.open("legal/${region.code}.json").bufferedReader().use { it.readText() })
    }.getOrDefault(LegalInfo())
}
