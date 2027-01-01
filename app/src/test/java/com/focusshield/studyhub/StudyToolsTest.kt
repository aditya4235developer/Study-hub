package com.focusshield.studyhub

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class StudyToolsTest {
    @Test
    fun defaultStudyContentUrlTargetsThisRepository() {
        assertEquals(
            "https://raw.githubusercontent.com/aditya4235developer/Study-hub/main/study_content.json",
            ContentStore.DEFAULT_RAW_URL
        )
    }

    @Test
    fun calculatorEvaluatesScientificExpressions() {
        assertEquals(14.0, CalculatorEngine("2 + 3 * 4").evaluate(), 0.000001)
        assertEquals(512.0, CalculatorEngine("(2 + 2)^3 * 8").evaluate(), 0.000001)
        assertEquals(1.0, CalculatorEngine("sin(90)").evaluate(), 0.000001)
        assertEquals(3.0, CalculatorEngine("sqrt(81) + log(100) - 8").evaluate(), 0.000001)
        assertEquals(2.0, CalculatorEngine("200*1%").evaluate(), 0.000001)
        assertEquals(2.0, CalculatorEngine("sqrt(π^2-π^2+4)").evaluate(), 0.000001)
        assertEquals(-4.0, CalculatorEngine("-2^2").evaluate(), 0.000001)
        assertEquals(1.0, CalculatorEngine("ln(2.718281828459045)").evaluate(), 0.000001)
    }

    @Test
    fun calculatorRejectsInvalidAndNonFiniteExpressions() {
        assertFalse(runCatching { CalculatorEngine("2 / 0").evaluate() }.isSuccess)
        assertFalse(runCatching { CalculatorEngine("sqrt(-1)").evaluate() }.isSuccess)
        assertFalse(runCatching { CalculatorEngine("2 + (3").evaluate() }.isSuccess)
    }

    @Test
    fun generatedUnlockContainsTenAnswerableProblemsAtEveryLevel() {
        val levels = listOf("basic_arithmetic", "pre_algebra", "algebra_equations", "higher_math", "jee_math")
        levels.forEachIndexed { index, level ->
            val problems = MathChallenge.generate(level, random = Random(index))
            assertEquals(10, problems.size)
            problems.forEach { problem ->
                assertTrue(MathChallenge.isCorrect(problem.answer.toString(), problem.answer))
                assertFalse(MathChallenge.isCorrect((problem.answer + 0.5).toString(), problem.answer))
            }
        }
    }
}
