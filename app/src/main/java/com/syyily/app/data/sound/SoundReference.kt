package com.syyily.app.data.sound

import java.net.URI
import java.net.URISyntaxException

object SoundReference {
    fun validate(reference: String): String {
        val uri = try {
            URI(reference)
        } catch (_: URISyntaxException) {
            throw IllegalArgumentException("The selected sound reference is invalid.")
        }
        val scheme = uri.scheme.orEmpty()
        require(
            (scheme.equals("content", ignoreCase = true) || scheme.equals(BundledSounds.SCHEME, ignoreCase = true)) &&
                !uri.rawAuthority.isNullOrBlank(),
        ) {
            "The selected sound reference is invalid."
        }
        return reference
    }
}
