package example

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private data class Case(
    val suite: String,
    val type: DiningType,
    val date: LocalDate,
    val budget: Long,
    val expected: PaymentResult
)

private fun loadCases(): List<Case> {
    val lines = File(checkNotNull(System.getProperty("payment.cases")) {
        "Run ./gradlew test to generate Lean expectations"
    }).readLines()
    lines.first() shouldBe "suite,price,type,date,budget,rate,tax,coupon,total,remaining"
    lines.size shouldBe 4052
    return lines.drop(1).map { line ->
        val c = line.split(',')
        require(c.size == 10) { line }
        Case(c[0], DiningType.valueOf(c[2]), LocalDate.parse(c[3], DateTimeFormatter.BASIC_ISO_DATE),
            c[4].toLong(), PaymentResult(c[1].toLong(), c[5].toInt(), c[6].toLong(),
                c[7].toLong(), c[8].toLong(), c[9].toLong()))
    }
}

class PaymentComparisonTest : StringSpec({
    val service = PaymentService()
    val cases by lazy { loadCases() }

    "税率の境界日・端数・割引上限・補助残高の1050通りがLeanと一致する" {
        val matrix = cases.filter { it.suite == "matrix" }
        matrix.size shouldBe 1050
        matrix.distinctBy { listOf(it.expected.price, it.date, it.type, it.budget) }.size shouldBe 1050
        for (row in matrix) {
            withClue(row) {
                service.calculate(row.expected.price, row.type, row.date, row.budget) shouldBe row.expected
            }
        }
    }

    "1日100件の会計と予算消化後の1件がLeanと一致する" {
        val sequence = cases.filter { it.suite == "sequence" }
        sequence.size shouldBe 3001
        var balance = 315_000L
        sequence.forEachIndexed { i, row ->
            withClue("transaction=${i + 1} $row") {
                balance shouldBe row.budget
                row.date shouldBe LocalDate.of(2027, 4, 1).plusDays(i / 100L)
                val actual = service.calculate(1500L, DiningType.DINE_IN, row.date, balance)
                actual shouldBe row.expected
                balance = actual.remainingBudget
                if (i == 2999) balance shouldBe 0L
                if (i == 3000) actual.coupon shouldBe 0L
            }
        }
    }
})
