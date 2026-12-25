package app.dodora.dodostream.shared.feature.remote

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath

/** The lines of this icon as the path of an SVG, so that the page on the phone has the same icons as the app. */
internal fun ImageVector.svgPath(): String = root.svgPath()

private fun VectorGroup.svgPath(): String =
    joinToString("") { node ->
        when (node) {
            is VectorGroup -> node.svgPath()
            is VectorPath -> node.pathData.joinToString("") { it.svg() }
        }
    }

private fun PathNode.svg(): String =
    when (this) {
        PathNode.Close -> {
            "Z"
        }

        is PathNode.MoveTo -> {
            "M$x $y"
        }

        is PathNode.RelativeMoveTo -> {
            "m$dx $dy"
        }

        is PathNode.LineTo -> {
            "L$x $y"
        }

        is PathNode.RelativeLineTo -> {
            "l$dx $dy"
        }

        is PathNode.HorizontalTo -> {
            "H$x"
        }

        is PathNode.RelativeHorizontalTo -> {
            "h$dx"
        }

        is PathNode.VerticalTo -> {
            "V$y"
        }

        is PathNode.RelativeVerticalTo -> {
            "v$dy"
        }

        is PathNode.CurveTo -> {
            "C$x1 $y1 $x2 $y2 $x3 $y3"
        }

        is PathNode.RelativeCurveTo -> {
            "c$dx1 $dy1 $dx2 $dy2 $dx3 $dy3"
        }

        is PathNode.ReflectiveCurveTo -> {
            "S$x1 $y1 $x2 $y2"
        }

        is PathNode.RelativeReflectiveCurveTo -> {
            "s$dx1 $dy1 $dx2 $dy2"
        }

        is PathNode.QuadTo -> {
            "Q$x1 $y1 $x2 $y2"
        }

        is PathNode.RelativeQuadTo -> {
            "q$dx1 $dy1 $dx2 $dy2"
        }

        is PathNode.ReflectiveQuadTo -> {
            "T$x $y"
        }

        is PathNode.RelativeReflectiveQuadTo -> {
            "t$dx $dy"
        }

        is PathNode.ArcTo -> {
            arc(
                "A",
                horizontalEllipseRadius,
                verticalEllipseRadius,
                theta,
                isMoreThanHalf,
                isPositiveArc,
                arcStartX,
                arcStartY,
            )
        }

        is PathNode.RelativeArcTo -> {
            arc(
                "a",
                horizontalEllipseRadius,
                verticalEllipseRadius,
                theta,
                isMoreThanHalf,
                isPositiveArc,
                arcStartDx,
                arcStartDy,
            )
        }
    }

private fun arc(
    command: String,
    horizontalRadius: Float,
    verticalRadius: Float,
    turn: Float,
    isLarge: Boolean,
    isClockwise: Boolean,
    x: Float,
    y: Float,
): String = "$command$horizontalRadius $verticalRadius $turn ${if (isLarge) 1 else 0} ${if (isClockwise) 1 else 0} $x $y"
