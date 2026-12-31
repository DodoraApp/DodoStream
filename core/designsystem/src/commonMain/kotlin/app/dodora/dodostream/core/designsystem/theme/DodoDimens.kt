package app.dodora.dodostream.core.designsystem.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

/** A square with the same height as this poster artwork. */
private fun DpSize.squareFromPoster(): DpSize = DpSize(height, height)

/**
 * Native dimensions on a 4 dp rhythm. Design-system components use these directly; feature code uses Dodo
 * components and only references tokens for layout gaps and component-independent spacing.
 */
object DodoDimens {
    val spacing = Spacing
    val borderRadii = BorderRadii
    val cardSizes = CardSizes
    val iconSizes = IconSizes
    val focus = Focus
    val chrome = Chrome
    val components = Components
    val stage = Stage
    val title = Title
    val player = Player
    val profiles = Profiles
    val addons = Addons

    object Spacing {
        val xs: Dp = 4.dp
        val s: Dp = 8.dp
        val m: Dp = 16.dp
        val l: Dp = 24.dp
        val xl: Dp = 32.dp
        val xxl: Dp = 48.dp
    }

    object BorderRadii {
        val s: Dp = 8.dp
        val m: Dp = 12.dp
        val l: Dp = 16.dp
        val xl: Dp = 24.dp
        val xxl: Dp = 32.dp
    }

    object CardSizes {
        /** 2:3 artwork. */
        val poster = DpSize(144.dp, 216.dp)

        /** 1:1 artwork, as tall as the poster beside it. */
        val square = poster.squareFromPoster()

        /** 16:9 artwork. */
        val landscape = DpSize(256.dp, 144.dp)

        /** The same artwork on phones, where a rail should show about three posters and one and a half landscapes. */
        val posterCompact = DpSize(112.dp, 168.dp)
        val squareCompact = posterCompact.squareFromPoster()
        val landscapeCompact = DpSize(224.dp, 126.dp)

        /** The same artwork in the rows below the pinned stage, so the next row shows a good part of its cards. */
        val posterDense = DpSize(120.dp, 180.dp)
        val squareDense = posterDense.squareFromPoster()
        val landscapeDense = DpSize(224.dp, 126.dp)

        /**
         * The least width of a card in a grid, posters and squares alike. The cards share what is left, so the last column
         * ends at the margin.
         */
        val gridPoster: Dp = 116.dp
        val gridPosterCompact: Dp = 100.dp
        val gridLandscape: Dp = 208.dp
        val gridLandscapeCompact: Dp = 152.dp

        /** 16:9 thumbnail of a media row. */
        val thumbnail = DpSize(160.dp, 90.dp)
        val thumbnailCompact = DpSize(128.dp, 72.dp)

        /** 2:3 poster in a list row. */
        val posterThumbnail = DpSize(40.dp, 60.dp)

        /**
         * Reserved caption area under a landscape card: two 14sp lines, so focus and loading never shift rows. It is a
         * minimum, so larger system font sizes are not cut off.
         */
        val captionHeight: Dp = 44.dp
    }

    object IconSizes {
        val small: Dp = 18.dp
        val medium: Dp = 24.dp
        val large: Dp = 32.dp
        val xLarge: Dp = 48.dp
    }

    object Focus {
        /** The focus ring of cards and controls. */
        val borderWidth: Dp = 3.dp

        /** Air between a floating control and its ring, so the ring frames the control instead of outlining it. */
        val ringGap: Dp = 2.dp

        /** How far a focused control or card grows on each side. A length, so wide and narrow ones grow alike. */
        val controlGrowth: Dp = 2.dp
        val cardGrowth: Dp = 3.dp

        /** How far a pressed control gives way on each side. */
        val pressDepth: Dp = 2.dp

        /** Distance a focused item keeps from the edge of its list, so its ring is whole and the next item peeks in. */
        val scrollMargin: Dp = 40.dp

        /** Opacity of the `onSurface` fill behind the ring of a focused full-width row. */
        const val ROW_FILL_ALPHA = 0.08f

        /** Opacity of the `onSurface` overlay a pressed (touched) custom control shows. */
        const val PRESSED_OVERLAY_ALPHA = 0.12f
    }

    /** Navigation chrome: the floating rail (TV, tablet landscape) and the floating tab bar (phone, tablet portrait). */
    object Chrome {
        /** Icons only. */
        val railWidth: Dp = 72.dp

        /** With focus, over the content. Fits the longest label (German "Startseite", "Bibliothek") beside its icon. */
        val railExpandedWidth: Dp = 192.dp
        val railItemHeight: Dp = 56.dp

        /** How far the backing of the open rail fades out over the content. */
        val railBackingFade: Dp = 96.dp
        val logoSize: Dp = 40.dp
        val tabBarHeight: Dp = 64.dp

        /** The most an item takes; in a narrow window all give way together. */
        val tabItemWidth: Dp = 72.dp
        val tabItemHeight: Dp = 48.dp
        val avatar: Dp = 36.dp

        /** Space between the rail edge and its items. */
        val railPadding: Dp = 8.dp
        val tabBarPadding: Dp = 8.dp

        /** The dot at an icon with news, and the edge that sets it off from the icon. */
        val newsDot: Dp = 12.dp
        val newsDotEdge: Dp = 2.dp

        /** Gap between navigation items. */
        val itemGap: Dp = 4.dp
    }

    object Components {
        val buttonHeight: Dp = 48.dp
        val chipHeight: Dp = 40.dp

        /** Minimum height of list and setting rows. */
        val rowHeight: Dp = 56.dp

        /** Gap between neighbouring chips and buttons. Wide enough for the focus ring to clear the neighbour. */
        val controlGap: Dp = 12.dp

        /** A search field beside other controls. */
        val searchWidth: Dp = 280.dp
        val messageMaxWidth: Dp = 420.dp
        val messageIconDisc: Dp = 72.dp
        val topBarHeight: Dp = 64.dp
        val dialogMaxWidth: Dp = 560.dp

        /** For a long text on a TV, where a remote cannot scroll it. */
        val dialogWideWidth: Dp = 760.dp
        val searchFieldMaxWidth: Dp = 560.dp
        val sidePanelWidth: Dp = 400.dp

        /** A code read from a sofa, and the white frame a camera needs around it. */
        val qrCode: Dp = 224.dp
        val qrQuietZone: Dp = 24.dp

        /** The logo at the top of About. */
        val aboutLogo: Dp = 72.dp

        /** The shapes behind the logo and the icons of What's New. */
        val newsLogoDisc: Dp = 112.dp
        val newsIconDisc: Dp = 48.dp

        /** The bar of a download in its row. */
        val rowProgress: Dp = 96.dp
        val progressThickness: Dp = 4.dp

        /** Readable width of a left-aligned information column over artwork (title, chips, overview). */
        val infoColumnMaxWidth: Dp = 580.dp
    }

    /** The page of one title. */
    object Title {
        /** How much of what follows shows below the header on a wide window. */
        val peek: Dp = 148.dp
        val textBottom: Dp = 28.dp

        /** On a wide window there is no navigation beside the page, so it needs more air at the edges. */
        val gutterWide: Dp = 48.dp

        /** On a narrow window the text begins this far above the lower end of the picture. */
        val narrowTextRise: Dp = 132.dp

        val portrait: Dp = 88.dp
        val personWidth: Dp = 112.dp

        /**
         * A picture behind the page is at its full strength down to [backdropDimFrom] and much weaker from
         * [backdropDimTo] on, where the captions of a row in use stand.
         */
        val backdropDimFrom: Dp = 196.dp
        val backdropDimTo: Dp = 250.dp
    }

    /** The controls over a video. */
    object Player {
        val gutter: Dp = 48.dp
        val edge: Dp = 28.dp

        /** How far the shade behind the controls runs out into the picture. */
        val fade: Dp = 64.dp

        /** What the bar and its buttons take at the bottom of the picture. */
        val controls: Dp = 156.dp

        /** The same with the buttons in two rows. */
        val controlsNarrow: Dp = 240.dp

        /** A button with room for its label. */
        val buttonWidth: Dp = 64.dp
        val labelGap: Dp = 12.dp

        /** Below the title and the time of day. */
        val belowHeading: Dp = 96.dp

        /** A finger needs more than the line it sees. */
        val seekBarHeight: Dp = 40.dp
        val seekTrack: Dp = 4.dp
        val seekTrackFocused: Dp = 8.dp
        val seekThumb: Dp = 12.dp
        val seekThumbFocused: Dp = 18.dp
        val seekRing: Dp = 3.dp

        /** Between two chapters. */
        val seekGap: Dp = 3.dp

        /** The bar for volume and brightness. */
        val levelWidth: Dp = 48.dp
        val levelTrackWidth: Dp = 6.dp
        val levelTrackHeight: Dp = 108.dp

        /** A finger that starts closer to the top or the bottom wants the bars of the system. */
        val levelDeadEdge: Dp = 32.dp

        /** How far the text at the start rises, and the soft shadow that keeps it readable on a bright picture. */
        val startRise: Dp = 10.dp
        val startShadow: Dp = 8.dp
        val startShadowDrop: Dp = 1.dp

        /** How far the badge of a button reaches beyond its upper corner, away from the symbol. */
        val badgeOverhangX: Dp = 6.dp
        val badgeOverhangY: Dp = 2.dp

        val statisticsLabel: Dp = 96.dp
        val statisticsWidth: Dp = 420.dp
    }

    object Profiles {
        val pickerAvatar: Dp = 144.dp
        val pickerAvatarCompact: Dp = 120.dp
        val pickerGap: Dp = 44.dp

        /** Width of one person in the picker: the avatar and a little more for a long name. */
        val pickerNameRoom: Dp = 16.dp

        val editAvatar: Dp = 120.dp
        val editBadge: Dp = 36.dp
        val editBadgeIcon: Dp = 16.dp

        /** One column for the name, the address and the buttons. */
        val formWidth: Dp = 400.dp
        val formLogo: Dp = 64.dp

        val panelAvatar: Dp = 56.dp
        val toneOption: Dp = 36.dp
        val symbolOption: Dp = 40.dp

        val pinDot: Dp = 16.dp
        val pinDotBorder: Dp = 2.dp
    }

    object Addons {
        val logo: Dp = 44.dp

        /** The small avatars of who uses an add-on, how far they overlap, and the edge that parts them. */
        val userAvatar: Dp = 32.dp
        val userOverlap: Dp = 8.dp
        val userEdge: Dp = 2.dp

        /** One person to switch on or off, with room for the name. */
        val userOption: Dp = 56.dp
        val userOptionWidth: Dp = 76.dp
        val userCheck: Dp = 22.dp
        val userCheckIcon: Dp = 14.dp

        /** The place for an add-on of one kind, with a dashed edge while it is empty. */
        val place: Dp = 56.dp
        val placeEdge: Dp = 2.dp
        val placeDash: Dp = 5.dp
    }

    /**
     * The Home hero and the stage it turns into. Positions are measured on a 960 x 540 dp TV; on other windows the hero
     * keeps its distance to the bottom edge, where the first row shows.
     */
    object Stage {
        // Hero for the D-pad.
        val heroReference: Dp = 540.dp
        val heroTextTop: Dp = 56.dp
        val heroActionTop: Dp = 360.dp
        val heroTextWidth: Dp = 365.dp

        val heroTitleWidth: Dp = 460.dp
        val heroLogo = DpSize(340.dp, 124.dp)

        /** How much of the first row shows below the hero. */
        val heroRowPeek: Dp = 96.dp

        // Pinned stage.
        val height: Dp = 156.dp
        val textTop: Dp = 22.dp
        val textWidth: Dp = 430.dp
        val logo = DpSize(300.dp, 44.dp)
        val pictureHeight: Dp = 270.dp

        /** Where the title of the current row rests below the top of the row area. */
        val rowMargin: Dp = 10.dp
        val rowGap: Dp = 4.dp

        /** Title, focus room, artwork and name of the lowest dense row, so that the last one can rest at the top as well. */
        val rowMinHeight: Dp = 259.dp

        // Hero for touch: what stays below it, and how far the picture reaches under the rows.
        val touchRowsWide: Dp = 289.dp
        val touchRowsNarrow: Dp = 300.dp
        val touchMinHeight: Dp = 292.dp
        val touchOverlapWide: Dp = 180.dp
        val touchOverlapNarrow: Dp = 44.dp

        /** A lower hero has no room for the description above its buttons. */
        val touchDescriptionMinHeight: Dp = 448.dp
        val touchActionBottomWide: Dp = 60.dp
        val touchTextWidth: Dp = 460.dp
        val touchLogoWide = DpSize(420.dp, 156.dp)
        val touchLogoNarrow = DpSize(260.dp, 100.dp)

        /** The width of the facts while they are not known. */
        val factsPlaceholder: Dp = 200.dp

        /** The poster of a title without a background, at its own size. */
        val poster = DpSize(256.dp, 384.dp)
        val posterNarrow = DpSize(168.dp, 252.dp)
        val posterTop: Dp = 40.dp

        val dot: Dp = 6.dp
        val dotCurrent: Dp = 24.dp

        /** The dots that turn the hero with a remote. They fit with their ring beside a poster at the edge. */
        val turnerWidth: Dp = 22.dp
        val turnerEnd: Dp = 12.dp
        val turnerArrow: Dp = 14.dp
        val factDot: Dp = 3.dp
        val factStar: Dp = 14.dp

        /** How far a finger has to move the hero before it shows the next title. */
        val swipeDistance: Dp = 56.dp
    }
}
