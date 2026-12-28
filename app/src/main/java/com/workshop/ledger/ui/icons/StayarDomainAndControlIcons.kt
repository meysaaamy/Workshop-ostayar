package com.workshop.ledger.ui.icons

import androidx.compose.ui.graphics.vector.ImageVector

internal object StayarDomainAndControlIcons {
    // [24] wages
    val Wages: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_wages",
            false,
            StayarSvgLayer("M7 5.5h12a2 2 0 0 1 2 2V15"),
            StayarSvgLayer("M5 8.5h10a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-6a2 2 0 0 1 2-2z", hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer("M5 8.5h10a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-6a2 2 0 0 1 2-2z"),
            StayarSvgLayer("M7.8 13.5a2.2 2.2 0 1 0 4.4 0 2.2 2.2 0 1 0-4.4 0")
        )
    }

    // [25] wallet
    val Wallet: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_wallet",
            false,
            StayarSvgLayer("M5.5 6h13A2.5 2.5 0 0 1 21 8.5v9a2.5 2.5 0 0 1-2.5 2.5h-13A2.5 2.5 0 0 1 3 17.5v-9A2.5 2.5 0 0 1 5.5 6z", hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer("M5.5 6h13A2.5 2.5 0 0 1 21 8.5v9a2.5 2.5 0 0 1-2.5 2.5h-13A2.5 2.5 0 0 1 3 17.5v-9A2.5 2.5 0 0 1 5.5 6z"),
            StayarSvgLayer("M21 10.5h-4a2.5 2.5 0 0 0 0 5h4"),
            StayarSvgLayer("M17 13h.01")
        )
    }

    // [26] paid
    val Paid: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_paid",
            false,
            StayarSvgLayer("M5.5 5.5h13A2.5 2.5 0 0 1 21 8v8a2.5 2.5 0 0 1-2.5 2.5h-13A2.5 2.5 0 0 1 3 16V8a2.5 2.5 0 0 1 2.5-2.5z", hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer("M5.5 5.5h13A2.5 2.5 0 0 1 21 8v8a2.5 2.5 0 0 1-2.5 2.5h-13A2.5 2.5 0 0 1 3 16V8a2.5 2.5 0 0 1 2.5-2.5z"),
            StayarSvgLayer("M8.5 12l2.5 2.5 4.5-5")
        )
    }

    // [27] receipt
    val Receipt: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_receipt",
            false,
            StayarSvgLayer("M4 20.5V4.5A1.5 1.5 0 0 1 5.5 3h13A1.5 1.5 0 0 1 20 4.5v16l-2.67-1.5-2.66 1.5L12 19l-2.67 1.5-2.66-1.5z"),
            StayarSvgLayer("M8 9h8M8 13h5")
        )
    }

    // [28] pie-chart
    val PieChart: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_pie_chart",
            false,
            StayarSvgLayer("M12 12V3a9 9 0 0 1 9 9z", hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer("M21 12a9 9 0 1 1-9-9"),
            StayarSvgLayer("M12 12V3a9 9 0 0 1 9 9z")
        )
    }

    // [29] bolt
    val Bolt: ImageVector by lazy {
        val d = "M11.56 5.05L6.52 12.08Q5.5 13.5 7.25 13.5L10.72 13.5Q11.4 13.5 11.32 14.17L10.82 18.32Q10.4 21.8 12.44 18.95L17.48 11.92Q18.5 10.5 16.75 10.5L13.28 10.5Q12.6 10.5 12.68 9.83L13.18 5.68Q13.6 2.2 11.56 5.05z"
        buildStayarSvgIcon(
            "stayar_bolt",
            false,
            StayarSvgLayer(d, hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer(d)
        )
    }

    // [30] swap
    val Swap: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_swap",
            false,
            StayarSvgLayer("M3.5 8h17m-4-4 4 4-4 4M20.5 16h-17m4-4-4 4 4 4")
        )
    }

    // [31] folder
    val Folder: ImageVector by lazy {
        val d = "M3 6.5a2 2 0 0 1 2-2h4.5L12 7h7a2 2 0 0 1 2 2v8.5a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"
        buildStayarSvgIcon(
            "stayar_folder",
            false,
            StayarSvgLayer(d, hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer(d)
        )
    }

    // [32] groups
    val Groups: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_groups",
            false,
            StayarSvgLayer("M6 7.5a3 3 0 1 0 6 0 3 3 0 1 0-6 0", hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer("M3 19.5v-1a5.5 5.5 0 0 1 5.5-5.5h1a5.5 5.5 0 0 1 5.5 5.5v1", hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer("M6 7.5a3 3 0 1 0 6 0 3 3 0 1 0-6 0"),
            StayarSvgLayer("M3 19.5v-1a5.5 5.5 0 0 1 5.5-5.5h1a5.5 5.5 0 0 1 5.5 5.5v1"),
            StayarSvgLayer("M15 5a2.5 2.5 0 0 1 0 5"),
            StayarSvgLayer("M16.5 13.5a4 4 0 0 1 4 4v2")
        )
    }

    // [33] description
    val Description: ImageVector by lazy {
        val doc = "M14 3H6.5A2.5 2.5 0 0 0 4 5.5v13A2.5 2.5 0 0 0 6.5 21h11a2.5 2.5 0 0 0 2.5-2.5V9z"
        buildStayarSvgIcon(
            "stayar_description",
            false,
            StayarSvgLayer(doc, hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer(doc),
            StayarSvgLayer("M14 3v4.5A1.5 1.5 0 0 0 15.5 9H20"),
            StayarSvgLayer("M8.5 13h7M8.5 17h4.5")
        )
    }

    // [34] download
    val Download: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_download",
            false,
            StayarSvgLayer("M12 3.5v11m-4.5-4.5 4.5 4.5 4.5-4.5"),
            StayarSvgLayer("M3.5 15.5v2.5a2.5 2.5 0 0 0 2.5 2.5h12a2.5 2.5 0 0 0 2.5-2.5v-2.5")
        )
    }

    // [35] edit
    val Edit: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_edit",
            false,
            StayarSvgLayer("M5 15.5 15.7 4.8a2.4 2.4 0 0 1 3.5 3.5L8.5 19 4 20z"),
            StayarSvgLayer("M13.5 7l3.5 3.5")
        )
    }

    // [36] delete
    val Delete: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_delete",
            false,
            StayarSvgLayer("M4 6.5h16"),
            StayarSvgLayer("M9.5 6.5V5a1.5 1.5 0 0 1 1.5-1.5h2A1.5 1.5 0 0 1 14.5 5v1.5"),
            StayarSvgLayer("M6 6.5l.7 12.1a2 2 0 0 0 2 1.9h6.6a2 2 0 0 0 2-1.9l.7-12.1"),
            StayarSvgLayer("M10 10.5v6M14 10.5v6")
        )
    }

    // [37] history
    val History: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_history",
            false,
            StayarSvgLayer("M3.5 12a8.5 8.5 0 1 0 2.9-6.4q-1.4 1-2.9 2"),
            StayarSvgLayer("M3.5 3.6v4h4"),
            StayarSvgLayer("M12 7.5V12l3 2")
        )
    }

    // [38] shield
    val Shield: ImageVector by lazy {
        val shield = "M12 3 4.5 5.8v5.7c0 4.6 3.2 8 7.5 9.5 4.3-1.5 7.5-4.9 7.5-9.5V5.8z"
        buildStayarSvgIcon(
            "stayar_shield",
            false,
            StayarSvgLayer(shield, hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer(shield),
            StayarSvgLayer("M9 12l2 2 4-4.5")
        )
    }

    // [39] warning
    val Warning: ImageVector by lazy {
        val tri = "M13.74 6.07L19.71 16.61Q21.4 19.6 17.97 19.6L6.03 19.6Q2.6 19.6 4.29 16.61L10.26 6.07Q12 3 13.74 6.07z"
        buildStayarSvgIcon(
            "stayar_warning",
            false,
            StayarSvgLayer(tri, hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer(tri),
            StayarSvgLayer("M12 9.5v4.2M12 16.8v.01")
        )
    }

    // [40] lock-filled
    val LockFilled: ImageVector by lazy {
        val body = "M7 10.5h10a2.5 2.5 0 0 1 2.5 2.5v5a2.5 2.5 0 0 1-2.5 2.5H7A2.5 2.5 0 0 1 4.5 18v-5A2.5 2.5 0 0 1 7 10.5z"
        buildStayarSvgIcon(
            "stayar_lock_filled",
            false,
            StayarSvgLayer(body, hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer(body),
            StayarSvgLayer("M8 10.5V7.5a4 4 0 0 1 8 0v3"),
            StayarSvgLayer("M12 15.5v.01")
        )
    }

    // [41] lock-outlined
    val Lock: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_lock",
            false,
            StayarSvgLayer("M7 10.5h10a2.5 2.5 0 0 1 2.5 2.5v5a2.5 2.5 0 0 1-2.5 2.5H7A2.5 2.5 0 0 1 4.5 18v-5A2.5 2.5 0 0 1 7 10.5z"),
            StayarSvgLayer("M8 10.5V7.5a4 4 0 0 1 8 0v3"),
            StayarSvgLayer("M12 15.5v.01")
        )
    }

    // [42] check
    val Check: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_check",
            false,
            StayarSvgLayer("M4.5 12.5l5 5L19.5 7")
        )
    }

    // [43] check-circle
    val CheckCircle: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_check_circle",
            false,
            StayarSvgLayer("M3 12a9 9 0 1 0 18 0 9 9 0 1 0-18 0"),
            StayarSvgLayer("M8 12.5l2.75 2.75L16.5 9.5")
        )
    }

    // [44] content-cut
    val ContentCut: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_content_cut",
            false,
            StayarSvgLayer("M3 6.5a3 3 0 1 0 6 0 3 3 0 1 0-6 0M3 17.5a3 3 0 1 0 6 0 3 3 0 1 0-6 0M8.5 8.5 20.5 19.5M8.5 15.5 20.5 4.5")
        )
    }

    // [45] mic
    val Mic: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_mic",
            false,
            StayarSvgLayer("M8.5 6.5a3.5 3.5 0 0 1 7 0v5a3.5 3.5 0 0 1-7 0z", hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer("M8.5 6.5a3.5 3.5 0 0 1 7 0v5a3.5 3.5 0 0 1-7 0z"),
            StayarSvgLayer("M5 11.5a7 7 0 0 0 14 0"),
            StayarSvgLayer("M12 18.5V21M9 21h6")
        )
    }

    // [46] select-all
    val SelectAll: ImageVector by lazy {
        val inner = "M9.5 8h5A1.5 1.5 0 0 1 16 9.5v5a1.5 1.5 0 0 1-1.5 1.5h-5A1.5 1.5 0 0 1 8 14.5v-5A1.5 1.5 0 0 1 9.5 8z"
        buildStayarSvgIcon(
            "stayar_select_all",
            false,
            StayarSvgLayer("M3 8V6a3 3 0 0 1 3-3h2M16 3h2a3 3 0 0 1 3 3v2M21 16v2a3 3 0 0 1-3 3h-2M8 21H6a3 3 0 0 1-3-3v-2"),
            StayarSvgLayer(inner, hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer(inner)
        )
    }

    // [47] share
    val Share: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_share",
            false,
            StayarSvgLayer("M15.8 5.5a2.2 2.2 0 1 0 4.4 0 2.2 2.2 0 1 0-4.4 0M3.8 12a2.2 2.2 0 1 0 4.4 0 2.2 2.2 0 1 0-4.4 0M15.8 18.5a2.2 2.2 0 1 0 4.4 0 2.2 2.2 0 1 0-4.4 0"),
            StayarSvgLayer("M7.9 11l8.2-4.5M7.9 13l8.2 4.5")
        )
    }

    // [48] content-copy
    val ContentCopy: ImageVector by lazy {
        val front = "M10.5 8.5h8.5a2 2 0 0 1 2 2V19a2 2 0 0 1-2 2h-8.5a2 2 0 0 1-2-2v-8.5a2 2 0 0 1 2-2z"
        buildStayarSvgIcon(
            "stayar_content_copy",
            false,
            StayarSvgLayer("M5.5 15.5H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h8.5a2 2 0 0 1 2 2v.5"),
            StayarSvgLayer(front, hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer(front)
        )
    }

    // [49] content-paste
    val ContentPaste: ImageVector by lazy {
        val clip = "M9.5 3h5A1.5 1.5 0 0 1 16 4.5v.5A1.5 1.5 0 0 1 14.5 6.5h-5A1.5 1.5 0 0 1 8 5v-.5A1.5 1.5 0 0 1 9.5 3z"
        buildStayarSvgIcon(
            "stayar_content_paste",
            false,
            StayarSvgLayer("M8 4.5H6.5a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h11a2 2 0 0 0 2-2v-12a2 2 0 0 0-2-2H16"),
            StayarSvgLayer(clip, hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer(clip),
            StayarSvgLayer("M8.5 11.5h7M8.5 15.5h4")
        )
    }

    private const val STAR_OUTLINE =
        "M13.03 6.11L14.16 9.11Q14.29 9.44 14.65 9.46L17.85 9.62Q20.75 9.76 18.49 11.57L15.99 13.58Q15.71 13.81 15.8 14.15L16.65 17.24Q17.41 20.04 14.98 18.45L12.3 16.7Q12 16.5 11.7 16.7L9.02 18.45Q6.59 20.04 7.35 17.24L8.2 14.15Q8.29 13.81 8.01 13.58L5.51 11.57Q3.25 9.76 6.15 9.62L9.35 9.46Q9.71 9.44 9.84 9.11L10.97 6.11Q12 3.4 13.03 6.11z"

    // [50] star-full
    val StarFull: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_star_full",
            false,
            StayarSvgLayer(STAR_OUTLINE, hasFill = true)
        )
    }

    // [51] star-half (RTL default)
    val StarHalf: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_star_half",
            false,
            StayarSvgLayer(
                "M12 3.4L14.16 9.11Q14.29 9.44 14.65 9.46L17.85 9.62Q20.75 9.76 18.49 11.57L15.99 13.58Q15.71 13.81 15.8 14.15L16.65 17.24Q17.41 20.04 14.98 18.45L12 16.5L12 3.4z",
                hasFill = true,
                hasStroke = false
            ),
            StayarSvgLayer(STAR_OUTLINE)
        )
    }

    // [51] ALT star-half (LTR)
    val StarHalfLtr: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_star_half_ltr",
            false,
            StayarSvgLayer(
                "M12 3.4L12 16.5L9.02 18.45Q6.59 20.04 7.35 17.24L8.2 14.15Q8.29 13.81 8.01 13.58L5.51 11.57Q3.25 9.76 6.15 9.62L9.35 9.46Q9.71 9.44 9.84 9.11L12 3.4z",
                hasFill = true,
                hasStroke = false
            ),
            StayarSvgLayer(STAR_OUTLINE)
        )
    }

    // [52] radio-on (unselected ring)
    val RadioUnselected: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_radio_unselected",
            false,
            StayarSvgLayer("M4 12a8 8 0 1 0 16 0 8 8 0 1 0-16 0")
        )
    }

    // [53] radio-off (selected ring + dot)
    val RadioSelected: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_radio_selected",
            false,
            StayarSvgLayer("M4 12a8 8 0 1 0 16 0 8 8 0 1 0-16 0", hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer("M4 12a8 8 0 1 0 16 0 8 8 0 1 0-16 0"),
            StayarSvgLayer("M8 12a4 4 0 1 0 8 0 4 4 0 1 0-8 0", hasFill = true, hasStroke = false)
        )
    }

    // [54] checkbox-checked
    val CheckboxChecked: ImageVector by lazy {
        val box = "M7 3.5h10a3.5 3.5 0 0 1 3.5 3.5v10a3.5 3.5 0 0 1-3.5 3.5H7A3.5 3.5 0 0 1 3.5 17V7A3.5 3.5 0 0 1 7 3.5z"
        buildStayarSvgIcon(
            "stayar_checkbox_checked",
            false,
            StayarSvgLayer(box, hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer(box),
            StayarSvgLayer("M7.75 12.25l3 3 5.75-6", strokeWidth = 2f)
        )
    }

    // [54] ALT checkbox-checked solid evenodd
    val CheckboxCheckedSolid: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_checkbox_checked_solid",
            false,
            StayarSvgLayer(
                "M7 3h10a4 4 0 0 1 4 4v10a4 4 0 0 1-4 4H7a4 4 0 0 1-4-4V7a4 4 0 0 1 4-4zM7.28 13.61L10.13 16.46Q10.7 17.03 11.27 16.46L16.92 10.81Q17.41 10.31 16.92 9.82L16.28 9.18Q15.79 8.69 15.29 9.18L11.05 13.42Q10.7 13.77 10.35 13.42L8.91 11.98Q8.41 11.49 7.92 11.98L7.28 12.62Q6.79 13.11 7.28 13.61z",
                hasFill = true,
                evenOdd = true,
                hasStroke = false
            )
        )
    }

    // [55] checkbox-unchecked
    val CheckboxUnchecked: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_checkbox_unchecked",
            false,
            StayarSvgLayer("M7 3.5h10a3.5 3.5 0 0 1 3.5 3.5v10a3.5 3.5 0 0 1-3.5 3.5H7A3.5 3.5 0 0 1 3.5 17V7A3.5 3.5 0 0 1 7 3.5z")
        )
    }

    // [56] lottie-alert
    val LottieAlert: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_lottie_alert",
            false,
            StayarSvgLayer("M3 12a9 9 0 1 0 18 0 9 9 0 1 0-18 0", hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer("M3 12a9 9 0 1 0 18 0 9 9 0 1 0-18 0"),
            StayarSvgLayer("M12 7.5v5.5M12 16.8v.01")
        )
    }

    // [57] lottie-fingerprint
    val LottieFingerprint: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_lottie_fingerprint",
            false,
            StayarSvgLayer("M5 14.5v-4a7 7 0 0 1 14 0v6M5 17.5v3M7.6 20v-9.5a4.4 4.4 0 0 1 8.8 0V18M10.4 17.5v-7a1.6 1.6 0 0 1 3.2 0V21")
        )
    }

    // [58] print
    val Print: ImageVector by lazy {
        val sheet = "M7.5 13.5h9a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1h-9a1 1 0 0 1-1-1v-5a1 1 0 0 1 1-1z"
        buildStayarSvgIcon(
            "stayar_print",
            false,
            StayarSvgLayer("M7 9V3.5h10V9"),
            StayarSvgLayer("M6 17H4.5A2 2 0 0 1 2.5 15v-4a2 2 0 0 1 2-2h15a2 2 0 0 1 2 2v4a2 2 0 0 1-2 2H18"),
            StayarSvgLayer(sheet, hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer(sheet),
            StayarSvgLayer("M9.5 16.8h5M17 11.8h.01")
        )
    }

    // [59] image
    val Image: ImageVector by lazy {
        val frame = "M5 4h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z"
        buildStayarSvgIcon(
            "stayar_image",
            false,
            StayarSvgLayer(frame, hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer(frame),
            StayarSvgLayer("M7 9a1.5 1.5 0 1 0 3 0a1.5 1.5 0 1 0-3 0"),
            StayarSvgLayer("M21 16l-5-5-9 9")
        )
    }

    // [60] camera
    val Camera: ImageVector by lazy {
        val body = "M4 8h3l2-3h6l2 3h3a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2v-9a2 2 0 0 1 2-2Z"
        buildStayarSvgIcon(
            "stayar_camera",
            false,
            StayarSvgLayer(body, hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer(body),
            StayarSvgLayer("M8.5 14a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0-7 0")
        )
    }

    // [61] phone
    val Phone: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_phone",
            false,
            StayarSvgLayer("M22 16.9v3a2 2 0 0 1-2.2 2 19.8 19.8 0 0 1-8.6-3.1 19.5 19.5 0 0 1-6-6A19.8 19.8 0 0 1 2.1 4.2 2 2 0 0 1 4.1 2h3a2 2 0 0 1 2 1.7c.1 1 .4 2 .7 2.9a2 2 0 0 1-.4 2.1L8.1 10a16 16 0 0 0 6 6l1.3-1.3a2 2 0 0 1 2.1-.4c.9.3 1.9.6 2.9.7a2 2 0 0 1 1.6 1.9Z")
        )
    }

    // [62] access-time
    val AccessTime: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_access_time",
            false,
            StayarSvgLayer("M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0", hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer("M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0"),
            StayarSvgLayer("M12 7v5l3.5 2")
        )
    }

    // [63] lock-open
    val LockOpen: ImageVector by lazy {
        val body = "M7 11h10a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2v-6a2 2 0 0 1 2-2z"
        buildStayarSvgIcon(
            "stayar_lock_open",
            false,
            StayarSvgLayer(body, hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer(body),
            StayarSvgLayer("M8 11V7a4 4 0 0 1 7.6-1.5"),
            StayarSvgLayer("M12 16v.01")
        )
    }

    // [64] archive
    val Archive: ImageVector by lazy {
        val lid = "M4 4h16a1.5 1.5 0 0 1 1.5 1.5v2A1.5 1.5 0 0 1 20 9H4a1.5 1.5 0 0 1-1.5-1.5v-2A1.5 1.5 0 0 1 4 4z"
        buildStayarSvgIcon(
            "stayar_archive",
            false,
            StayarSvgLayer(lid, hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer(lid),
            StayarSvgLayer("M4.5 9v9.5a2 2 0 0 0 2 2h11a2 2 0 0 0 2-2V9"),
            StayarSvgLayer("M10 13.5h4")
        )
    }

    // [65] upload-file
    val UploadFile: ImageVector by lazy {
        val doc = "M14 3H6.5A2.5 2.5 0 0 0 4 5.5v13A2.5 2.5 0 0 0 6.5 21h11a2.5 2.5 0 0 0 2.5-2.5V9z"
        buildStayarSvgIcon(
            "stayar_upload_file",
            false,
            StayarSvgLayer(doc, hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer(doc),
            StayarSvgLayer("M14 3v4.5A1.5 1.5 0 0 0 15.5 9H20"),
            StayarSvgLayer("M12 18v-5.5M9.5 14.5L12 12l2.5 2.5")
        )
    }

    // [66] auto-fix-high
    val AutoFixHigh: ImageVector by lazy {
        val wand = "M15 4l5 5L8 21l-5-5L15 4z"
        buildStayarSvgIcon(
            "stayar_auto_fix_high",
            false,
            StayarSvgLayer(wand, hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer(wand),
            StayarSvgLayer("M12.5 6.5l5 5"),
            StayarSvgLayer("M5 4v3M3.5 5.5h3M19 16v3M17.5 17.5h3")
        )
    }

    // [67] info
    val Info: ImageVector by lazy {
        buildStayarSvgIcon(
            "stayar_info",
            false,
            StayarSvgLayer("M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0", hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer("M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0"),
            StayarSvgLayer("M12 16v-4M12 8h.01")
        )
    }

    // [68] auto-awesome
    val AutoAwesome: ImageVector by lazy {
        val main = "M12 3l1.6 4.4L18 9l-4.4 1.6L12 15l-1.6-4.4L6 9l4.4-1.6L12 3Z"
        buildStayarSvgIcon(
            "stayar_auto_awesome",
            false,
            StayarSvgLayer(main, hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer(main),
            StayarSvgLayer("M19 14l.8 2.2L22 17l-2.2.8L19 20l-.8-2.2L16 17l2.2-.8L19 14Z"),
            StayarSvgLayer("M5 15l.6 1.4L7 17l-1.4.6L5 19l-.6-1.4L3 17l1.4-.6L5 15Z")
        )
    }

    // [69] explore
    val Explore: ImageVector by lazy {
        val needle = "M15.5 8.5l-2 5-5 2 2-5 5-2z"
        buildStayarSvgIcon(
            "stayar_explore",
            false,
            StayarSvgLayer("M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0"),
            StayarSvgLayer(needle, hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer(needle)
        )
    }

    // [70] vpn-key
    val VpnKey: ImageVector by lazy {
        val ring = "M4 15a4 4 0 1 0 8 0a4 4 0 1 0-8 0"
        buildStayarSvgIcon(
            "stayar_vpn_key",
            false,
            StayarSvgLayer(ring, hasFill = true, fillAlpha = 0.16f, hasStroke = false),
            StayarSvgLayer(ring),
            StayarSvgLayer("M10.9 12.1L19 4M16 7l3 3M18 5l2 2")
        )
    }
}
