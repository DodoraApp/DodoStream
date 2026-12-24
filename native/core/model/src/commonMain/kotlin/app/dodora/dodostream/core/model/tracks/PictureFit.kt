package app.dodora.dodostream.core.model.tracks

/** How a picture that has another shape than the screen is shown. */
enum class PictureFit {
    /** All of it, with bars. */
    Whole,

    /** Without bars, and without what lies beyond the edge. */
    Fill,
}
