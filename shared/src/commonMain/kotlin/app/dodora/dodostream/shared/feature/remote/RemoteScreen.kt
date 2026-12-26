package app.dodora.dodostream.shared.feature.remote

import kotlinx.serialization.Serializable

// Everything the page on the phone draws, in finished words. The page knows neither add-ons nor profiles: it shows the
// rows and sends back the action of whatever was pressed. Everybody in the network can read it.

@Serializable
internal data class RemoteScreen(
    val device: RemoteDevice,
    val title: String,
    /** The sections of the page below, with the one that is open. Empty before a profile exists. */
    val tabs: List<RemoteTab>,
    val field: RemoteField? = null,
    val rows: List<RemoteRow>,
    /** Moves the rows, and gets all their IDs in the new order. Null when there is nothing to move. */
    val move: RemoteButton? = null,
    /** The short guide to finding and adding an add-on; null where no address is asked for. */
    val help: RemoteHelp? = null,
    /** The profile tab; null on the add-on pages. */
    val profiles: RemoteProfileView? = null,
    /** The check that marks a filled place, a chosen person and the active profile. */
    val checkIcon: String,
)

/** One section in the bar at the bottom of the page. */
@Serializable
internal data class RemoteTab(
    val label: String,
    val icon: String,
    val action: String,
    val isSelected: Boolean,
)

/** One of the kinds of add-ons that are there or still missing. */
@Serializable
internal data class RemotePlace(
    val label: String,
    /** The name of the add-on, or whether one is needed. */
    val note: String,
    val icon: String,
    val isFilled: Boolean,
    /** Only when the address of the add-on does not hold a key. */
    val logo: String? = null,
)

/** The short guide to add-ons, shown when its summary is opened. */
@Serializable
internal data class RemoteHelp(
    val title: String,
    /** What is needed: one add-on for titles and one for streams, with optional subtitles. */
    val need: String,
    val steps: List<RemoteHelpStep>,
    val note: String,
)

@Serializable
internal data class RemoteHelpStep(
    val title: String,
    val text: String,
    val icon: String,
)

/** Which device this phone is connected to, always in sight. A press on it offers to [leave]. */
@Serializable
internal data class RemoteDevice(
    val name: String,
    val icon: String,
    /** The whole sentence, for whoever cannot see the icon. */
    val connection: String,
    val leave: RemoteButton,
)

/** What a picture says without words. [icon] is the path of an SVG with 24 units a side. */
@Serializable
internal data class RemoteMark(
    val text: String,
    val icon: String,
)

/** A text to type or to paste, and the button that sends it. */
@Serializable
internal data class RemoteField(
    val placeholder: String,
    val icon: String,
    val button: RemoteButton,
    /** On the button until the answer is there. */
    val busy: RemoteMark,
    /** Decides about the keyboard; without it the text is an address. */
    val isName: Boolean = false,
    /** For a PIN: digits only, at most [maxLength]. */
    val isPin: Boolean = false,
    val maxLength: Int? = null,
    /** A new form starts with an empty field; this makes it empty again when [id] changes. */
    val id: String? = null,
    /** The text a form starts with. */
    val value: String? = null,
)

/** A press on it shows the choices and the buttons. The lists have no default, because the phone would not get it. */
@Serializable
internal data class RemoteRow(
    val id: String,
    val title: String,
    /** Stands in for the [logo] when there is none, or it does not load. */
    val icon: String,
    val logo: String? = null,
    /** Icons alone at first, with their texts once the row is open. */
    val marks: List<RemoteMark>,
    /** More important than the marks, and in their place. */
    val about: String? = null,
    val isProblem: Boolean = false,
    /** Nobody uses it. */
    val isOff: Boolean = false,
    /** What the choices are about. The people explain themselves to whoever sees them. */
    val question: String? = null,
    val choices: List<RemoteChoice>,
    val buttons: List<RemoteButton>,
)

@Serializable
internal data class RemoteChoice(
    val text: String,
    val isOn: Boolean,
    /** What a press does, so it is another one as soon as [isOn] changes. */
    val action: String,
    /** The person this is about. A choice without one is a switch. */
    val face: RemoteFace? = null,
)

@Serializable
internal data class RemoteFace(
    val icon: String,
    val container: String,
    val content: String,
)

/** Either does an [action] or opens a [link] in another tab. */
@Serializable
internal data class RemoteButton(
    val text: String,
    val icon: String,
    val action: String? = null,
    val link: String? = null,
)

/** The profile tab: the people, a form or a PIN prompt. */
@Serializable
internal data class RemoteProfileView(
    val kind: String,
    val list: RemoteProfileList? = null,
    val edit: RemoteProfileEdit? = null,
    val pin: RemotePin? = null,
)

@Serializable
internal data class RemoteProfileList(
    val people: List<RemotePerson>,
    val add: RemoteButton,
    val editIcon: String,
    val lockIcon: String,
)

@Serializable
internal data class RemotePerson(
    val id: String,
    val name: String,
    val face: RemoteFace,
    val isActive: Boolean,
    val isLocked: Boolean,
    /** The whole sentence for whoever cannot see the lock. */
    val lockLabel: String? = null,
    /** What is there and what is missing among the add-ons this person uses. Empty once it can start. */
    val places: List<RemotePlace>,
    /** Opens the form of this profile. */
    val editAction: String,
)

@Serializable
internal data class RemoteProfileEdit(
    /** The avatar as it will look. */
    val avatar: RemoteFace,
    /** Colors and symbols. */
    val groups: List<RemoteGroup>,
    val actions: List<RemoteButton>,
)

@Serializable
internal data class RemoteGroup(
    val title: String,
    val options: List<RemoteOption>,
)

@Serializable
internal data class RemoteOption(
    val key: String,
    /** The whole text for whoever cannot see the picture. */
    val label: String,
    /** A colored disc, with or without a symbol. */
    val face: RemoteFace,
    val isSelected: Boolean,
    val action: String,
)

/** Asks for a PIN; the title and input are on the screen itself. */
@Serializable
internal data class RemotePin(
    val actions: List<RemoteButton>,
)

/** What the page says after an action. What has changed is on the next [RemoteScreen]. */
@Serializable
internal data class RemoteReply(
    /** Below the field. */
    val problem: String? = null,
    /** Shown for a moment. */
    val notice: String? = null,
    /** Beside the problem or the notice. */
    val button: RemoteButton? = null,
    /** The ID of the row to open. */
    val opened: String? = null,
)

/** What the page needs before a phone is connected. The numbers are the answers of the server to a code. */
@Serializable
internal data class RemoteStart(
    val language: String,
    /** Above the field for the code. */
    val icon: String,
    val texts: Map<String, String>,
)
