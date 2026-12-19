package dev.hextane.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import dev.hextane.app.R

/**
 * Icons, in two sets: Material Symbols Rounded (weight 400, Classic look) and hand-drawn
 * pen-line versions of the same icons (Sketch look, `sk_*`). "Fill" variants mark the selected
 * state. [sketch] follows the Look setting. It is snapshot state, so every composable that read an
 * icon through it recomposes with the other set when Look changes, with no activity rebuild.
 */
object Symbols {
    var sketch: Boolean by androidx.compose.runtime.mutableStateOf(false)

    /** The Hextane mark itself, no background (nav bar, header, notifications). */
    @get:DrawableRes val Hextane: Int get() = if (sketch) R.drawable.sk_hextane else R.drawable.ic_hextane
    @get:DrawableRes val Add: Int get() = if (sketch) R.drawable.sk_add else R.drawable.ms_add
    @get:DrawableRes val FileOpen: Int get() = if (sketch) R.drawable.sk_file_open else R.drawable.ms_file_open
    @get:DrawableRes val Save: Int get() = if (sketch) R.drawable.sk_save else R.drawable.ms_save
    @get:DrawableRes val SortByAlpha: Int get() = if (sketch) R.drawable.sk_sort_by_alpha else R.drawable.ms_sort_by_alpha
    @get:DrawableRes val SwapHoriz: Int get() = if (sketch) R.drawable.sk_swap_horiz else R.drawable.ms_swap_horiz
    @get:DrawableRes val Android: Int get() = if (sketch) R.drawable.sk_android else R.drawable.ms_android
    @get:DrawableRes val ArrowBack: Int get() = if (sketch) R.drawable.sk_arrow_back else R.drawable.ms_arrow_back
    @get:DrawableRes val Bolt: Int get() = if (sketch) R.drawable.sk_bolt else R.drawable.ms_bolt
    @get:DrawableRes val BrightnessAuto: Int get() = if (sketch) R.drawable.sk_brightness_auto else R.drawable.ms_brightness_auto
    @get:DrawableRes val Category: Int get() = if (sketch) R.drawable.sk_category else R.drawable.ms_category
    @get:DrawableRes val Check: Int get() = if (sketch) R.drawable.sk_check else R.drawable.ms_check
    @get:DrawableRes val CheckCircle: Int get() = if (sketch) R.drawable.sk_check_circle else R.drawable.ms_check_circle
    @get:DrawableRes val CheckCircleFill: Int get() = if (sketch) R.drawable.sk_check_circle_fill else R.drawable.ms_check_circle_fill
    @get:DrawableRes val Close: Int get() = if (sketch) R.drawable.sk_close else R.drawable.ms_close
    @get:DrawableRes val CloudOff: Int get() = if (sketch) R.drawable.sk_cloud_off else R.drawable.ms_cloud_off
    @get:DrawableRes val Code: Int get() = if (sketch) R.drawable.sk_code else R.drawable.ms_code
    @get:DrawableRes val ContentPaste: Int get() = if (sketch) R.drawable.sk_content_paste else R.drawable.ms_content_paste
    @get:DrawableRes val Contrast: Int get() = if (sketch) R.drawable.sk_contrast else R.drawable.ms_contrast
    @get:DrawableRes val DarkMode: Int get() = if (sketch) R.drawable.sk_dark_mode else R.drawable.ms_dark_mode
    @get:DrawableRes val Delete: Int get() = if (sketch) R.drawable.sk_delete else R.drawable.ms_delete
    @get:DrawableRes val DeployedCode: Int get() = if (sketch) R.drawable.sk_deployed_code else R.drawable.ms_deployed_code
    @get:DrawableRes val Description: Int get() = if (sketch) R.drawable.sk_description else R.drawable.ms_description
    @get:DrawableRes val DoneAll: Int get() = if (sketch) R.drawable.sk_done_all else R.drawable.ms_done_all
    @get:DrawableRes val Error: Int get() = if (sketch) R.drawable.sk_error else R.drawable.ms_error
    @get:DrawableRes val ExpandMore: Int get() = if (sketch) R.drawable.sk_expand_more else R.drawable.ms_expand_more
    @get:DrawableRes val FilterList: Int get() = if (sketch) R.drawable.sk_filter_list else R.drawable.ms_filter_list
    @get:DrawableRes val FormatColorFill: Int get() = if (sketch) R.drawable.sk_format_color_fill else R.drawable.ms_format_color_fill
    @get:DrawableRes val GridView: Int get() = if (sketch) R.drawable.sk_grid_view else R.drawable.ms_grid_view
    @get:DrawableRes val GridViewFill: Int get() = if (sketch) R.drawable.sk_grid_view_fill else R.drawable.ms_grid_view_fill
    @get:DrawableRes val History: Int get() = if (sketch) R.drawable.sk_history else R.drawable.ms_history
    @get:DrawableRes val Info: Int get() = if (sketch) R.drawable.sk_info else R.drawable.ms_info
    @get:DrawableRes val InstallMobile: Int get() = if (sketch) R.drawable.sk_install_mobile else R.drawable.ms_install_mobile
    @get:DrawableRes val KeyboardArrowDown: Int get() = if (sketch) R.drawable.sk_keyboard_arrow_down else R.drawable.ms_keyboard_arrow_down
    @get:DrawableRes val Language: Int get() = if (sketch) R.drawable.sk_language else R.drawable.ms_language
    @get:DrawableRes val Link: Int get() = if (sketch) R.drawable.sk_link else R.drawable.ms_link
    @get:DrawableRes val MobileOff: Int get() = if (sketch) R.drawable.sk_mobile_off else R.drawable.ms_mobile_off
    @get:DrawableRes val MoreVert: Int get() = if (sketch) R.drawable.sk_more_vert else R.drawable.ms_more_vert
    @get:DrawableRes val NewReleases: Int get() = if (sketch) R.drawable.sk_new_releases else R.drawable.ms_new_releases
    @get:DrawableRes val NewReleasesFill: Int get() = if (sketch) R.drawable.sk_new_releases_fill else R.drawable.ms_new_releases_fill
    @get:DrawableRes val Notifications: Int get() = if (sketch) R.drawable.sk_notifications else R.drawable.ms_notifications
    @get:DrawableRes val OpenInNew: Int get() = if (sketch) R.drawable.sk_open_in_new else R.drawable.ms_open_in_new
    @get:DrawableRes val Package: Int get() = if (sketch) R.drawable.sk_package_2 else R.drawable.ms_package_2
    @get:DrawableRes val Palette: Int get() = if (sketch) R.drawable.sk_palette else R.drawable.ms_palette
    @get:DrawableRes val Person: Int get() = if (sketch) R.drawable.sk_person else R.drawable.ms_person
    @get:DrawableRes val Public: Int get() = if (sketch) R.drawable.sk_public else R.drawable.ms_public
    @get:DrawableRes val Refresh: Int get() = if (sketch) R.drawable.sk_refresh else R.drawable.ms_refresh
    @get:DrawableRes val RocketLaunch: Int get() = if (sketch) R.drawable.sk_rocket_launch else R.drawable.ms_rocket_launch
    @get:DrawableRes val Schedule: Int get() = if (sketch) R.drawable.sk_schedule else R.drawable.ms_schedule
    @get:DrawableRes val Science: Int get() = if (sketch) R.drawable.sk_science else R.drawable.ms_science
    @get:DrawableRes val Search: Int get() = if (sketch) R.drawable.sk_search else R.drawable.ms_search
    @get:DrawableRes val Sell: Int get() = if (sketch) R.drawable.sk_sell else R.drawable.ms_sell
    @get:DrawableRes val Settings: Int get() = if (sketch) R.drawable.sk_settings else R.drawable.ms_settings
    @get:DrawableRes val SettingsFill: Int get() = if (sketch) R.drawable.sk_settings_fill else R.drawable.ms_settings_fill
    @get:DrawableRes val Share: Int get() = if (sketch) R.drawable.sk_share else R.drawable.ms_share
    @get:DrawableRes val Star: Int get() = if (sketch) R.drawable.sk_star else R.drawable.ms_star
    @get:DrawableRes val StarFill: Int get() = if (sketch) R.drawable.sk_star_fill else R.drawable.ms_star_fill
    @get:DrawableRes val Storefront: Int get() = if (sketch) R.drawable.sk_storefront else R.drawable.ms_storefront
    @get:DrawableRes val SwapVert: Int get() = if (sketch) R.drawable.sk_swap_vert else R.drawable.ms_swap_vert
    @get:DrawableRes val Tune: Int get() = if (sketch) R.drawable.sk_tune else R.drawable.ms_tune
    @get:DrawableRes val Update: Int get() = if (sketch) R.drawable.sk_update else R.drawable.ms_update
    @get:DrawableRes val UpdateFill: Int get() = if (sketch) R.drawable.sk_update_fill else R.drawable.ms_update_fill
    @get:DrawableRes val UploadFile: Int get() = if (sketch) R.drawable.sk_upload_file else R.drawable.ms_upload_file
    @get:DrawableRes val Wallpaper: Int get() = if (sketch) R.drawable.sk_wallpaper else R.drawable.ms_wallpaper
    @get:DrawableRes val Wifi: Int get() = if (sketch) R.drawable.sk_wifi else R.drawable.ms_wifi
}
