package com.workshop.ledger

import com.workshop.ledger.domain.DomainAdjustment
import com.workshop.ledger.domain.DomainAttachment
import com.workshop.ledger.domain.DomainExpense
import com.workshop.ledger.domain.DomainPayout
import com.workshop.ledger.domain.DomainReceipt
import com.workshop.ledger.domain.DomainStrings
import com.workshop.ledger.domain.DomainTransfer
import com.workshop.ledger.domain.DomainUser
import com.workshop.ledger.domain.DomainWage
import com.workshop.ledger.ui.screens.CrudLedgerIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class CrudLedgerIndexTest {

    private val pid = "prj_test"

    @Test
    fun `persian and digit normalization matches Arabic yeh kaf and Persian digits without cross-field false positives`() {
        val u1 = DomainUser(projectId = pid, id = "u1", name = "علي اكبري", type = "master", createdAt = 10L)
        val u2 = DomainUser(projectId = pid, id = "u2", name = "حسن محمدی", type = "apprentice", createdAt = 20L)
        val userMap = mapOf(u1.id to u1, u2.id to u2)
        val catMap = mapOf("c1" to "مصالح ۳", "c2" to "ابزار")

        val expenses = listOf(
            DomainExpense(
                projectId = pid,
                id = "e1",
                date = "2025-05-01",
                description = "خرید کیسه سیمان",
                categoryId = "c1",
                payerId = "u1",
                amount = 1_500_000L,
                createdAt = 100L,
                updatedAt = 100L
            ),
            DomainExpense(
                projectId = pid,
                id = "e2",
                date = "2025-05-02",
                description = "کرایه وانت",
                categoryId = null,
                payerId = "shared",
                amount = 400_000L,
                createdAt = 200L,
                updatedAt = 200L,
                voidedAt = 250L
            )
        )

        val indexed = CrudLedgerIndex.indexExpenses(expenses, userMap, catMap)

        // Arabic ي/ك query matches Persian ی/ک description
        val qArabic = DomainStrings.normalizeFaText("كيسه سيمان")
        assertEquals(listOf("e1"), CrudLedgerIndex.filterExpenses(indexed, qArabic, null, showVoided = false).map { it.id })

        // Latin digit 3 query matches Persian ۳ in category
        val qDigit = DomainStrings.normalizeFaText("مصالح 3")
        assertEquals(listOf("e1"), CrudLedgerIndex.filterExpenses(indexed, qDigit, null, showVoided = false).map { it.id })

        // Cross-field boundary: "سیمان" (description) + "علی" (payer) must NOT match "ن ع"
        val qCross = DomainStrings.normalizeFaText("سیمان علي")
        assertTrue(CrudLedgerIndex.filterExpenses(indexed, qCross, null, showVoided = true).isEmpty())

        // Category "__none__" + showVoided = true reveals e2 only
        assertTrue(CrudLedgerIndex.filterExpenses(indexed, "", "__none__", showVoided = false).isEmpty())
        assertEquals(listOf("e2"), CrudLedgerIndex.filterExpenses(indexed, "", "__none__", showVoided = true).map { it.id })

        // "صندوق کارگاه" matches shared expense
        val qShared = DomainStrings.normalizeFaText("صندوق")
        assertEquals(listOf("e2"), CrudLedgerIndex.filterExpenses(indexed, qShared, null, showVoided = true).map { it.id })
    }

    @Test
    fun `attachments index preserves firstOrNull per owner and lookup is constant time`() {
        val a1 = DomainAttachment(
            id = "a1", projectId = pid, ownerType = "expense", ownerId = "e1",
            relativePath = "att/first.jpg", sha256 = "s1", mime = "image/jpeg", size = 100L, createdAt = 1L
        )
        val a2 = DomainAttachment(
            id = "a2", projectId = pid, ownerType = "expense", ownerId = "e1",
            relativePath = "att/second.jpg", sha256 = "s2", mime = "image/jpeg", size = 200L, createdAt = 2L
        )
        val b1 = DomainAttachment(
            id = "b1", projectId = pid, ownerType = "payout", ownerId = "p1",
            relativePath = "att/p1.jpg", sha256 = "s3", mime = "image/jpeg", size = 150L, createdAt = 3L
        )

        val map = CrudLedgerIndex.indexAttachments(listOf(a1, a2, b1))
        assertSame(a1, map["expense" to "e1"])
        assertSame(b1, map["payout" to "p1"])
        assertNull(map["receipt" to "r1"])
    }

    @Test
    fun `users sorting and wage worker active timeline match ledger rules`() {
        val uDeleted = DomainUser(projectId = pid, id = "u_del", name = "زکی", type = "master", createdAt = 1L, deletedAt = 99L)
        val uMasterLate = DomainUser(projectId = pid, id = "u_m2", name = "اوستا دوم", type = "master", createdAt = 20L)
        val uMasterEarly = DomainUser(projectId = pid, id = "u_m1", name = "اوستا اول", type = "master", createdAt = 10L)
        val uApp = DomainUser(projectId = pid, id = "u_a1", name = "شاگرد", type = "apprentice", role = "گچ‌کار", createdAt = 5L)

        val sortedWithVoided = CrudLedgerIndex.sortUsersPool(
            allUsers = listOf(uDeleted, uMasterLate, uApp, uMasterEarly),
            nonDeletedUsers = listOf(uMasterEarly, uMasterLate, uApp),
            showVoided = true
        )
        assertEquals(listOf("u_m1", "u_m2", "u_a1", "u_del"), sortedWithVoided.map { it.id })

        val indexedUsers = CrudLedgerIndex.indexUsers(sortedWithVoided)
        assertEquals(listOf("u_a1"), CrudLedgerIndex.filterUsers(indexedUsers, DomainStrings.normalizeFaText("گچكار")).map { it.id })

        val wages = listOf(
            DomainWage(projectId = pid, id = "w_old", userId = "u_a1", rate = 800_000L, effectiveDate = "2025-04-01", createdAt = 10L),
            DomainWage(projectId = pid, id = "w_cur", userId = "u_a1", rate = 950_000L, effectiveDate = "2025-05-01", createdAt = 20L),
            DomainWage(projectId = pid, id = "w_void", userId = "u_a1", rate = 990_000L, effectiveDate = "2025-05-05", createdAt = 25L, voidedAt = 30L),
            DomainWage(projectId = pid, id = "w_future", userId = "u_a1", rate = 1_100_000L, effectiveDate = "2025-06-01", createdAt = 35L)
        )
        val indexedWorkers = CrudLedgerIndex.indexWageWorkers(listOf(uApp), "پروژه نمونه")
        val itemsActiveOnly = CrudLedgerIndex.buildWageWorkerItems(indexedWorkers, wages, "", showVoided = false, todayIso = "2025-05-10")
        assertEquals(1, itemsActiveOnly.size)
        assertEquals("w_cur", itemsActiveOnly.first().activeWage?.id)
        assertEquals(listOf("w_future", "w_cur", "w_old"), itemsActiveOnly.first().timelineWages.map { it.id })

        val itemsWithVoided = CrudLedgerIndex.buildWageWorkerItems(indexedWorkers, wages, "", showVoided = true, todayIso = "2025-05-10")
        assertEquals(listOf("w_future", "w_void", "w_cur", "w_old"), itemsWithVoided.first().timelineWages.map { it.id })
    }

    @Test
    fun `receipts payouts transfers and adjustments filter with 500-row ledger cleanly`() {
        val u1 = DomainUser(projectId = pid, id = "u1", name = "رضا", type = "master", createdAt = 1L)
        val u2 = DomainUser(projectId = pid, id = "u2", name = "کریم", type = "apprentice", createdAt = 2L)
        val userMap = mapOf(u1.id to u1, u2.id to u2)

        val largeExpenses = (1..500).map { idx ->
            DomainExpense(
                projectId = pid,
                id = "e_$idx",
                date = "2025-05-01",
                description = if (idx % 10 == 0) "آهن تیراهن شماره $idx" else "مصالح متفرقه $idx",
                categoryId = "c1",
                payerId = "u1",
                amount = 100_000L,
                createdAt = idx.toLong(),
                updatedAt = idx.toLong()
            )
        }
        val indexedExp = CrudLedgerIndex.indexExpenses(largeExpenses, userMap, mapOf("c1" to "آهن‌آلات"))
        assertEquals(500, indexedExp.size)
        val filteredAhan = CrudLedgerIndex.filterExpenses(indexedExp, DomainStrings.normalizeFaText("تيراهن"), null, false)
        assertEquals(50, filteredAhan.size)

        val rec = DomainReceipt(projectId = pid, id = "r1", dateFrom = "2025-05-01", dateTo = "2025-05-10", amount = 5_000_000L, description = "قسط اول کارفرما", createdAt = 1L, updatedAt = 1L)
        assertEquals(1, CrudLedgerIndex.filterReceipts(CrudLedgerIndex.indexReceipts(listOf(rec), "مهندس پاکزاد", "برج صدف"), DomainStrings.normalizeFaText("پاكزاد"), false).size)

        val pay = DomainPayout(projectId = pid, id = "p1", date = "2025-05-03", userId = "u2", amount = 300_000L, method = "transfer", description = "مساعده", createdAt = 1L, updatedAt = 1L)
        assertEquals(1, CrudLedgerIndex.filterPayouts(CrudLedgerIndex.indexPayouts(listOf(pay), userMap), DomainStrings.normalizeFaText("حواله"), false).size)

        val trf = DomainTransfer(projectId = pid, id = "t1", date = "2025-05-04", toId = "u1", amount = 200_000L, kind = "advance", createdAt = 1L, updatedAt = 1L)
        assertEquals(1, CrudLedgerIndex.filterTransfers(CrudLedgerIndex.indexTransfers(listOf(trf), userMap), DomainStrings.normalizeFaText("مساعده اوستا"), false).size)

        val adj = DomainAdjustment(projectId = pid, id = "a1", date = "2025-05-05", userId = "u2", kind = "bonus", amount = 150_000L, description = "پاداش اضافی", createdAt = 1L, updatedAt = 1L)
        assertFalse(CrudLedgerIndex.filterAdjustments(CrudLedgerIndex.indexAdjustments(listOf(adj), userMap), DomainStrings.normalizeFaText("کريم"), false).isEmpty())
    }
}
