package com.clandestiny.emergency

import android.content.Intent
import android.net.Uri
import com.clandestiny.core.Coordinates
import java.util.Locale

/** Builds the intents that hand off to the phone's own dialer, SMS and email apps. */
object EmergencyIntents {
    fun dial(number: String): Intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number"))

    fun sms(phone: String, body: String): Intent =
        Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(phone))).putExtra("sms_body", body)

    fun email(address: String, subject: String, body: String): Intent =
        Intent(
            Intent.ACTION_SENDTO,
            Uri.parse("mailto:" + Uri.encode(address) + "?subject=" + Uri.encode(subject) + "&body=" + Uri.encode(body)),
        ).putExtra(Intent.EXTRA_SUBJECT, subject).putExtra(Intent.EXTRA_TEXT, body)
}

/** Message text with an OpenStreetMap link appended when a location is known. */
fun buildEmergencyMessage(base: String, location: Coordinates?, locationLabel: String): String {
    if (location == null) return base
    val lat = String.format(Locale.US, "%.5f", location.lat)
    val lon = String.format(Locale.US, "%.5f", location.lon)
    return "$base\n$locationLabel https://www.openstreetmap.org/?mlat=$lat&mlon=$lon#map=17/$lat/$lon"
}
