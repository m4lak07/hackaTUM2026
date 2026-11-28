package com.clandestiny.decoy

import org.junit.Assert.assertEquals
import org.junit.Test

class CalculatorEngineTest {
    private fun run(vararg keys: String) = CalculatorEngine().apply { keys.forEach(::press) }.display

    @Test fun adds() = assertEquals("5", run("2", "+", "3", "="))
    @Test fun chainsLeftToRight() = assertEquals("20", run("2", "+", "3", "×", "4", "="))
    @Test fun divides() = assertEquals("0.333333333333", run("1", "÷", "3", "="))
    @Test fun decimals() = assertEquals("0.3", run("0", ".", "1", "+", "0", ".", "2", "="))
    @Test fun divideByZeroShowsError() = assertEquals("Error", run("5", "÷", "0", "="))
    @Test fun recoversAfterError() = assertEquals("7", run("5", "÷", "0", "=", "7"))
    @Test fun backspace() = assertEquals("12", run("1", "2", "3", "⌫"))
    @Test fun negate() = assertEquals("-8", run("8", "±"))
    @Test fun percent() = assertEquals("0.5", run("5", "0", "%"))
    @Test fun clear() = assertEquals("0", run("9", "+", "1", "C"))
}

class CalculatorPinCandidateTest {
    private fun engine(vararg keys: String) = CalculatorEngine().apply { keys.forEach(::press) }

    @Test fun typedDigitsAreACandidate() = assertEquals("2468", engine("2", "4", "6", "8").pinCandidate(4, 8))
    @Test fun tooShortIsNot() = assertEquals(null, engine("2", "4").pinCandidate(4, 8))
    @Test fun pendingOperationIsNot() = assertEquals(null, engine("1", "+", "2", "4", "6", "8").pinCandidate(4, 8))
    @Test fun resultIsNot() = assertEquals(null, engine("1", "2", "3", "4", "=").pinCandidate(4, 8))
    @Test fun decimalIsNot() = assertEquals(null, engine("2", "4", ".", "6", "8").pinCandidate(4, 8))
}
