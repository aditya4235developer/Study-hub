package com.focusshield.studyhub

import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

class CalculatorEngine(private val source: String) {
    private var position = 0

    fun evaluate(): Double {
        require(source.isNotBlank()) { "Empty expression" }
        val result = expression()
        spaces()
        require(position == source.length) { "Invalid expression" }
        require(result.isFinite()) { "Invalid result" }
        return result
    }

    private fun expression(): Double {
        var result = term()
        while (true) {
            spaces()
            result = when {
                take('+') -> result + term()
                take('-') -> result - term()
                else -> return result
            }
        }
    }

    private fun term(): Double {
        var result = signedPower()
        while (true) {
            spaces()
            result = when {
                take('*') -> result * signedPower()
                take('/') -> {
                    val divisor = signedPower()
                    require(divisor != 0.0) { "Division by zero" }
                    result / divisor
                }
                startsPrimary() -> result * signedPower()
                else -> return result
            }
        }
    }

    private fun signedPower(): Double {
        spaces()
        if (take('+')) return signedPower()
        if (take('-')) return -signedPower()
        return power()
    }

    private fun power(): Double {
        val base = postfix()
        spaces()
        return if (take('^')) base.pow(signedPower()) else base
    }

    private fun postfix(): Double {
        var result = primary()
        while (true) {
            spaces()
            result = when {
                take('%') -> result / 100.0
                take('!') -> factorial(result)
                else -> return result
            }
        }
    }

    private fun primary(): Double {
        spaces()
        if (take('(')) {
            val value = expression()
            spaces()
            require(take(')')) { "Missing closing parenthesis" }
            return value
        }
        if (position >= source.length) error("Expected a number")
        if (source[position] == 'π' || source[position] == 'p' || source[position] == 'P') {
            if (source[position] == 'π') {
                position++
                return Math.PI
            }
        }
        if (source[position].isLetter()) {
            val start = position
            while (position < source.length && source[position].isLetter()) position++
            val name = source.substring(start, position).lowercase()
            if (name == "pi") return Math.PI
            spaces()
            require(take('(')) { "Use $name(expression)" }
            val argument = expression()
            spaces()
            require(take(')')) { "Missing closing parenthesis" }
            return when (name) {
                "sqrt" -> sqrt(argument).also { require(!it.isNaN()) { "Invalid square root" } }
                "sin" -> sin(Math.toRadians(argument))
                "cos" -> cos(Math.toRadians(argument))
                "tan" -> tan(Math.toRadians(argument))
                "log" -> (ln(argument) / ln(10.0)).also { require(it.isFinite()) { "Invalid logarithm" } }
                "ln" -> ln(argument).also { require(it.isFinite()) { "Invalid logarithm" } }
                else -> error("Unknown function")
            }
        }
        return number()
    }

    private fun number(): Double {
        spaces()
        val start = position
        var hasDigit = false
        while (position < source.length && source[position].isDigit()) {
            position++
            hasDigit = true
        }
        if (position < source.length && source[position] == '.') {
            position++
            while (position < source.length && source[position].isDigit()) {
                position++
                hasDigit = true
            }
        }
        require(hasDigit) { "Expected a number" }
        return source.substring(start, position).toDouble()
    }

    private fun factorial(value: Double): Double {
        require(value >= 0 && value <= 170 && value % 1.0 == 0.0) { "Factorial needs an integer from 0 to 170" }
        var result = 1.0
        for (factor in 2..value.toInt()) result *= factor
        return result
    }

    private fun startsPrimary(): Boolean {
        spaces()
        return position < source.length &&
            (source[position].isDigit() || source[position] == '.' || source[position] == '(' ||
                source[position] == 'π' || source[position].isLetter())
    }

    private fun take(char: Char): Boolean {
        if (position < source.length && source[position] == char) {
            position++
            return true
        }
        return false
    }

    private fun spaces() {
        while (position < source.length && source[position].isWhitespace()) position++
    }
}
