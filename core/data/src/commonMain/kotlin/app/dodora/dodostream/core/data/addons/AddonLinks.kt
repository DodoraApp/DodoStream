package app.dodora.dodostream.core.data.addons

import app.dodora.dodostream.core.model.AppLink
import app.dodora.dodostream.core.model.appLink
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The link the system opened the app with: an add-on that a website wants to install, or a page to show. It waits here
 * until somebody is there. A newer one takes its place.
 */
class AddonLinks {
    private val links = MutableStateFlow<AppLink?>(null)

    /** May hold a personal key, so it never gets into a log. */
    val waiting: StateFlow<AppLink?> = links.asStateFlow()

    /** The system opened the app with [link]. Any other kind only opens it. */
    fun open(link: String) {
        appLink(link)?.let { links.value = it }
    }

    fun close() {
        links.value = null
    }
}
