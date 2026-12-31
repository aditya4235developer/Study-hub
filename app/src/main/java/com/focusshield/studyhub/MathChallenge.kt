package com.focusshield.studyhub

import kotlin.random.Random

data class MathProblem(val prompt: String, val answer: Double)

object MathChallenge {
    fun generate(level: String, count: Int = 10, random: Random = Random.Default): List<MathProblem> =
        List(count) {
            when (level) {
                "pre_algebra" -> {
                    val x = random.nextInt(2, 13)
                    val multiplier = random.nextInt(2, 6)
                    val offset = random.nextInt(2, 15)
                    MathProblem("$multiplier x + $offset = ${multiplier * x + offset}. Find x.", x.toDouble())
                }
                "algebra_equations" -> {
                    val first = random.nextInt(-8, 9)
                    val second = random.nextInt(-8, 9)
                    val sum = first + second
                    val product = first * second
                    if (random.nextBoolean()) {
                        MathProblem("For roots of x² ${signed(-sum)}x + ($product) = 0, find their sum.", sum.toDouble())
                    } else {
                        MathProblem("For roots of x² ${signed(-sum)}x + ($product) = 0, find their product.", product.toDouble())
                    }
                }
                "higher_math" -> {
                    if (random.nextBoolean()) {
                        val a = random.nextInt(1, 8)
                        val b = random.nextInt(-8, 9)
                        val c = random.nextInt(-5, 6)
                        MathProblem("For f(x) = ${a}x² ${signed(b)}x, find f'($c).", (2 * a * c + b).toDouble())
                    } else {
                        val a = random.nextInt(-8, 9)
                        val b = random.nextInt(-8, 9)
                        val c = random.nextInt(-8, 9)
                        val d = random.nextInt(-8, 9)
                        MathProblem("Find det [[${a}, ${b}], [${c}, ${d}]].", (a * d - b * c).toDouble())
                    }
                }
                "jee_math" -> {
                    if (random.nextBoolean()) {
                        val a = random.nextInt(1, 7)
                        val b = random.nextInt(1, 8)
                        MathProblem("Evaluate ∫₀^$b ${a}x² dx.", (a * b * b * b / 3.0))
                    } else {
                        val ax = random.nextInt(-7, 8)
                        val ay = random.nextInt(-7, 8)
                        val bx = random.nextInt(-7, 8)
                        val by = random.nextInt(-7, 8)
                        MathProblem("Find the dot product of ($ax, $ay) and ($bx, $by).", (ax * bx + ay * by).toDouble())
                    }
                }
                else -> {
                    val a = random.nextInt(10, 40)
                    val b = random.nextInt(2, 15)
                    val c = random.nextInt(1, 60)
                    MathProblem("$a × $b − $c = ?", (a * b - c).toDouble())
                }
            }
        }

    fun isCorrect(input: String, answer: Double): Boolean {
        val parsed = input.trim().toDoubleOrNull() ?: return false
        return kotlin.math.abs(parsed - answer) < 0.000001
    }

    private fun signed(value: Int): String = if (value < 0) "− ${-value}" else "+ $value"
}
