package com.workshop.ledger.ui.icons

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.workshop.ledger.ui.NavKey
import com.workshop.ledger.ui.theme.LocalStayarColors

object StayarIcons {
    // Batch 1 — Navigation & Core UI
    val Home: ImageVector get() = StayarNavAndCoreIcons.Home
    val HomeActive: ImageVector get() = StayarNavAndCoreIcons.HomeActive
    val Calendar: ImageVector get() = StayarNavAndCoreIcons.Calendar
    val CalendarActive: ImageVector get() = StayarNavAndCoreIcons.CalendarFilled
    val CalendarFilled: ImageVector get() = StayarNavAndCoreIcons.CalendarFilled
    val Expenses: ImageVector get() = StayarNavAndCoreIcons.Expenses
    val ExpensesActive: ImageVector get() = StayarNavAndCoreIcons.ExpensesActive
    val Assessment: ImageVector get() = StayarNavAndCoreIcons.Assessment
    val AssessmentActive: ImageVector get() = StayarNavAndCoreIcons.AssessmentActive
    val More: ImageVector get() = StayarNavAndCoreIcons.More
    val MoreActive: ImageVector get() = StayarNavAndCoreIcons.MoreActive
    val SettingsFilled: ImageVector get() = StayarNavAndCoreIcons.SettingsFilled
    val Settings: ImageVector get() = StayarNavAndCoreIcons.Settings
    val SearchFilled: ImageVector get() = StayarNavAndCoreIcons.SearchFilled
    val Search: ImageVector get() = StayarNavAndCoreIcons.Search
    val SearchAppCompat: ImageVector get() = StayarNavAndCoreIcons.Search
    val Close: ImageVector get() = StayarNavAndCoreIcons.Close
    val CloseAppCompat: ImageVector get() = StayarNavAndCoreIcons.Close
    val Add: ImageVector get() = StayarNavAndCoreIcons.Add
    val ChevronRight: ImageVector get() = StayarNavAndCoreIcons.ChevronRight
    val ChevronLeft: ImageVector get() = StayarNavAndCoreIcons.ChevronLeft
    val ChevronRightAppCompat: ImageVector get() = StayarNavAndCoreIcons.ChevronRight
    val ArrowDropUp: ImageVector get() = StayarNavAndCoreIcons.ArrowDropUp
    val ArrowDropDown: ImageVector get() = StayarNavAndCoreIcons.ArrowDropDown
    val ArrowBack: ImageVector get() = StayarNavAndCoreIcons.ArrowBack
    val ArrowBackRtl: ImageVector get() = StayarNavAndCoreIcons.ArrowBackRtl
    val Help: ImageVector get() = StayarNavAndCoreIcons.Help
    val LightMode: ImageVector get() = StayarNavAndCoreIcons.LightMode
    val DarkMode: ImageVector get() = StayarNavAndCoreIcons.DarkMode

    // Batch 2 — Finance, Site Records, Security & Status
    val Wages: ImageVector get() = StayarDomainAndControlIcons.Wages
    val Wallet: ImageVector get() = StayarDomainAndControlIcons.Wallet
    val Paid: ImageVector get() = StayarDomainAndControlIcons.Paid
    val Receipt: ImageVector get() = StayarDomainAndControlIcons.Receipt
    val PieChart: ImageVector get() = StayarDomainAndControlIcons.PieChart
    val Bolt: ImageVector get() = StayarDomainAndControlIcons.Bolt
    val Swap: ImageVector get() = StayarDomainAndControlIcons.Swap
    val Folder: ImageVector get() = StayarDomainAndControlIcons.Folder
    val Groups: ImageVector get() = StayarDomainAndControlIcons.Groups
    val Description: ImageVector get() = StayarDomainAndControlIcons.Description
    val Download: ImageVector get() = StayarDomainAndControlIcons.Download
    val Edit: ImageVector get() = StayarDomainAndControlIcons.Edit
    val Delete: ImageVector get() = StayarDomainAndControlIcons.Delete
    val History: ImageVector get() = StayarDomainAndControlIcons.History
    val Shield: ImageVector get() = StayarDomainAndControlIcons.Shield
    val Warning: ImageVector get() = StayarDomainAndControlIcons.Warning
    val LockFilled: ImageVector get() = StayarDomainAndControlIcons.LockFilled
    val Lock: ImageVector get() = StayarDomainAndControlIcons.Lock
    val Check: ImageVector get() = StayarDomainAndControlIcons.Check
    val CheckCircle: ImageVector get() = StayarDomainAndControlIcons.CheckCircle

    // Batch 3 — Text Tools, Ratings, Controls & Lottie SVGs
    val ContentCut: ImageVector get() = StayarDomainAndControlIcons.ContentCut
    val Mic: ImageVector get() = StayarDomainAndControlIcons.Mic
    val SelectAll: ImageVector get() = StayarDomainAndControlIcons.SelectAll
    val Share: ImageVector get() = StayarDomainAndControlIcons.Share
    val ContentCopy: ImageVector get() = StayarDomainAndControlIcons.ContentCopy
    val ContentPaste: ImageVector get() = StayarDomainAndControlIcons.ContentPaste
    val StarFull: ImageVector get() = StayarDomainAndControlIcons.StarFull
    val StarHalf: ImageVector get() = StayarDomainAndControlIcons.StarHalf
    val StarHalfLtr: ImageVector get() = StayarDomainAndControlIcons.StarHalfLtr
    val RadioUnselected: ImageVector get() = StayarDomainAndControlIcons.RadioUnselected
    val RadioSelected: ImageVector get() = StayarDomainAndControlIcons.RadioSelected
    val CheckboxChecked: ImageVector get() = StayarDomainAndControlIcons.CheckboxChecked
    val CheckboxCheckedSolid: ImageVector get() = StayarDomainAndControlIcons.CheckboxCheckedSolid
    val CheckboxUnchecked: ImageVector get() = StayarDomainAndControlIcons.CheckboxUnchecked
    val LottieAlert: ImageVector get() = StayarDomainAndControlIcons.LottieAlert
    val LottieFingerprint: ImageVector get() = StayarDomainAndControlIcons.LottieFingerprint

    // Batch 4 — Zero-Material-Icons Parity Icons
    val Visibility: ImageVector get() = StayarNavAndCoreIcons.Visibility
    val VisibilityOff: ImageVector get() = StayarNavAndCoreIcons.VisibilityOff
    val Menu: ImageVector get() = StayarNavAndCoreIcons.Menu
    val MenuOpen: ImageVector get() = StayarNavAndCoreIcons.MenuOpen
    val VolumeOn: ImageVector get() = StayarNavAndCoreIcons.VolumeOn
    val VolumeOff: ImageVector get() = StayarNavAndCoreIcons.VolumeOff
    val ExitToApp: ImageVector get() = StayarNavAndCoreIcons.ExitToApp
    val Remove: ImageVector get() = StayarNavAndCoreIcons.Remove
    val ArrowUpward: ImageVector get() = StayarNavAndCoreIcons.ArrowUpward
    val ArrowDownward: ImageVector get() = StayarNavAndCoreIcons.ArrowDownward
    val Undo: ImageVector get() = StayarNavAndCoreIcons.Undo
    val Keyboard: ImageVector get() = StayarNavAndCoreIcons.Keyboard
    val Dialpad: ImageVector get() = StayarNavAndCoreIcons.Dialpad
    val Backspace: ImageVector get() = StayarNavAndCoreIcons.Backspace
    val ZoomIn: ImageVector get() = StayarNavAndCoreIcons.ZoomIn
    val ZoomOut: ImageVector get() = StayarNavAndCoreIcons.ZoomOut
    val PlayArrow: ImageVector get() = StayarNavAndCoreIcons.PlayArrow
    val Refresh: ImageVector get() = StayarNavAndCoreIcons.Refresh

    val Print: ImageVector get() = StayarDomainAndControlIcons.Print
    val Image: ImageVector get() = StayarDomainAndControlIcons.Image
    val Camera: ImageVector get() = StayarDomainAndControlIcons.Camera
    val Phone: ImageVector get() = StayarDomainAndControlIcons.Phone
    val AccessTime: ImageVector get() = StayarDomainAndControlIcons.AccessTime
    val LockOpen: ImageVector get() = StayarDomainAndControlIcons.LockOpen
    val Archive: ImageVector get() = StayarDomainAndControlIcons.Archive
    val UploadFile: ImageVector get() = StayarDomainAndControlIcons.UploadFile
    val AutoFixHigh: ImageVector get() = StayarDomainAndControlIcons.AutoFixHigh
    val Info: ImageVector get() = StayarDomainAndControlIcons.Info
    val AutoAwesome: ImageVector get() = StayarDomainAndControlIcons.AutoAwesome
    val Explore: ImageVector get() = StayarDomainAndControlIcons.Explore
    val VpnKey: ImageVector get() = StayarDomainAndControlIcons.VpnKey
    val CalendarBlank: ImageVector get() = StayarNavAndCoreIcons.CalendarBlank
    val ChevronDown: ImageVector get() = StayarNavAndCoreIcons.ChevronDown
    val TrendUp: ImageVector get() = StayarNavAndCoreIcons.TrendUp
    val TrendDown: ImageVector get() = StayarNavAndCoreIcons.TrendDown
    val Vault: ImageVector get() = StayarNavAndCoreIcons.Vault
    val ExpenseVoucher: ImageVector get() = StayarNavAndCoreIcons.ExpenseVoucher
    val ClipboardCheck: ImageVector get() = StayarNavAndCoreIcons.ClipboardCheck
    val Helmet: ImageVector get() = StayarNavAndCoreIcons.Helmet
    val Wrench: ImageVector get() = StayarNavAndCoreIcons.Wrench
    val BadgeCustom: ImageVector get() = StayarNavAndCoreIcons.BadgeCustom
    val CalendarCheck: ImageVector get() = StayarNavAndCoreIcons.CalendarCheck
    val NavToday: ImageVector get() = StayarNavAndCoreIcons.NavToday
    val NavTodayActive: ImageVector get() = StayarNavAndCoreIcons.NavTodayActive
    val NavAttendance: ImageVector get() = StayarNavAndCoreIcons.NavAttendance
    val NavAttendanceActive: ImageVector get() = StayarNavAndCoreIcons.NavAttendanceActive
    val NavDashboard: ImageVector get() = StayarNavAndCoreIcons.NavDashboard
    val NavDashboardActive: ImageVector get() = StayarNavAndCoreIcons.NavDashboardActive
    val NavMore: ImageVector get() = StayarNavAndCoreIcons.NavMore
    val NavMoreActive: ImageVector get() = StayarNavAndCoreIcons.NavMoreActive
    val CashIn: ImageVector get() = StayarNavAndCoreIcons.CashIn
    val CashOut: ImageVector get() = StayarNavAndCoreIcons.CashOut
    val PayoutSend: ImageVector get() = StayarNavAndCoreIcons.PayoutSend
    val TransferPillars: ImageVector get() = StayarNavAndCoreIcons.TransferPillars
    val ReceiptTray: ImageVector get() = StayarNavAndCoreIcons.ReceiptTray
    val SettlementScales: ImageVector get() = StayarNavAndCoreIcons.SettlementScales
    val Cards: ImageVector get() = StayarNavAndCoreIcons.Cards
    val Grid: ImageVector get() = StayarNavAndCoreIcons.Grid
    val SpiritLevel: ImageVector get() = StayarNavAndCoreIcons.SpiritLevel
    val Blueprint: ImageVector get() = StayarNavAndCoreIcons.Blueprint
    val Compass: ImageVector get() = StayarNavAndCoreIcons.Compass
    val PlumbBob: ImageVector get() = StayarNavAndCoreIcons.PlumbBob
    val CrewUsers: ImageVector get() = StayarNavAndCoreIcons.CrewUsers
    val BarChart: ImageVector get() = StayarNavAndCoreIcons.BarChart
    val PieChartPopout: ImageVector get() = StayarNavAndCoreIcons.PieChartPopout
    val WageChart: ImageVector get() = StayarNavAndCoreIcons.WageChart
    val Layers: ImageVector get() = StayarNavAndCoreIcons.Layers
    val Trowel: ImageVector get() = StayarNavAndCoreIcons.Trowel
    val MoreHorizontal: ImageVector get() = StayarNavAndCoreIcons.MoreHorizontal
    val UserEdit: ImageVector get() = StayarNavAndCoreIcons.UserEdit
    val Adjustment: ImageVector get() = StayarNavAndCoreIcons.Adjustment
    val Cheque: ImageVector get() = StayarNavAndCoreIcons.Cheque
    val CardPay: ImageVector get() = StayarNavAndCoreIcons.CardPay
    val Cash: ImageVector get() = StayarNavAndCoreIcons.Cash
    val BankTransfer: ImageVector get() = StayarNavAndCoreIcons.BankTransfer
    val Paperclip: ImageVector get() = StayarNavAndCoreIcons.Paperclip
    val Ban: ImageVector get() = StayarNavAndCoreIcons.Ban

    fun forNav(nav: NavKey, active: Boolean = false): ImageVector = when (nav) {
        NavKey.TODAY -> if (active) NavTodayActive else NavToday
        NavKey.DASHBOARD -> if (active) NavDashboardActive else NavDashboard
        NavKey.ATTENDANCE -> if (active) NavAttendanceActive else NavAttendance
        NavKey.EXPENSES -> if (active) ExpensesActive else Expenses
        NavKey.RECEIPTS -> Wallet
        NavKey.PAYOUTS -> Paid
        NavKey.ADJUSTMENTS -> Bolt
        NavKey.TRANSFERS -> TransferPillars
        NavKey.WAGES -> Wages
        NavKey.USERS -> Groups
        NavKey.REPORTS -> if (active) AssessmentActive else Assessment
        NavKey.SETTLEMENT -> PieChart
        NavKey.HEALTH -> Shield
        NavKey.PROJECTS -> Folder
        NavKey.GUIDE -> Help
        NavKey.SETTINGS -> if (active) SettingsFilled else Settings
    }
}

@Composable
fun StayarCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String? = null,
    checkedTint: Color = LocalStayarColors.current.accent,
    uncheckedTint: Color = LocalStayarColors.current.textDim
) {
    val tint = if (!enabled) uncheckedTint.copy(alpha = 0.45f) else if (checked) checkedTint else uncheckedTint
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(48.dp)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = onCheckedChange
            )
    ) {
        Icon(
            imageVector = if (checked) StayarIcons.CheckboxChecked else StayarIcons.CheckboxUnchecked,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
    }
}
