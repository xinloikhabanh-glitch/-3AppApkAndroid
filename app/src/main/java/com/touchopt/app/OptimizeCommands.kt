package com.touchopt.app

/**
 * The actual shell commands, run through Shizuku at adb-shell privilege.
 * Every one of these is a documented `adb shell` command — nothing here
 * needs root, and nothing here is a private/undocumented API.
 */
object OptimizeCommands {

    /** Turns off the three UI animation scales — the single biggest
     *  "feels laggy" fix on most phones, since every app open/close/
     *  transition otherwise waits out a 1x (or OEM-inflated) animation. */
    fun disableAnimations(): String = listOf(
        "settings put global window_animation_scale 0",
        "settings put global transition_animation_scale 0",
        "settings put global animator_duration_scale 0"
    ).joinToString(" && ")

    fun restoreAnimations(): String = listOf(
        "settings put global window_animation_scale 1",
        "settings put global transition_animation_scale 1",
        "settings put global animator_duration_scale 1"
    ).joinToString(" && ")

    /** -7..7. Higher = pointer/touch tracking feels snappier.
     *  Mainly affects mouse/trackpad/S-Pen hover; on plain touchscreens
     *  the effect is smaller but still measurable on some OEM skins. */
    fun setPointerSpeed(speed: Int): String {
        val clamped = speed.coerceIn(-7, 7)
        return "settings put system pointer_speed $clamped"
    }

    /** Shortens how long a press must be held before it registers as
     *  "long press" — makes multi-touch gestures (drag, long-press menus)
     *  feel more responsive. Valid range is roughly 100–1500 ms. */
    fun setLongPressTimeout(ms: Int): String {
        val clamped = ms.coerceIn(100, 1500)
        return "settings put secure long_press_timeout $clamped"
    }

    /** Trims cached (not user) data across all apps via PackageManager's
     *  own cache-trim path — same thing "Free up space" does in Settings.
     *  Frees RAM/storage pressure that shows up as touch/scroll jank. */
    fun trimAllCaches(): String = "pm trim-caches 999999999"

    /** Kills background processes for everything except the launcher/
     *  system UI — a blunter version of what task killers do, useful
     *  right before a game or heavy app to reclaim RAM immediately. */
    fun killBackgroundApps(): String = "am kill-all"

    /** Reports the three scales/settings above so the UI can show
     *  current state instead of just "did we apply it". */
    fun readCurrentState(): String = listOf(
        "echo ANIM_WIN=$(settings get global window_animation_scale)",
        "echo ANIM_TRANS=$(settings get global transition_animation_scale)",
        "echo ANIM_ANIMATOR=$(settings get global animator_duration_scale)",
        "echo POINTER_SPEED=$(settings get system pointer_speed)",
        "echo LONG_PRESS=$(settings get secure long_press_timeout)"
    ).joinToString("; ")
}
