package app.dodora.dodostream.shared.feature.profiles

import androidx.compose.ui.graphics.vector.ImageVector
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.avatar_color_blue
import app.dodora.dodostream.core.designsystem.resources.avatar_color_green
import app.dodora.dodostream.core.designsystem.resources.avatar_color_indigo
import app.dodora.dodostream.core.designsystem.resources.avatar_color_orange
import app.dodora.dodostream.core.designsystem.resources.avatar_color_pink
import app.dodora.dodostream.core.designsystem.resources.avatar_color_red
import app.dodora.dodostream.core.designsystem.resources.avatar_color_teal
import app.dodora.dodostream.core.designsystem.resources.avatar_color_violet
import app.dodora.dodostream.core.designsystem.resources.avatar_symbol_bike
import app.dodora.dodostream.core.designsystem.resources.avatar_symbol_bird
import app.dodora.dodostream.core.designsystem.resources.avatar_symbol_camera
import app.dodora.dodostream.core.designsystem.resources.avatar_symbol_cat
import app.dodora.dodostream.core.designsystem.resources.avatar_symbol_coffee
import app.dodora.dodostream.core.designsystem.resources.avatar_symbol_crown
import app.dodora.dodostream.core.designsystem.resources.avatar_symbol_dog
import app.dodora.dodostream.core.designsystem.resources.avatar_symbol_fish
import app.dodora.dodostream.core.designsystem.resources.avatar_symbol_flower
import app.dodora.dodostream.core.designsystem.resources.avatar_symbol_gamepad
import app.dodora.dodostream.core.designsystem.resources.avatar_symbol_ghost
import app.dodora.dodostream.core.designsystem.resources.avatar_symbol_heart
import app.dodora.dodostream.core.designsystem.resources.avatar_symbol_ice_cream
import app.dodora.dodostream.core.designsystem.resources.avatar_symbol_leaf
import app.dodora.dodostream.core.designsystem.resources.avatar_symbol_moon
import app.dodora.dodostream.core.designsystem.resources.avatar_symbol_mountain
import app.dodora.dodostream.core.designsystem.resources.avatar_symbol_music
import app.dodora.dodostream.core.designsystem.resources.avatar_symbol_pizza
import app.dodora.dodostream.core.designsystem.resources.avatar_symbol_rabbit
import app.dodora.dodostream.core.designsystem.resources.avatar_symbol_rocket
import app.dodora.dodostream.core.designsystem.resources.avatar_symbol_squirrel
import app.dodora.dodostream.core.designsystem.resources.avatar_symbol_star
import app.dodora.dodostream.core.designsystem.resources.avatar_symbol_sun
import app.dodora.dodostream.core.designsystem.resources.avatar_symbol_turtle
import app.dodora.dodostream.core.designsystem.theme.DodoAvatarTone
import app.dodora.dodostream.core.model.profile.AvatarColor
import app.dodora.dodostream.core.model.profile.AvatarSymbol
import com.composables.icons.lucide.Bike
import com.composables.icons.lucide.Bird
import com.composables.icons.lucide.Camera
import com.composables.icons.lucide.Cat
import com.composables.icons.lucide.Coffee
import com.composables.icons.lucide.Crown
import com.composables.icons.lucide.Dog
import com.composables.icons.lucide.Fish
import com.composables.icons.lucide.Flower
import com.composables.icons.lucide.Gamepad2
import com.composables.icons.lucide.Ghost
import com.composables.icons.lucide.Heart
import com.composables.icons.lucide.IceCreamCone
import com.composables.icons.lucide.Leaf
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Moon
import com.composables.icons.lucide.Mountain
import com.composables.icons.lucide.Music
import com.composables.icons.lucide.Pizza
import com.composables.icons.lucide.Rabbit
import com.composables.icons.lucide.Rocket
import com.composables.icons.lucide.Squirrel
import com.composables.icons.lucide.Star
import com.composables.icons.lucide.Sun
import com.composables.icons.lucide.Turtle
import org.jetbrains.compose.resources.StringResource

/** How a stored avatar looks and is called. */
internal val AvatarColor.tone: DodoAvatarTone
    get() =
        when (this) {
            AvatarColor.Green -> DodoAvatarTone.Green
            AvatarColor.Teal -> DodoAvatarTone.Teal
            AvatarColor.Blue -> DodoAvatarTone.Blue
            AvatarColor.Indigo -> DodoAvatarTone.Indigo
            AvatarColor.Violet -> DodoAvatarTone.Violet
            AvatarColor.Pink -> DodoAvatarTone.Pink
            AvatarColor.Red -> DodoAvatarTone.Red
            AvatarColor.Orange -> DodoAvatarTone.Orange
        }

internal val AvatarColor.label: StringResource
    get() =
        when (this) {
            AvatarColor.Green -> Res.string.avatar_color_green
            AvatarColor.Teal -> Res.string.avatar_color_teal
            AvatarColor.Blue -> Res.string.avatar_color_blue
            AvatarColor.Indigo -> Res.string.avatar_color_indigo
            AvatarColor.Violet -> Res.string.avatar_color_violet
            AvatarColor.Pink -> Res.string.avatar_color_pink
            AvatarColor.Red -> Res.string.avatar_color_red
            AvatarColor.Orange -> Res.string.avatar_color_orange
        }

internal val AvatarSymbol.icon: ImageVector
    get() =
        when (this) {
            AvatarSymbol.Cat -> Lucide.Cat
            AvatarSymbol.Dog -> Lucide.Dog
            AvatarSymbol.Rabbit -> Lucide.Rabbit
            AvatarSymbol.Bird -> Lucide.Bird
            AvatarSymbol.Fish -> Lucide.Fish
            AvatarSymbol.Turtle -> Lucide.Turtle
            AvatarSymbol.Squirrel -> Lucide.Squirrel
            AvatarSymbol.Ghost -> Lucide.Ghost
            AvatarSymbol.Rocket -> Lucide.Rocket
            AvatarSymbol.Star -> Lucide.Star
            AvatarSymbol.Heart -> Lucide.Heart
            AvatarSymbol.Crown -> Lucide.Crown
            AvatarSymbol.Leaf -> Lucide.Leaf
            AvatarSymbol.Flower -> Lucide.Flower
            AvatarSymbol.Sun -> Lucide.Sun
            AvatarSymbol.Moon -> Lucide.Moon
            AvatarSymbol.Mountain -> Lucide.Mountain
            AvatarSymbol.Music -> Lucide.Music
            AvatarSymbol.Gamepad -> Lucide.Gamepad2
            AvatarSymbol.Pizza -> Lucide.Pizza
            AvatarSymbol.Coffee -> Lucide.Coffee
            AvatarSymbol.IceCream -> Lucide.IceCreamCone
            AvatarSymbol.Camera -> Lucide.Camera
            AvatarSymbol.Bike -> Lucide.Bike
        }

internal val AvatarSymbol.label: StringResource
    get() =
        when (this) {
            AvatarSymbol.Cat -> Res.string.avatar_symbol_cat
            AvatarSymbol.Dog -> Res.string.avatar_symbol_dog
            AvatarSymbol.Rabbit -> Res.string.avatar_symbol_rabbit
            AvatarSymbol.Bird -> Res.string.avatar_symbol_bird
            AvatarSymbol.Fish -> Res.string.avatar_symbol_fish
            AvatarSymbol.Turtle -> Res.string.avatar_symbol_turtle
            AvatarSymbol.Squirrel -> Res.string.avatar_symbol_squirrel
            AvatarSymbol.Ghost -> Res.string.avatar_symbol_ghost
            AvatarSymbol.Rocket -> Res.string.avatar_symbol_rocket
            AvatarSymbol.Star -> Res.string.avatar_symbol_star
            AvatarSymbol.Heart -> Res.string.avatar_symbol_heart
            AvatarSymbol.Crown -> Res.string.avatar_symbol_crown
            AvatarSymbol.Leaf -> Res.string.avatar_symbol_leaf
            AvatarSymbol.Flower -> Res.string.avatar_symbol_flower
            AvatarSymbol.Sun -> Res.string.avatar_symbol_sun
            AvatarSymbol.Moon -> Res.string.avatar_symbol_moon
            AvatarSymbol.Mountain -> Res.string.avatar_symbol_mountain
            AvatarSymbol.Music -> Res.string.avatar_symbol_music
            AvatarSymbol.Gamepad -> Res.string.avatar_symbol_gamepad
            AvatarSymbol.Pizza -> Res.string.avatar_symbol_pizza
            AvatarSymbol.Coffee -> Res.string.avatar_symbol_coffee
            AvatarSymbol.IceCream -> Res.string.avatar_symbol_ice_cream
            AvatarSymbol.Camera -> Res.string.avatar_symbol_camera
            AvatarSymbol.Bike -> Res.string.avatar_symbol_bike
        }
