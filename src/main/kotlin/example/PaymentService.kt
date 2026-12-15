package example

import jakarta.enterprise.context.ApplicationScoped
import java.time.LocalDate

enum class DiningType { DINE_IN, TAKEOUT }

data class PaymentResult(
    val price: Long,
    val taxRate: Int,
    val tax: Long,
    val coupon: Long,
    val total: Long,
    val remainingBudget: Long
)

@ApplicationScoped
open class PaymentService {
    companion object {
        val START = LocalDate.of(2027, 4, 1)
        val END_EXCLUSIVE = LocalDate.of(2029, 4, 1)
        const val COUPON_LIMIT = 105L
        const val STORE_BUDGET = 315_000L
    }

    fun isReductionPeriod(date: LocalDate) = date >= START && date < END_EXCLUSIVE

    fun taxRate(type: DiningType, date: LocalDate) = when (type) {
        DiningType.DINE_IN -> 10
        DiningType.TAKEOUT -> if (isReductionPeriod(date)) 1 else 8
    }

    open fun calculate(price: Long, type: DiningType, date: LocalDate, budget: Long): PaymentResult {
        require(price in 0L..100_000_000L)
        require(budget in 0L..STORE_BUDGET)
        val rate = taxRate(type, date)
        val tax = price * rate / 100
        val subtotal = price + tax
        val coupon = if (type == DiningType.DINE_IN && isReductionPeriod(date)) {
            minOf(subtotal * 7 / 100, COUPON_LIMIT, budget)
        } else 0L
        return PaymentResult(price, rate, tax, coupon, subtotal - coupon, budget - coupon)
    }
}
