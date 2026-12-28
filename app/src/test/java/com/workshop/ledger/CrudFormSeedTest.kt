package com.workshop.ledger

import com.workshop.ledger.ui.screens.CrudEditorSeed
import com.workshop.ledger.ui.screens.decodeCrudEditorSeed
import com.workshop.ledger.ui.screens.encodeCrudEditorSeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CrudFormSeedTest {

    @Test
    fun nullSeedRoundTripsToNull() {
        val encoded = encodeCrudEditorSeed(null)
        assertEquals(emptyList<String>(), encoded)
        assertNull(decodeCrudEditorSeed(encoded))
    }

    @Test
    fun allSevenSeedTypesRoundTripWithEditAndCreateVariants() {
        val seeds = listOf(
            CrudEditorSeed.Expense(
                editId = null,
                date = "2026-03-21",
                amount = "1250000",
                desc = "خرید سیمان",
                catId = "cat_materials",
                payerId = "shared",
                active = true
            ),
            CrudEditorSeed.Expense(
                editId = "exp_42",
                date = "2026-03-22",
                amount = "450000",
                desc = "",
                catId = "cat_tools",
                payerId = "u_master_1",
                active = false
            ),
            CrudEditorSeed.Receipt(
                editId = "rec_7",
                dateFrom = "2026-03-01",
                dateTo = "2026-03-20",
                receivedDate = "2026-03-21",
                amount = "25000000",
                desc = "واریز کارفرما",
                active = true
            ),
            CrudEditorSeed.Payout(
                editId = "pay_9",
                date = "2026-03-23",
                userId = "u_app_1",
                payerId = "u_master_2",
                payoutMode = "staff",
                payMethod = "check",
                checkStatus = "cleared",
                amount = "3000000",
                desc = "چک مساعده",
                active = false
            ),
            CrudEditorSeed.Transfer(
                editId = "tr_3",
                date = "2026-03-24",
                kind = "peer",
                fromId = "u_master_1",
                toId = "u_master_2",
                amount = "5000000",
                desc = "جابجایی بین اوستاها",
                active = true
            ),
            CrudEditorSeed.Adjustment(
                editId = "adj_11",
                date = "2026-03-25",
                userId = "u_app_2",
                kind = "deduction",
                amount = "200000",
                desc = "کسر ابزار",
                active = true
            ),
            CrudEditorSeed.Wage(
                editId = null,
                userId = "u_app_1",
                amount = "1100000",
                date = "2026-03-26"
            ),
            CrudEditorSeed.User(
                editId = "u_custom_5",
                name = "علی رضایی",
                userType = "custom",
                role = "راننده",
                workFactor = "1.25",
                defaultWage = "950000",
                phone = "09120000000",
                notes = "شیفت صبح",
                active = false
            )
        )

        seeds.forEach { original ->
            val encoded = encodeCrudEditorSeed(original)
            val decoded = decodeCrudEditorSeed(encoded)
            assertEquals("Round-trip mismatch for $original", original, decoded)
        }
    }

    @Test
    fun malformedOrTruncatedPayloadsSafelyReturnNull() {
        assertNull(decodeCrudEditorSeed(listOf("unknown_type", "1", "2")))
        assertNull(decodeCrudEditorSeed(listOf("expense", "exp_1")))
        assertNull(decodeCrudEditorSeed(listOf("receipt", "rec_1", "2026-03-01")))
        assertNull(decodeCrudEditorSeed(listOf("payout", "pay_1", "2026-03-01")))
        assertNull(decodeCrudEditorSeed(listOf("transfer", "tr_1", "2026-03-01")))
        assertNull(decodeCrudEditorSeed(listOf("adjustment", "adj_1", "2026-03-01")))
        assertNull(decodeCrudEditorSeed(listOf("wage", "w_1")))
        assertNull(decodeCrudEditorSeed(listOf("user", "u_1", "name")))
    }

    @Test
    fun invalidBooleanFlagFallsBackToTrue() {
        val raw = listOf("expense", "", "2026-03-21", "100", "", "cat", "shared", "not_a_bool")
        val decoded = decodeCrudEditorSeed(raw) as CrudEditorSeed.Expense
        assertEquals(true, decoded.active)
    }
}
