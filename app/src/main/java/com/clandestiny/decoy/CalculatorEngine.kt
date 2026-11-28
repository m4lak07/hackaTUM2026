package com.clandestiny.decoy

import java.math.BigDecimal
import java.math.MathContext

/** A plain left-to-right pocket calculator. Pure Kotlin so it can be unit-tested. */
class CalculatorEngine {
    var display: String = "0"
        private set

    private var stored: BigDecimal? = null
    private var op: Char? = null
    private var fresh = false
    private var error = false

    /**
     * The number currently typed, if pressing "=" now could be a PIN entry:
     * only digits, no pending operation, PIN length. Otherwise null.
     */
    fun pinCandidate(minLength: Int, maxLength: Int): String? =
        display.takeIf { op == null && !fresh && !error && it.length in minLength..maxLength && it.all(Char::isDigit) }

    fun press(key: String) {
        if (error && key != "C") clear()
        when (key) {
            in DIGITS -> digit(key)
            "." -> dot()
            "C" -> clear()
            "⌫" -> backspace()
            "±" -> if (display != "0") display = if (display.startsWith("-")) display.drop(1) else "-$display"
            "%" -> setValue(current().divide(BigDecimal(100), MC))
            "+", "−", "×", "÷" -> operator(key[0])
            "=" -> equals()
        }
    }

    private fun digit(d: String) {
        if (fresh || display == "0") {
            display = d
            fresh = false
        } else if (display.count { it.isDigit() } < MAX_DIGITS) {
            display += d
        }
    }

    private fun dot() {
        if (fresh) {
            display = "0."
            fresh = false
        } else if ('.' !in display) {
            display += "."
        }
    }

    private fun backspace() {
        if (fresh) return
        display = display.dropLast(1).let { if (it.isEmpty() || it == "-") "0" else it }
    }

    private fun operator(next: Char) {
        if (op != null && !fresh) compute() ?: return
        stored = current()
        op = next
        fresh = true
    }

    private fun equals() {
        if (op == null) {
            // Nothing to compute; the next digit starts a new number, as on a real calculator.
            fresh = true
            return
        }
        compute() ?: return
        op = null
        stored = null
        fresh = true
    }

    private fun compute(): Unit? {
        val a = stored ?: return Unit
        val b = current()
        val result = when (op) {
            '+' -> a.add(b, MC)
            '−' -> a.subtract(b, MC)
            '×' -> a.multiply(b, MC)
            '÷' -> if (b.signum() == 0) null else a.divide(b, MC)
            else -> b
        }
        if (result == null) {
            display = "Error"
            error = true
            return null
        }
        setValue(result)
        return Unit
    }

    private fun setValue(v: BigDecimal) {
        display = format(v)
        fresh = true
    }

    private fun current(): BigDecimal = display.toBigDecimalOrNull() ?: BigDecimal.ZERO

    fun clear() {
        display = "0"
        stored = null
        op = null
        fresh = false
        error = false
    }

    private companion object {
        val DIGITS = (0..9).map { it.toString() }.toSet()
        val MC: MathContext = MathContext(12)
        const val MAX_DIGITS = 12

        fun format(v: BigDecimal): String {
            val s = v.round(MC).stripTrailingZeros()
            return if (s.abs() >= BigDecimal("1e12")) s.toString() else s.toPlainString()
        }
    }
}
