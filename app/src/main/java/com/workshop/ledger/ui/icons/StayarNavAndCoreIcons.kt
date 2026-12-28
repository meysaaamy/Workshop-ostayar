package com.workshop.ledger.ui.icons

import androidx.compose.ui.graphics.vector.ImageVector

internal object StayarNavAndCoreIcons {
    // [01] home
    val Home: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_home",
            false,
            StayarSvgLayer("M3.5 10.5 12 3.5l8.5 7v8a2 2 0 0 1-2 2h-13a2 2 0 0 1-2-2z"),
            StayarSvgLayer("M9.5 20.5v-4.5a2.5 2.5 0 0 1 5 0v4.5")
        )
    }

    val HomeActive: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_home_active",
            false,
            StayarSvgLayer("M3.5 10.5 12 3.5l8.5 7v8a2 2 0 0 1-2 2h-13a2 2 0 0 1-2-2z", hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer("M3.5 10.5 12 3.5l8.5 7v8a2 2 0 0 1-2 2h-13a2 2 0 0 1-2-2z"),
            StayarSvgLayer("M9.5 20.5v-4.5a2.5 2.5 0 0 1 5 0v4.5", hasFill = true)
        )
    }

    // [02] calendar-outlined
    val Calendar: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_calendar",
            false,
            StayarSvgLayer("M5.5 4.5h13A2.5 2.5 0 0 1 21 7v11.5a2.5 2.5 0 0 1-2.5 2.5h-13A2.5 2.5 0 0 1 3 18.5V7a2.5 2.5 0 0 1 2.5-2.5z"),
            StayarSvgLayer("M3 9.5h18M8 3v3M16 3v3"),
            StayarSvgLayer("M8.75 15l2.25 2.25 4.25-4.5")
        )
    }

    // [02] ACTIVE & [03] calendar-filled
    val CalendarFilled: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_calendar_filled",
            false,
            StayarSvgLayer("M5.5 4.5h13A2.5 2.5 0 0 1 21 7v11.5a2.5 2.5 0 0 1-2.5 2.5h-13A2.5 2.5 0 0 1 3 18.5V7a2.5 2.5 0 0 1 2.5-2.5z", hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer("M5.5 4.5h13A2.5 2.5 0 0 1 21 7v11.5a2.5 2.5 0 0 1-2.5 2.5h-13A2.5 2.5 0 0 1 3 18.5V7a2.5 2.5 0 0 1 2.5-2.5z"),
            StayarSvgLayer("M3 9.5h18M8 3v3M16 3v3"),
            StayarSvgLayer("M8.75 15l2.25 2.25 4.25-4.5")
        )
    }

    // [04] expenses
    val Expenses: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_expenses",
            false,
            StayarSvgLayer("M3 14.5a6.5 6.5 0 1 0 13 0 6.5 6.5 0 1 0-13 0"),
            StayarSvgLayer("M7 14.5h5"),
            StayarSvgLayer("M16.5 7.5 21 3m0 0h-4M21 3v4")
        )
    }

    val ExpensesActive: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_expenses_active",
            false,
            StayarSvgLayer("M3 14.5a6.5 6.5 0 1 0 13 0 6.5 6.5 0 1 0-13 0", hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer("M3 14.5a6.5 6.5 0 1 0 13 0 6.5 6.5 0 1 0-13 0"),
            StayarSvgLayer("M7 14.5h5"),
            StayarSvgLayer("M16.5 7.5 21 3m0 0h-4M21 3v4")
        )
    }

    // [05] assessment
    val Assessment: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_assessment",
            false,
            StayarSvgLayer("M6 3h12a3 3 0 0 1 3 3v12a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V6a3 3 0 0 1 3-3z"),
            StayarSvgLayer("M8 17v-4M12 17v-9M16 17v-6")
        )
    }

    val AssessmentActive: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_assessment_active",
            false,
            StayarSvgLayer("M6 3h12a3 3 0 0 1 3 3v12a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V6a3 3 0 0 1 3-3z", hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer("M6 3h12a3 3 0 0 1 3 3v12a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V6a3 3 0 0 1 3-3z"),
            StayarSvgLayer("M8 17v-4M12 17v-9M16 17v-6")
        )
    }

    // [06] more
    val More: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_more",
            false,
            StayarSvgLayer("M3.9 12a1.1 1.1 0 1 0 2.2 0 1.1 1.1 0 1 0-2.2 0M10.9 12a1.1 1.1 0 1 0 2.2 0 1.1 1.1 0 1 0-2.2 0M17.9 12a1.1 1.1 0 1 0 2.2 0 1.1 1.1 0 1 0-2.2 0")
        )
    }

    val MoreActive: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_more_active",
            false,
            StayarSvgLayer("M7 7h10a5 5 0 0 1 0 10H7A5 5 0 0 1 7 7z", hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer("M3 12a2 2 0 1 0 4 0 2 2 0 1 0-4 0M10 12a2 2 0 1 0 4 0 2 2 0 1 0-4 0M17 12a2 2 0 1 0 4 0 2 2 0 1 0-4 0", hasFill = true, hasStroke = false)
        )
    }

    // [07] settings-filled
    val SettingsFilled: ImageVector by lazy {
        val gear = "M10.73 2.99A9.1 9.1 0 0 1 13.27 2.99L13.62 5.5A6.7 6.7 0 0 1 15.45 6.26L17.48 4.73A9.1 9.1 0 0 1 19.27 6.52L17.74 8.55A6.7 6.7 0 0 1 18.5 10.38L21.01 10.73A9.1 9.1 0 0 1 21.01 13.27L18.5 13.62A6.7 6.7 0 0 1 17.74 15.45L19.27 17.48A9.1 9.1 0 0 1 17.48 19.27L15.45 17.74A6.7 6.7 0 0 1 13.62 18.5L13.27 21.01A9.1 9.1 0 0 1 10.73 21.01L10.38 18.5A6.7 6.7 0 0 1 8.55 17.74L6.52 19.27A9.1 9.1 0 0 1 4.73 17.48L6.26 15.45A6.7 6.7 0 0 1 5.5 13.62L2.99 13.27A9.1 9.1 0 0 1 2.99 10.73L5.5 10.38A6.7 6.7 0 0 1 6.26 8.55L4.73 6.52A9.1 9.1 0 0 1 6.52 4.73L8.55 6.26A6.7 6.7 0 0 1 10.38 5.5z"
        buildStayarSvgIcon(
            "stayar_settings_filled",
            false,
            StayarSvgLayer("${gear}M9 12a3 3 0 1 0 6 0 3 3 0 1 0-6 0", hasFill = true, fillAlpha = 0.16f, evenOdd = true, hasStroke = false),
            StayarSvgLayer(gear),
            StayarSvgLayer("M9 12a3 3 0 1 0 6 0 3 3 0 1 0-6 0")
        )
    }

    // [08] settings-outlined
    val Settings: ImageVector by lazy {
        val gear = "M10.73 2.99A9.1 9.1 0 0 1 13.27 2.99L13.62 5.5A6.7 6.7 0 0 1 15.45 6.26L17.48 4.73A9.1 9.1 0 0 1 19.27 6.52L17.74 8.55A6.7 6.7 0 0 1 18.5 10.38L21.01 10.73A9.1 9.1 0 0 1 21.01 13.27L18.5 13.62A6.7 6.7 0 0 1 17.74 15.45L19.27 17.48A9.1 9.1 0 0 1 17.48 19.27L15.45 17.74A6.7 6.7 0 0 1 13.62 18.5L13.27 21.01A9.1 9.1 0 0 1 10.73 21.01L10.38 18.5A6.7 6.7 0 0 1 8.55 17.74L6.52 19.27A9.1 9.1 0 0 1 4.73 17.48L6.26 15.45A6.7 6.7 0 0 1 5.5 13.62L2.99 13.27A9.1 9.1 0 0 1 2.99 10.73L5.5 10.38A6.7 6.7 0 0 1 6.26 8.55L4.73 6.52A9.1 9.1 0 0 1 6.52 4.73L8.55 6.26A6.7 6.7 0 0 1 10.38 5.5z"
        buildStayarSvgIcon(
            "stayar_settings",
            false,
            StayarSvgLayer(gear),
            StayarSvgLayer("M9 12a3 3 0 1 0 6 0 3 3 0 1 0-6 0")
        )
    }

    // [09] search-filled
    val SearchFilled: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_search_filled",
            false,
            StayarSvgLayer("M3.5 10.5a7 7 0 1 0 14 0 7 7 0 1 0-14 0", hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer("M3.5 10.5a7 7 0 1 0 14 0 7 7 0 1 0-14 0"),
            StayarSvgLayer("M15.6 15.6 20.5 20.5")
        )
    }

    // [10] search-outlined & [11] search-appcompat
    val Search: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_search",
            false,
            StayarSvgLayer("M3.5 10.5a7 7 0 1 0 14 0 7 7 0 1 0-14 0"),
            StayarSvgLayer("M15.6 15.6 20.5 20.5")
        )
    }

    // [12] close-filled & [13] close-appcompat
    val Close: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_close",
            false,
            StayarSvgLayer("M5.5 5.5l13 13M18.5 5.5l-13 13")
        )
    }

    // [14] add
    val Add: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_add",
            false,
            StayarSvgLayer("M12 5v14M5 12h14")
        )
    }

    // [15] chevron-right & [17] chevron-right-appcompat
    val ChevronRight: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_chevron_right",
            false,
            StayarSvgLayer("M9.5 6l6 6-6 6", strokeWidth = 2f)
        )
    }

    // [16] chevron-left
    val ChevronLeft: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_chevron_left",
            false,
            StayarSvgLayer("M14.5 6l-6 6 6 6", strokeWidth = 2f)
        )
    }

    // [18] arrow-drop-up (plus mirrored ArrowDropDown convenience)
    val ArrowDropUp: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_arrow_drop_up",
            false,
            StayarSvgLayer("M7 14.5l5-5 5 5", strokeWidth = 2f)
        )
    }

    val ArrowDropDown: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_arrow_drop_down",
            false,
            StayarSvgLayer("M7 9.5l5 5 5-5", strokeWidth = 2f)
        )
    }

    // [19] arrow-back (LTR)
    val ArrowBack: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_arrow_back",
            false,
            StayarSvgLayer("M20.5 12H4M10 6l-6 6 6 6")
        )
    }

    // [20] arrow-back-rtl (RTL)
    val ArrowBackRtl: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_arrow_back_rtl",
            false,
            StayarSvgLayer("M3.5 12H20M14 6l6 6-6 6")
        )
    }

    // [21] help
    val Help: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_help",
            false,
            StayarSvgLayer("M3 12a9 9 0 1 0 18 0 9 9 0 1 0-18 0"),
            StayarSvgLayer("M9.4 9.6a2.6 2.6 0 1 1 3.9 2.25c-.9.5-1.3 1.1-1.3 1.9v.45M12 17.3v.01")
        )
    }

    // [22] light-mode
    val LightMode: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_light_mode",
            false,
            StayarSvgLayer("M8.5 12a3.5 3.5 0 1 0 7 0 3.5 3.5 0 1 0-7 0"),
            StayarSvgLayer("M12 3v2.5M12 18.5V21M3 12h2.5M18.5 12H21M5.64 5.64l1.77 1.77M16.59 16.59l1.77 1.77M5.64 18.36l1.77-1.77M16.59 7.41l1.77-1.77")
        )
    }

    // [23] dark-mode
    val DarkMode: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_dark_mode",
            false,
            StayarSvgLayer("M12.5 3a6.5 6.5 0 0 0 8.5 8.5A9 9 0 1 1 12.5 3z")
        )
    }

    // [24] visibility
    val Visibility: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_visibility",
            false,
            StayarSvgLayer("M2 12s3.5-6 10-6 10 6 10 6-3.5 6-10 6-10-6-10-6Z", hasFill = true, fillAlpha = 0.14f, hasStroke = false),
            StayarSvgLayer("M2 12s3.5-6 10-6 10 6 10 6-3.5 6-10 6-10-6-10-6Z"),
            StayarSvgLayer("M9 12a3 3 0 1 0 6 0 3 3 0 1 0-6 0")
        )
    }

    // [25] visibility-off
    val VisibilityOff: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_visibility_off",
            false,
            StayarSvgLayer("M3 3l18 18M10.6 10.6A2.5 2.5 0 0 0 13.4 13.4M9.9 5.2A10.7 10.7 0 0 1 12 5c6.5 0 10 7 10 7a17 17 0 0 1-4.1 4.8M6.6 6.6C3.7 8.4 2 12 2 12s3.5 7 10 7a9.9 9.9 0 0 0 4.6-1.1")
        )
    }

    // [26] menu
    val Menu: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_menu",
            false,
            StayarSvgLayer("M4 6h16M4 12h16M4 18h16", strokeWidth = 2f)
        )
    }

    // [27] menu-open
    val MenuOpen: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_menu_open",
            true,
            StayarSvgLayer("M3 6h13M3 12h10M3 18h13", strokeWidth = 2f),
            StayarSvgLayer("M21 8l-4 4 4 4", strokeWidth = 2f)
        )
    }

    // [28] volume-on
    val VolumeOn: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_volume_on",
            false,
            StayarSvgLayer("M11 5L6 9H3v6h3l5 4V5Z", hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer("M11 5L6 9H3v6h3l5 4V5Z"),
            StayarSvgLayer("M15.5 8.5a5 5 0 0 1 0 7M18.5 6a8.5 8.5 0 0 1 0 12")
        )
    }

    // [29] volume-off
    val VolumeOff: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_volume_off",
            false,
            StayarSvgLayer("M11 5L6 9H3v6h3l5 4V5Z", hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer("M11 5L6 9H3v6h3l5 4V5Z"),
            StayarSvgLayer("M22 9l-6 6M16 9l6 6")
        )
    }

    // [30] exit-to-app
    val ExitToApp: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_exit_to_app",
            true,
            StayarSvgLayer("M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"),
            StayarSvgLayer("M16 17l5-5-5-5M21 12H9")
        )
    }

    // [31] remove
    val Remove: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_remove",
            false,
            StayarSvgLayer("M5 12h14", strokeWidth = 2f)
        )
    }

    // [32] arrow-upward
    val ArrowUpward: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_arrow_upward",
            false,
            StayarSvgLayer("M12 19V5M6 11l6-6 6 6", strokeWidth = 2f)
        )
    }

    // [33] arrow-downward
    val ArrowDownward: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_arrow_downward",
            false,
            StayarSvgLayer("M12 5v14M6 13l6 6 6-6", strokeWidth = 2f)
        )
    }

    // [34] undo
    val Undo: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_undo",
            true,
            StayarSvgLayer("M9 14L4 9l5-5", strokeWidth = 2f),
            StayarSvgLayer("M4 9h10a6 6 0 1 1 0 12h-3", strokeWidth = 2f)
        )
    }

    // [35] keyboard
    val Keyboard: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_keyboard",
            false,
            StayarSvgLayer("M4 5h16a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z", hasFill = true, fillAlpha = 0.14f, hasStroke = false),
            StayarSvgLayer("M4 5h16a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z"),
            StayarSvgLayer("M6 9h.01M10 9h.01M14 9h.01M18 9h.01M6 13h.01M10 13h.01M14 13h.01M18 13h.01M8 16h8")
        )
    }

    // [36] dialpad
    val Dialpad: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_dialpad",
            false,
            StayarSvgLayer(
                "M4.8 4.2a1.3 1.3 0 1 0 2.6 0a1.3 1.3 0 1 0-2.6 0M10.7 4.2a1.3 1.3 0 1 0 2.6 0a1.3 1.3 0 1 0-2.6 0M16.6 4.2a1.3 1.3 0 1 0 2.6 0a1.3 1.3 0 1 0-2.6 0M4.8 9.6a1.3 1.3 0 1 0 2.6 0a1.3 1.3 0 1 0-2.6 0M10.7 9.6a1.3 1.3 0 1 0 2.6 0a1.3 1.3 0 1 0-2.6 0M16.6 9.6a1.3 1.3 0 1 0 2.6 0a1.3 1.3 0 1 0-2.6 0M4.8 15a1.3 1.3 0 1 0 2.6 0a1.3 1.3 0 1 0-2.6 0M10.7 15a1.3 1.3 0 1 0 2.6 0a1.3 1.3 0 1 0-2.6 0M16.6 15a1.3 1.3 0 1 0 2.6 0a1.3 1.3 0 1 0-2.6 0M10.7 20a1.3 1.3 0 1 0 2.6 0a1.3 1.3 0 1 0-2.6 0",
                hasFill = true,
                hasStroke = false
            )
        )
    }

    // [37] backspace
    val Backspace: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_backspace",
            true,
            StayarSvgLayer("M20 5H9l-6 7 6 7h11a2 2 0 0 0 2-2V7a2 2 0 0 0-2-2z", hasFill = true, fillAlpha = 0.14f, hasStroke = false),
            StayarSvgLayer("M20 5H9l-6 7 6 7h11a2 2 0 0 0 2-2V7a2 2 0 0 0-2-2z"),
            StayarSvgLayer("M17 9.5l-5 5M12 9.5l5 5")
        )
    }

    // [38] zoom-in
    val ZoomIn: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_zoom_in",
            false,
            StayarSvgLayer("M4 11a7 7 0 1 0 14 0a7 7 0 1 0-14 0"),
            StayarSvgLayer("M21 21l-4.3-4.3M11 8v6M8 11h6")
        )
    }

    // [39] zoom-out
    val ZoomOut: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_zoom_out",
            false,
            StayarSvgLayer("M4 11a7 7 0 1 0 14 0a7 7 0 1 0-14 0"),
            StayarSvgLayer("M21 21l-4.3-4.3M8 11h6")
        )
    }

    // [40] play-arrow
    val PlayArrow: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_play_arrow",
            true,
            StayarSvgLayer("M7 4.5l12 7.5-12 7.5z", hasFill = true, fillAlpha = 0.18f, hasStroke = false),
            StayarSvgLayer("M7 4.5l12 7.5-12 7.5z")
        )
    }

    // [41] refresh
    val Refresh: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_refresh",
            false,
            StayarSvgLayer("M21 12a9 9 0 0 1-15.4 6.4L3 16"),
            StayarSvgLayer("M3 12a9 9 0 0 1 15.4-6.4L21 8"),
            StayarSvgLayer("M21 3v5h-5M3 21v-5h5")
        )
    }

    // [42] calendar-blank (no checkmark — used on Today header when unrecorded > 0)
    val CalendarBlank: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_calendar_blank",
            false,
            StayarSvgLayer("M5.5 4.5h13A2.5 2.5 0 0 1 21 7v11.5a2.5 2.5 0 0 1-2.5 2.5h-13A2.5 2.5 0 0 1 3 18.5V7a2.5 2.5 0 0 1 2.5-2.5z"),
            StayarSvgLayer("M3 9.5h18M8 3v3M16 3v3")
        )
    }

    // [43] chevron-down
    val ChevronDown: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_chevron_down",
            false,
            StayarSvgLayer("M6 9l6 6 6-6", strokeWidth = 2f)
        )
    }

    // [44] trend-up
    val TrendUp: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_trend_up",
            false,
            StayarSvgLayer("M3 17l6-6 4 4 8-8", strokeWidth = 2f),
            StayarSvgLayer("M15 7h6v6", strokeWidth = 2f)
        )
    }

    // [45] trend-down
    val TrendDown: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_trend_down",
            false,
            StayarSvgLayer("M3 7l6 6 4-4 8 8", strokeWidth = 2f),
            StayarSvgLayer("M15 17h6v-6", strokeWidth = 2f)
        )
    }

    // [46] vault
    val Vault: ImageVector by lazy {
        val box = "M5 4h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z"
        buildStayarSvgIcon(
            "stayar_vault",
            false,
            StayarSvgLayer(box, hasFill = true, fillAlpha = 0.14f, hasStroke = false),
            StayarSvgLayer(box),
            StayarSvgLayer("M8.5 12a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0-7 0"),
            StayarSvgLayer("M12 8.5V7M12 17v-1.5M8.5 12H7M17 12h-1.5M6 20v2M18 20v2")
        )
    }

    // [47] expense-voucher
    val ExpenseVoucher: ImageVector by lazy {
        val slip = "M5 3h14v18l-2.3-1.6L14.3 21 12 19.4 9.7 21l-2.4-1.6L5 21V3Z"
        buildStayarSvgIcon(
            "stayar_expense_voucher",
            false,
            StayarSvgLayer(slip, hasFill = true, fillAlpha = 0.14f, hasStroke = false),
            StayarSvgLayer(slip),
            StayarSvgLayer("M8.5 8h7M8.5 12h7M8.5 15.5h4")
        )
    }

    // [48] clipboard-check
    val ClipboardCheck: ImageVector by lazy {
        val board = "M7 4h10a2 2 0 0 1 2 2v13a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z"
        buildStayarSvgIcon(
            "stayar_clipboard_check",
            false,
            StayarSvgLayer(board, hasFill = true, fillAlpha = 0.14f, hasStroke = false),
            StayarSvgLayer(board),
            StayarSvgLayer("M9 4V3a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v1M9 13l2 2 4-4")
        )
    }

    // [49] helmet (اوستا)
    val Helmet: ImageVector by lazy {
        val dome = "M4 15a8 8 0 0 1 16 0v2H4v-2Z"
        buildStayarSvgIcon(
            "stayar_helmet",
            false,
            StayarSvgLayer(dome, hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer(dome),
            StayarSvgLayer("M12 7v5M2 17h20")
        )
    }

    // [50] wrench (شاگرد)
    val Wrench: ImageVector by lazy {
        val wrenchPath = "M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.1-3.1a5.5 5.5 0 0 1-7.4 7.4l-6.6 6.6a2.1 2.1 0 0 1-3-3l6.6-6.6a5.5 5.5 0 0 1 7.4-7.4l-3.1 3.1Z"
        buildStayarSvgIcon(
            "stayar_wrench",
            false,
            StayarSvgLayer(wrenchPath, hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer(wrenchPath)
        )
    }

    // [51] badgeCustom (سایر)
    val BadgeCustom: ImageVector by lazy {
        val starPath = "M12 3L15 8L21 9L16.5 13.5L17.5 20L12 17L6.5 20L7.5 13.5L3 9L9 8Z"
        buildStayarSvgIcon(
            "stayar_badge_custom",
            false,
            StayarSvgLayer(starPath, hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer(starPath)
        )
    }

    // [52] calendar-check
    val CalendarCheck: ImageVector by lazy {
        val frame = "M5 4h14a2 2 0 0 1 2 2v13a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z"
        buildStayarSvgIcon(
            "stayar_calendar_check",
            false,
            StayarSvgLayer(frame),
            StayarSvgLayer("M3 9h18M8 2v4M16 2v4M9 15l2 2 4-4")
        )
    }

    // [53] nav-today (outlined calendar + diamond)
    val NavToday: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_nav_today",
            false,
            StayarSvgLayer("M5.5 4.5h13A2.5 2.5 0 0 1 21 7v11.5a2.5 2.5 0 0 1-2.5 2.5h-13A2.5 2.5 0 0 1 3 18.5V7A2.5 2.5 0 0 1 5.5 4.5z", strokeWidth = 2f),
            StayarSvgLayer("M3 9.5h18M8 2.5v4M16 2.5v4", strokeWidth = 2f),
            StayarSvgLayer("M12 12L14.8 14.8L12 17.6L9.2 14.8Z", strokeWidth = 2f)
        )
    }

    // [54] nav-today-active (filled calendar with punched header band + diamond)
    val NavTodayActive: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_nav_today_active",
            false,
            StayarSvgLayer("M5.5 4.5h13A2.5 2.5 0 0 1 21 7v1.7H3V7A2.5 2.5 0 0 1 5.5 4.5z", hasFill = true, hasStroke = false),
            StayarSvgLayer("M8 2.5v3.5M16 2.5v3.5", strokeWidth = 2f),
            StayarSvgLayer(
                "M3 10.3h18v8.2a2.5 2.5 0 0 1-2.5 2.5h-13A2.5 2.5 0 0 1 3 18.5V10.3zM12 11.5L15.2 14.7L12 17.9L8.8 14.7Z",
                hasFill = true,
                evenOdd = true,
                hasStroke = false
            )
        )
    }

    // [55] nav-attendance (clipboard with clasp, line, checkmark)
    val NavAttendance: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_nav_attendance",
            false,
            StayarSvgLayer("M9 4H6a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V6a2 2 0 0 0-2-2h-3", strokeWidth = 2f),
            StayarSvgLayer("M10 2.5h4a1 1 0 0 1 1 1v1a1 1 0 0 1-1 1h-4a1 1 0 0 1-1-1v-1a1 1 0 0 1 1-1z", strokeWidth = 2f),
            StayarSvgLayer("M8 10.5h3M8 15l2.2 2.2L16 11.5", strokeWidth = 2f)
        )
    }

    // [56] nav-attendance-active
    val NavAttendanceActive: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_nav_attendance_active",
            false,
            StayarSvgLayer("M9 4V3a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v1", strokeWidth = 2f),
            StayarSvgLayer(
                "M6.5 4h11A2.5 2.5 0 0 1 20 6.5v12a2.5 2.5 0 0 1-2.5 2.5h-11A2.5 2.5 0 0 1 4 18.5v-12A2.5 2.5 0 0 1 6.5 4zM8 9.2h8a0.8 0.8 0 0 1 0 1.6H8a0.8 0.8 0 0 1 0-1.6zM7.4 15.6L8.6 14.4L10.2 16.0L15.4 10.9L16.6 12.1L10.2 18.4Z",
                hasFill = true,
                evenOdd = true,
                hasStroke = false
            )
        )
    }

    // [57] nav-dashboard (4-tile bento analytics + bars)
    val NavDashboard: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_nav_dashboard",
            false,
            StayarSvgLayer("M5 3h4a2 2 0 0 1 2 2v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z", strokeWidth = 2f),
            StayarSvgLayer("M14.8 3h4.4A1.8 1.8 0 0 1 21 4.8v1.9a1.8 1.8 0 0 1-1.8 1.8h-4.4A1.8 1.8 0 0 1 13 6.7V4.8A1.8 1.8 0 0 1 14.8 3z", strokeWidth = 2f),
            StayarSvgLayer("M15 11h4a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2h-4a2 2 0 0 1-2-2v-6a2 2 0 0 1 2-2z", strokeWidth = 2f),
            StayarSvgLayer("M5 13.5h4a2 2 0 0 1 2 2V19a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-3.5a2 2 0 0 1 2-2z", strokeWidth = 2f),
            StayarSvgLayer("M15.8 18v-2.5M18.2 18v-4.2", strokeWidth = 1.9f)
        )
    }

    // [58] nav-dashboard-active
    val NavDashboardActive: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_nav_dashboard_active",
            false,
            StayarSvgLayer("M5 3h4a2 2 0 0 1 2 2v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z", hasFill = true, hasStroke = false),
            StayarSvgLayer("M14.8 3h4.4A1.8 1.8 0 0 1 21 4.8v1.4A1.8 1.8 0 0 1 19.2 8h-4.4A1.8 1.8 0 0 1 13 6.2V4.8A1.8 1.8 0 0 1 14.8 3z", hasFill = true, hasStroke = false),
            StayarSvgLayer("M5 13h4a2 2 0 0 1 2 2v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4a2 2 0 0 1 2-2z", hasFill = true, hasStroke = false),
            StayarSvgLayer(
                "M15 10h4a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2h-4a2 2 0 0 1-2-2v-7a2 2 0 0 1 2-2zM14.8 15h1.6v3.4h-1.6zM17.7 13h1.6v5.4h-1.6z",
                hasFill = true,
                evenOdd = true,
                hasStroke = false
            )
        )
    }

    // [59] nav-more (2x2 module grid with diamond tile)
    val NavMore: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_nav_more",
            false,
            StayarSvgLayer("M5 3.5h3.5A1.5 1.5 0 0 1 10 5v3.5A1.5 1.5 0 0 1 8.5 10H5A1.5 1.5 0 0 1 3.5 8.5V5A1.5 1.5 0 0 1 5 3.5z", strokeWidth = 2f),
            StayarSvgLayer("M15.5 3.5H19A1.5 1.5 0 0 1 20.5 5v3.5A1.5 1.5 0 0 1 19 10h-3.5A1.5 1.5 0 0 1 14 8.5V5a1.5 1.5 0 0 1 1.5-1.5z", strokeWidth = 2f),
            StayarSvgLayer("M5 14h3.5A1.5 1.5 0 0 1 10 15.5V19a1.5 1.5 0 0 1-1.5 1.5H5A1.5 1.5 0 0 1 3.5 19v-3.5A1.5 1.5 0 0 1 5 14z", strokeWidth = 2f),
            StayarSvgLayer("M17.25 13.5L21 17.25L17.25 21L13.5 17.25Z", strokeWidth = 2f)
        )
    }

    // [60] nav-more-active
    val NavMoreActive: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_nav_more_active",
            false,
            StayarSvgLayer("M5 3.5h3.5A1.5 1.5 0 0 1 10 5v3.5A1.5 1.5 0 0 1 8.5 10H5A1.5 1.5 0 0 1 3.5 8.5V5A1.5 1.5 0 0 1 5 3.5z", hasFill = true, hasStroke = false),
            StayarSvgLayer("M15.5 3.5H19A1.5 1.5 0 0 1 20.5 5v3.5A1.5 1.5 0 0 1 19 10h-3.5A1.5 1.5 0 0 1 14 8.5V5a1.5 1.5 0 0 1 1.5-1.5z", hasFill = true, hasStroke = false),
            StayarSvgLayer("M5 14h3.5A1.5 1.5 0 0 1 10 15.5V19a1.5 1.5 0 0 1-1.5 1.5H5A1.5 1.5 0 0 1 3.5 19v-3.5A1.5 1.5 0 0 1 5 14z", hasFill = true, hasStroke = false),
            StayarSvgLayer("M17.25 13L21.5 17.25L17.25 21.5L13 17.25Z", hasFill = true, hasStroke = false)
        )
    }

    // [61] cash-in (banknote + downward arrow into tray)
    val CashIn: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_cash_in",
            false,
            StayarSvgLayer("M4 6h16a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2z", strokeWidth = 2f),
            StayarSvgLayer("M9.5 12a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0-5 0", strokeWidth = 2f),
            StayarSvgLayer("M12 2v4M9.5 4.5L12 7l2.5-2.5", strokeWidth = 2f)
        )
    }

    // [62] cash-out (banknote + downward exit arrow)
    val CashOut: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_cash_out",
            false,
            StayarSvgLayer("M4 6h16a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2z", strokeWidth = 2f),
            StayarSvgLayer("M9.5 12a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0-5 0", strokeWidth = 2f),
            StayarSvgLayer("M12 22v-4M9.5 19.5L12 17l2.5 2.5", strokeWidth = 2f)
        )
    }

    // [63] payout-send (outgoing disbursement banknote with diagonal send arrow)
    val PayoutSend: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_payout_send",
            false,
            StayarSvgLayer("M14 5h6v6M20 5l-5.5 5.5", strokeWidth = 2f),
            StayarSvgLayer("M11 6H4.5A2 2 0 0 0 2.5 8v10a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-4", strokeWidth = 2f),
            StayarSvgLayer("M9 13a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0-5 0", strokeWidth = 2f),
            StayarSvgLayer("M6 13h.01", strokeWidth = 2f)
        )
    }

    // [64] transfer-pillars (opposing arrows between ledger pillars)
    val TransferPillars: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_transfer_pillars",
            false,
            StayarSvgLayer("M4 5v14M20 5v14", strokeWidth = 2f),
            StayarSvgLayer("M8 9h8M13.5 6.5L16 9l-2.5 2.5", strokeWidth = 2f),
            StayarSvgLayer("M16 15H8M10.5 12.5L8 15l2.5 2.5", strokeWidth = 2f)
        )
    }

    // [65] receipt-tray (incoming payment into ledger tray)
    val ReceiptTray: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_receipt_tray",
            false,
            StayarSvgLayer("M12 3v10.5M8.5 10l3.5 3.5 3.5-3.5", strokeWidth = 2f),
            StayarSvgLayer("M4 13.5V19a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-5.5", strokeWidth = 2f),
            StayarSvgLayer("M8 17.5h8", strokeWidth = 2f)
        )
    }

    // [66] settlement-scales
    val SettlementScales: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_settlement_scales",
            false,
            StayarSvgLayer("M12 4v16M8 20h8M5 7h14", strokeWidth = 2f),
            StayarSvgLayer("M5 7l-2.5 5.5a3 3 0 0 0 5 0L5 7Z", strokeWidth = 2f),
            StayarSvgLayer("M19 7l-2.5 5.5a3 3 0 0 0 5 0L19 7Z", strokeWidth = 2f)
        )
    }

    // [67] cards (two stacked horizontal cards for Attendance Cards view)
    val Cards: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_cards",
            false,
            StayarSvgLayer("M5 4h14a2 2 0 0 1 2 2v2a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z", strokeWidth = 2f),
            StayarSvgLayer("M5 14h14a2 2 0 0 1 2 2v2a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-2a2 2 0 0 1 2-2z", strokeWidth = 2f)
        )
    }

    // [68] grid (3x3 matrix grid for Attendance Matrix view)
    val Grid: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_grid",
            false,
            StayarSvgLayer("M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z", strokeWidth = 2f),
            StayarSvgLayer("M3 9h18M3 15h18M9 3v18M15 3v18", strokeWidth = 2f)
        )
    }

    // [69] spirit-level (mason spirit level for daily balance pill)
    val SpiritLevel: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_spirit_level",
            false,
            StayarSvgLayer("M4 8h16a2 2 0 0 1 2 2v4a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2v-4a2 2 0 0 1 2-2z", strokeWidth = 2f),
            StayarSvgLayer("M11 10h2a2 2 0 0 1 2 2v0a2 2 0 0 1-2 2h-2a2 2 0 0 1-2-2v0a2 2 0 0 1 2-2z", strokeWidth = 1.8f),
            StayarSvgLayer("M12 11a1 1 0 1 0 0 2a1 1 0 1 0 0-2z", hasFill = true, hasStroke = false)
        )
    }

    // [70] blueprint (dashboard header badge)
    val Blueprint: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_blueprint",
            false,
            StayarSvgLayer("M5 4h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z", strokeWidth = 2f),
            StayarSvgLayer("M3 9h18M9 4v16M13 13h4v4h-4Z", strokeWidth = 2f)
        )
    }

    // [71] compass (JIT tip banner icon)
    val Compass: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_compass",
            false,
            StayarSvgLayer("M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0", strokeWidth = 2f),
            StayarSvgLayer("M15.5 8.5L13.5 13.5L8.5 15.5L10.5 10.5Z", strokeWidth = 2f)
        )
    }

    // [72] plumb-bob (hero profit KPI badge)
    val PlumbBob: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_plumb_bob",
            false,
            StayarSvgLayer("M5 4h14M12 4v5", strokeWidth = 2f),
            StayarSvgLayer("M12 9L17 15L12 21L7 15Z", strokeWidth = 2f)
        )
    }

    // [73] crew-users (workers debt KPI badge: hard-hat worker + coworker)
    val CrewUsers: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_crew_users",
            false,
            StayarSvgLayer("M5.5 8.5a3.8 3.8 0 0 1 7.6 0M4.5 8.5h9.6M6.3 8.5a3.2 3.2 0 0 0 6 1.5", strokeWidth = 1.9f),
            StayarSvgLayer("M2.5 20v-1.2a4.3 4.3 0 0 1 4.3-4.3h5a4.3 4.3 0 0 1 4.3 4.3V20", strokeWidth = 1.9f),
            StayarSvgLayer("M15 8.5a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0-5 0", strokeWidth = 1.9f),
            StayarSvgLayer("M21.5 20v-1a3.5 3.5 0 0 0-2.6-3.4", strokeWidth = 1.9f)
        )
    }

    // [74] bar-chart (cashflow chart badge)
    val BarChart: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_bar_chart",
            false,
            StayarSvgLayer("M4 20h16", strokeWidth = 2f),
            StayarSvgLayer("M6 11h3v9H6z", strokeWidth = 2f),
            StayarSvgLayer("M11 6h3v14h-3z", strokeWidth = 2f),
            StayarSvgLayer("M16 14h3v6h-3z", strokeWidth = 2f)
        )
    }

    // [75] pie-chart-popout (donut chart badge)
    val PieChartPopout: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_pie_chart_popout",
            false,
            StayarSvgLayer("M21 12A9 9 0 1 1 12 3v9h9Z", strokeWidth = 2f),
            StayarSvgLayer("M14.5 3.5A9 9 0 0 1 20.5 9.5H14.5V3.5Z", strokeWidth = 2f)
        )
    }

    // [76] wage-chart (person-days trend chart badge matching `wage` in icons.ts)
    val WageChart: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_wage_chart",
            false,
            StayarSvgLayer("M4 8.5a4 4 0 1 0 8 0a4 4 0 1 0-8 0", strokeWidth = 1.9f),
            StayarSvgLayer("M8 6.8v3.4M15 6h6M15 10h4", strokeWidth = 1.9f),
            StayarSvgLayer("M4 19.5h16M6 19.5v-3M11.5 19.5v-5M17 19.5v-6.5", strokeWidth = 1.9f)
        )
    }

    // [77] layers (stacked diamonds for CRUD header card icon badge)
    val Layers: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_layers",
            false,
            StayarSvgLayer("M12 3.5L3.5 8l8.5 4.5L20.5 8Z", hasFill = true, fillAlpha = 0.14f, hasStroke = false),
            StayarSvgLayer("M12 3.5L3.5 8l8.5 4.5L20.5 8Z", strokeWidth = 2f),
            StayarSvgLayer("M3.5 12l8.5 4.5 8.5-4.5", strokeWidth = 2f),
            StayarSvgLayer("M3.5 16l8.5 4.5 8.5-4.5", strokeWidth = 2f)
        )
    }

    // [78] trowel (site tools & expense category pill icon)
    val Trowel: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_trowel",
            false,
            StayarSvgLayer("M14.5 5.5l4 4-6.5 6.5-4-4Z", hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer("M14.5 5.5l4 4-6.5 6.5-4-4Z", strokeWidth = 1.9f),
            StayarSvgLayer("M16.5 7.5L19.5 4.5M10 14l-5.5 5.5", strokeWidth = 1.9f)
        )
    }

    // [79] more-horizontal (3 dots inside square action menu button)
    val MoreHorizontal: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_more_horizontal",
            false,
            StayarSvgLayer("M4.8 12a1.2 1.2 0 1 0 2.4 0a1.2 1.2 0 1 0-2.4 0", hasFill = true, hasStroke = false),
            StayarSvgLayer("M10.8 12a1.2 1.2 0 1 0 2.4 0a1.2 1.2 0 1 0-2.4 0", hasFill = true, hasStroke = false),
            StayarSvgLayer("M16.8 12a1.2 1.2 0 1 0 2.4 0a1.2 1.2 0 1 0-2.4 0", hasFill = true, hasStroke = false)
        )
    }

    // [80] user-edit (person profile + pencil for Personnel editor sheet)
    val UserEdit: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_user_edit",
            false,
            StayarSvgLayer("M6.5 7.5a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0-7 0", strokeWidth = 1.9f),
            StayarSvgLayer("M3.5 19.5v-1.2a4.5 4.5 0 0 1 4.5-4.5h3.5", strokeWidth = 1.9f),
            StayarSvgLayer("M17.8 12.2l2.5 2.5-5.6 5.6-2.8.5.5-2.8Z", strokeWidth = 1.8f)
        )
    }

    // [81] adjustment (square badge with percent/adjustment slash)
    val Adjustment: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_adjustment",
            false,
            StayarSvgLayer("M5 4h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z", strokeWidth = 1.9f),
            StayarSvgLayer("M9 15l6-6", strokeWidth = 1.9f),
            StayarSvgLayer("M9 9h.01M15 15h.01", strokeWidth = 2.2f)
        )
    }

    // [82] cheque (cheque slip with signature lines)
    val Cheque: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_cheque",
            false,
            StayarSvgLayer("M3.5 6.5h17a1.5 1.5 0 0 1 1.5 1.5v8a1.5 1.5 0 0 1-1.5 1.5h-17A1.5 1.5 0 0 1 2 16V8a1.5 1.5 0 0 1 1.5-1.5z", strokeWidth = 1.9f),
            StayarSvgLayer("M6 10.5h7M6 14h4M15.5 10.5h2.5v3h-2.5z", strokeWidth = 1.8f)
        )
    }

    // [83] card-pay (bank card with stripe for card-to-card)
    val CardPay: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_card_pay",
            false,
            StayarSvgLayer("M3.5 5.5h17A1.5 1.5 0 0 1 22 7v10a1.5 1.5 0 0 1-1.5 1.5h-17A1.5 1.5 0 0 1 2 17V7a1.5 1.5 0 0 1 1.5-1.5z", strokeWidth = 1.9f),
            StayarSvgLayer("M2 10h20M6 14.5h4", strokeWidth = 1.9f)
        )
    }

    // [84] cash (banknote for cash method pill)
    val Cash: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_cash",
            false,
            StayarSvgLayer("M3.5 6.5h17A1.5 1.5 0 0 1 22 8v8a1.5 1.5 0 0 1-1.5 1.5h-17A1.5 1.5 0 0 1 2 16V8a1.5 1.5 0 0 1 1.5-1.5z", strokeWidth = 1.9f),
            StayarSvgLayer("M10 12a2 2 0 1 0 4 0a2 2 0 1 0-4 0", strokeWidth = 1.9f),
            StayarSvgLayer("M6 12h.01M18 12h.01", strokeWidth = 2.2f)
        )
    }

    // [85] bank-transfer (pillars bank icon for bank transfer / deposit)
    val BankTransfer: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_bank_transfer",
            false,
            StayarSvgLayer("M3 9.5L12 4l9 5.5Z", hasFill = true, fillAlpha = 0.14f, hasStroke = false),
            StayarSvgLayer("M3 9.5L12 4l9 5.5Z", strokeWidth = 1.9f),
            StayarSvgLayer("M5.5 9.5v8M10 9.5v8M14 9.5v8M18.5 9.5v8M3 19.5h18", strokeWidth = 1.9f)
        )
    }

    // [86] paperclip (attachment badge icon)
    val Paperclip: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_paperclip",
            false,
            StayarSvgLayer("M18.5 11.2l-7.8 7.8a4.5 4.5 0 0 1-6.4-6.4l8.5-8.5a3 3 0 0 1 4.2 4.2l-8.5 8.5a1.5 1.5 0 0 1-2.1-2.1l7.8-7.8", strokeWidth = 1.9f)
        )
    }

    // [87] ban (void record menu icon)
    val Ban: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_ban",
            false,
            StayarSvgLayer("M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0", strokeWidth = 1.9f),
            StayarSvgLayer("M5.7 5.7l12.6 12.6", strokeWidth = 1.9f)
        )
    }
}




