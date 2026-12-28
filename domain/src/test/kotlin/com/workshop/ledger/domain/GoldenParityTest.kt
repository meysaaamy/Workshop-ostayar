package com.workshop.ledger.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.math.BigInteger

/**
 * Acceptance Criteria #1: Executes Kotlin :domain functions against ALL golden vectors
 * emitted from actual Src TypeScript modules into golden/scenarios.json.
 */
class GoldenParityTest {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private fun loadGoldenRoot(): JsonObject {
        val candidates = listOf(
            File("golden/scenarios.json"),
            File("../golden/scenarios.json"),
            File("../../golden/scenarios.json")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate golden/scenarios.json from ${File(".").absolutePath}")
        return json.parseToJsonElement(file.readText(Charsets.UTF_8)).jsonObject
    }

    private fun JsonObject.strVal(key: String): String =
        (this[key] as JsonPrimitive).content

    private fun JsonObject.longVal(key: String): Long =
        (this[key] as JsonPrimitive).content.toLong()

    private fun JsonObject.intVal(key: String): Int =
        (this[key] as JsonPrimitive).content.toInt()

    private fun JsonObject.boolVal(key: String): Boolean =
        (this[key] as JsonPrimitive).boolean

    @Test
    fun parityRoundJsAllVectorsPass() {
        val root = loadGoldenRoot()
        val cases = root["roundJsCases"]!!.jsonArray
        assertTrue(cases.isNotEmpty())
        for (el in cases) {
            val obj = el.jsonObject
            val input = obj.strVal("input")
            val expected = obj.strVal("expected")
            val actual = ExactMath.roundJs(Rational.fromDecimalString(input)).toString()
            assertEquals("roundJs mismatch for $input", expected, actual)
        }
    }

    @Test
    fun parityAttFractionAndDayFractionPass() {
        val root = loadGoldenRoot()
        val attCases = root["attFractionCases"]!!.jsonArray
        assertEquals(43, attCases.size)
        for (el in attCases) {
            val obj = el.jsonObject
            val kind = obj.strVal("kind")
            val hh = obj.intVal("halfHours")
            val ot = Rational.fromDecimalString(obj.strVal("overtimeFactor"))
            val expectedValid = obj.boolVal("valid")
            val actual = StayarEngine.attFraction(kind, hh, ot)
            if (!expectedValid) {
                assertNull("Expected INVALID for kind=$kind halfHours=$hh ot=$ot", actual)
            } else {
                assertNotNull("Expected VALID for kind=$kind halfHours=$hh ot=$ot", actual)
                assertEquals(BigInteger(obj.strVal("num")), actual!!.num)
                assertEquals(BigInteger(obj.strVal("den")), actual.den)
                assertEquals(obj.strVal("decimal4"), actual.toDecimalString(4))
            }
        }

        val dayCases = root["dayFractionCases"]!!.jsonArray
        assertEquals(5, dayCases.size)
        for (el in dayCases) {
            val obj = el.jsonObject
            val pen = Rational.fromDecimalString(obj.strVal("absentPenalty"))
            val actual = StayarEngine.dayFraction("ABSENT", 0, Rational.ONE, pen)!!
            assertEquals(BigInteger(obj.strVal("num")), actual.num)
            assertEquals(BigInteger(obj.strVal("den")), actual.den)
            assertEquals(obj.strVal("decimal4"), actual.toDecimalString(4))
        }
    }

    @Test
    fun parityWageRateForCasesPass() {
        val root = loadGoldenRoot()
        val cases = root["wageRateCases"]!!.jsonArray
        assertEquals(6, cases.size)
        for (el in cases) {
            val obj = el.jsonObject
            val id = obj.strVal("id")
            val wages = obj["wages"]!!.jsonArray.map { wEl ->
                val w = wEl.jsonObject
                DomainWage(
                    projectId = w.strVal("projectId"),
                    id = w.strVal("id"),
                    userId = w.strVal("userId"),
                    rate = w.longVal("rate"),
                    effectiveDate = w.strVal("effectiveDate")
                )
            }
            val dateIso = obj.strVal("dateIso")
            val expected = obj.longVal("expected")
            val actual = StayarEngine.wageRateFor(wages, dateIso)
            assertEquals("wageRateFor mismatch at $id", expected, actual)
        }
    }

    @Test
    fun parityAllocate100SeededAndEdgeCasesPass() {
        val root = loadGoldenRoot()
        val seedCases = root["allocateSeedCases"]!!.jsonArray
        assertEquals(100, seedCases.size)
        val edgeCases = root["allocateEdgeCases"]!!.jsonArray
        assertEquals(4, edgeCases.size)

        for (el in seedCases + edgeCases) {
            val obj = el.jsonObject
            val id = obj.strVal("id")
            val total = obj.longVal("total")
            val weights = obj["weights"]!!.jsonArray.map { Rational.fromDecimalString(it.jsonPrimitive.content) }
            val expected = obj["allocated"]!!.jsonArray.map { it.jsonPrimitive.content.toLong() }
            val actual = ExactMath.allocate(total, weights)
            assertEquals("allocate mismatch at $id", expected, actual)
        }
    }

    @Test
    fun parityReceiptShareCasesPass() {
        val root = loadGoldenRoot()
        val cases = root["receiptShareCases"]!!.jsonArray
        assertEquals(8, cases.size)
        for (el in cases) {
            val obj = el.jsonObject
            val id = obj.strVal("id")
            val recObj = obj["receipt"]!!.jsonObject
            val rngObj = obj["range"]!!.jsonObject
            val actual = StayarEngine.receiptShare(
                dateFrom = recObj.strVal("dateFrom"),
                dateTo = recObj.strVal("dateTo"),
                amount = recObj.longVal("amount"),
                range = DateRangeFilter(rngObj.strVal("from"), rngObj.strVal("to"))
            )
            assertEquals("receiptShare mismatch at $id", obj.longVal("expected"), actual)
        }
    }

    @Test
    fun parityParseMoneyAndWordsCasesPass() {
        val root = loadGoldenRoot()
        val cases = root["parseMoneyCases"]!!.jsonArray
        assertEquals(9, cases.size)
        for (el in cases) {
            val obj = el.jsonObject
            val raw = obj.strVal("raw")
            val actual = ExactMath.parseMoney(raw)
            assertEquals("amount mismatch for '$raw'", obj.longVal("amount"), actual.amount)
            assertEquals("clamped mismatch for '$raw'", obj.boolVal("clamped"), actual.clamped)
            assertEquals("hadDecimals mismatch for '$raw'", obj.boolVal("hadDecimals"), actual.hadDecimals)
            assertEquals("isEmpty mismatch for '$raw'", obj.boolVal("isEmpty"), actual.isEmpty)
            assertEquals("formattedLatin mismatch for '$raw'", obj.strVal("formattedLatin"), actual.formattedLatin)
            assertEquals("formattedFa mismatch for '$raw'", obj.strVal("formattedFa"), actual.formattedFa)
            assertEquals("words mismatch for '$raw'", obj.strVal("words"), ExactMath.numToFaWord(actual.amount, true))
        }
    }

    @Test
    fun parityJalaliCalendarCasesPass() {
        val root = loadGoldenRoot()
        val calCases = root["jalCalCases"]!!.jsonArray
        assertEquals(16, calCases.size)
        for (el in calCases) {
            val obj = el.jsonObject
            val jy = obj.intVal("jy")
            val jc = JalaliCalendar.jalCal(jy, false)
            assertEquals("leap for $jy", obj.intVal("leap"), jc.leap)
            assertEquals("gy for $jy", obj.intVal("gy"), jc.gy)
            assertEquals("march for $jy", obj.intVal("march"), jc.march)
            assertEquals("isLeap for $jy", obj.boolVal("isLeap"), JalaliCalendar.isLeapJalaaliYear(jy))
            assertEquals("esfand30 for $jy", obj.strVal("esfand30Greg"), JalaliCalendar.jalaliToGregIso("$jy/12/30"))
            assertEquals("esfand29 for $jy", obj.strVal("esfand29Greg"), JalaliCalendar.jalaliToGregIso("$jy/12/29"))
        }

        for (el in root["jalDateVectors"]!!.jsonArray) {
            val obj = el.jsonObject
            val input = obj.strVal("input")
            val greg = JalaliCalendar.normalizeToGregIso(input)
            assertEquals("normalizeToGregIso for $input", obj.strVal("greg"), greg)
            assertEquals("gregIsoToJalaliLatin for $input", obj.strVal("jalLatin"), JalaliCalendar.gregIsoToJalaliLatin(greg))
        }

        for (el in root["diffDaysCases"]!!.jsonArray) {
            val obj = el.jsonObject
            assertEquals(
                obj.intVal("diff"),
                JalaliCalendar.diffDaysGregIso(obj.strVal("a"), obj.strVal("b"))
            )
        }
    }

    @Test
    fun parityEndToEndComputeScenariosPassBitForBit() {
        val root = loadGoldenRoot()
        val scenarios = root["computeScenarios"]!!.jsonArray
        assertEquals(5, scenarios.size)

        for (el in scenarios) {
            val sc = el.jsonObject
            val id = sc.strVal("id")
            val aggJson = sc["aggregate"]!!.jsonObject.toString()
            val norm = StayarEngine.normalizeAndValidateBackupPayload(aggJson)
            assertTrue("Aggregate normalization failed for $id: ${norm.errors}", norm.valid)
            val agg = norm.projects.single()

            val rngObj = sc["range"]!!.jsonObject
            val range = DateRangeFilter(rngObj.strVal("from"), rngObj.strVal("to"))
            val todayIso = sc.strVal("todayIso")

            val actual = StayarEngine.compute(agg, range, todayIso)
            val exp = sc["result"]!!.jsonObject

            assertEquals("$id profitBasis", exp.strVal("profitBasis"), actual.profitBasis)
            assertEquals("$id totalReceipts", exp.longVal("totalReceipts"), actual.totalReceipts)
            assertEquals("$id sharedExpenses", exp.longVal("sharedExpenses"), actual.sharedExpenses)
            assertEquals("$id personalExpTotal", exp.longVal("personalExpTotal"), actual.personalExpTotal)
            assertEquals("$id totalExpensesAll", exp.longVal("totalExpensesAll"), actual.totalExpensesAll)
            assertEquals("$id totalWages", exp.longVal("totalWages"), actual.totalWages)
            assertEquals("$id unpaidWages", exp.longVal("unpaidWages"), actual.unpaidWages)
            assertEquals("$id totalCashPayouts", exp.longVal("totalCashPayouts"), actual.totalCashPayouts)
            assertEquals("$id staffAssistance", exp.longVal("staffAssistance"), actual.staffAssistance)
            assertEquals("$id masterBonus", exp.longVal("masterBonus"), actual.masterBonus)
            assertEquals("$id masterPenalty", exp.longVal("masterPenalty"), actual.masterPenalty)
            assertEquals("$id profit", exp.longVal("profit"), actual.profit)
            assertEquals("$id unallocated", exp.longVal("unallocated"), actual.unallocated)
            assertEquals("$id totalWorkFinal", exp.strVal("totalWorkFinal"), actual.totalWorkFinal.toDecimalString(6))
            assertEquals("$id todayExpenses", exp.longVal("todayExpenses"), actual.todayExpenses)

            val expErrors = exp["errors"]!!.jsonArray.map { it.jsonPrimitive.content }
            assertEquals("$id errors", expErrors, actual.errors)

            val expMasters = exp["masters"]!!.jsonArray
            assertEquals("$id master count", expMasters.size, actual.masters.size)
            for (i in expMasters.indices) {
                val em = expMasters[i].jsonObject
                val am = actual.masters[i]
                assertEquals("$id master[$i].userId", em.strVal("userId"), am.user.id)
                assertEquals("$id master[$i].days", em.strVal("days"), am.days.toDecimalString(6))
                assertEquals("$id master[$i].workFinal", em.strVal("workFinal"), am.workFinal.toDecimalString(6))
                assertEquals("$id master[$i].percent", em.strVal("percent"), am.percent.toDecimalString(4))
                assertEquals("$id master[$i].share", em.longVal("share"), am.share)
                assertEquals("$id master[$i].reimburse", em.longVal("reimburse"), am.reimburse)
                assertEquals("$id master[$i].sharedPersonalExp", em.longVal("sharedPersonalExp"), am.sharedPersonalExp)
                assertEquals("$id master[$i].given", em.longVal("given"), am.given)
                assertEquals("$id master[$i].taken", em.longVal("taken"), am.taken)
                assertEquals("$id master[$i].advance", em.longVal("advance"), am.advance)
                assertEquals("$id master[$i].bonus", em.longVal("bonus"), am.bonus)
                assertEquals("$id master[$i].penalty", em.longVal("penalty"), am.penalty)
                assertEquals("$id master[$i].settle", em.longVal("settle"), am.settle)
                assertEquals("$id master[$i].finalBalance", em.longVal("finalBalance"), am.finalBalance)
            }

            val expStaff = exp["staff"]!!.jsonArray
            assertEquals("$id staff count", expStaff.size, actual.staff.size)
            for (i in expStaff.indices) {
                val es = expStaff[i].jsonObject
                val ast = actual.staff[i]
                assertEquals("$id staff[$i].userId", es.strVal("userId"), ast.user.id)
                assertEquals("$id staff[$i].days", es.strVal("days"), ast.days.toDecimalString(6))
                assertEquals("$id staff[$i].overtimeHours", es.strVal("overtimeHours"), ast.overtimeHours.toDecimalString(4))
                assertEquals("$id staff[$i].baseWage", es.longVal("baseWage"), ast.baseWage)
                assertEquals("$id staff[$i].bonus", es.longVal("bonus"), ast.bonus)
                assertEquals("$id staff[$i].penalty", es.longVal("penalty"), ast.penalty)
                assertEquals("$id staff[$i].entitled", es.longVal("entitled"), ast.entitled)
                assertEquals("$id staff[$i].paid", es.longVal("paid"), ast.paid)
                assertEquals("$id staff[$i].assistance", es.longVal("assistance"), ast.assistance)
                assertEquals("$id staff[$i].totalPaid", es.longVal("totalPaid"), ast.totalPaid)
                assertEquals("$id staff[$i].debt", es.longVal("debt"), ast.debt)
            }

            val expNeg = exp["negativeMasterIds"]!!.jsonArray.map { it.jsonPrimitive.content }
            assertEquals("$id negativeMasterIds", expNeg, actual.negativeMasters.map { it.user.id })
        }
    }

    @Test
    fun paritySanityCheckAndLegacyMigrationPass() {
        val root = loadGoldenRoot()

        // SanityCheck on computeScenarios[0].aggregate
        val sampleAggJson = root["computeScenarios"]!!.jsonArray[0].jsonObject["aggregate"]!!.jsonObject.toString()
        val sampleAgg = StayarEngine.normalizeAndValidateBackupPayload(sampleAggJson).projects.single()
        val actualSanity = StayarEngine.sanityCheck(sampleAgg)
        val expSanity = root["sanityCheckSampleBase"]!!.jsonObject
        assertEquals(expSanity.intVal("totalChecks"), actualSanity.totalChecks)
        assertEquals(expSanity.intVal("warnCount"), actualSanity.warnCount)
        assertEquals(expSanity.intVal("errorCount"), actualSanity.errorCount)
        val expRules = expSanity["rules"]!!.jsonArray
        for (i in expRules.indices) {
            val er = expRules[i].jsonObject
            val ar = actualSanity.rules[i]
            assertEquals(er.intVal("number"), ar.number)
            assertEquals(er.strVal("id"), ar.id)
            assertEquals(er.strVal("severity"), ar.severity)
            assertEquals(er.strVal("message"), ar.message)
        }

        // Legacy v1 Migration
        val migObj = root["legacyMigrationCase"]!!.jsonObject
        val migActual = StayarEngine.normalizeAndValidateBackupPayload(migObj["input"]!!.jsonObject.toString())
        assertEquals(migObj.boolVal("valid"), migActual.valid)
        val projActual = migActual.projects.single()
        val expProj = migObj["project"]!!.jsonObject
        assertEquals(expProj.strVal("id"), projActual.project.id)
        assertEquals(expProj.strVal("name"), projActual.project.name)
        assertEquals(expProj.boolVal("isSandbox"), projActual.project.isSandbox)
        assertEquals(expProj.strVal("overtimeFactor"), projActual.project.overtimeFactor)
        assertEquals(expProj.strVal("absentPenalty"), projActual.project.absentPenalty)

        val expAtt = migObj["attendance"]!!.jsonArray
        assertEquals(expAtt.size, projActual.attendance.size)
        for (i in expAtt.indices) {
            val ea = expAtt[i].jsonObject
            val aa = projActual.attendance[i]
            assertEquals(ea.strVal("date"), aa.date)
            assertEquals(ea.strVal("kind"), aa.kind)
            assertEquals(ea.intVal("halfHours"), aa.halfHours)
        }

        val expExp = migObj["expenses"]!!.jsonArray
        assertEquals(expExp.size, projActual.expenses.size)
        assertEquals(expExp[0].jsonObject.longVal("amount"), projActual.expenses[0].amount)
        assertEquals(expExp[0].jsonObject.strVal("date"), projActual.expenses[0].date)
    }
}
