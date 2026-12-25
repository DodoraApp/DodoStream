package app.dodora.dodostream.core.data.addons

import app.dodora.dodostream.core.model.isInstallLink
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The add-on that a website wants to install. It waits here until somebody is there to say yes or no. */
class AddonLinks {
    private val links = MutableStateFlow<String?>(null)

    /** May hold a personal key, so it never gets into a log. */
    val waiting: StateFlow<String?> = links.asStateFlow()

    /** The system opened the app with [link]. Any other kind only opens it. */
    fun open(link: String) {
        if (isInstallLink(link)) links.value = link
    }

    fun close() {
        links.value = null
    }
}
