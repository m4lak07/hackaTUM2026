package com.veila.region

import android.content.Intent
import android.net.Uri

/** Opens a card's source link or dials a help number from this package, without a cross-feature import. */
object RegionIntents {
    fun dial(number: String): Intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number)))
    fun webIntent(url: String): Intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
}
