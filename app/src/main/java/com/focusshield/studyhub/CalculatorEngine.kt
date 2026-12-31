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
        val value = expression()
        skipSpaces()
        require(position == source.length) { "Unexpected input" }
        require(value.isFinite()) { "Result is not finite" }
        return value
    }

    private fun expression(): Double {
        var value = term()
        while (true) {
            skipSpaces()
            value = when {
                take('+') -> value + term()
                take('-') -> value - term()
                else -> return value
            }
        }
    }

    private fun term(): Double {
        var value = power()
        while (true) {
            skipSpaces()
            value = when {
                take('*') -> value * power()
                take('/') -> value / power().also { require(it != 0.0) { "Cannot divide by zero" } }
                else -> return value
            }
        }
    }

    private fun power(): Double {
        val base = unary()
        skipSpaces()
        return if (take('^')) base.pow(power()) else base
    }

    private fun unary(): Double {
        skipSpaces()
        return when {
            take('+') -> unary()
            take('-') -> -unary()
            else -> primary()
        }
    }

    private fun primary(): Double {
        skipSpaces()
        if (take('(')) {
            val value = expression()
            skipSpaces()
            require(take(')')) { "Missing closing parenthesis" }
            return value
        }
        if (position < source.length && source[position].isLetter()) {
            val start = position
            while (position < source.length && source[position].isLetter()) position++
            val function = source.substring(start, position).lowercase()
            skipSpaces()
            val argument = if (take('(')) {
                val result = expression()
                skipSpaces()
                require(take(')')) { "Missing closing parenthesis" }
                result
            } else number()
            return when (function) {
                "sin" -> sin(Math.toRadians(argument))
                "cos" -> cos(Math.toRadians(argument))
                "tan" -> tan(Math.toRadians(argument))
                "log" -> ln(argument) / ln(10.0)
                "sqrt" -> sqrt(argument).also { require(!it.isNaN()) { "Invalid square root" } }
                else -> error("Unknown function: $function")
            }
        }
        return number()
    }

    private fun number(): Double {
        skipSpaces()
        val start = position
        while (position < source.length && (source[position].isDigit() || source[position] == '.')) position++
        require(position > start) { "Enter a number or expression" }
        return source.substring(start, position).toDoubleOrNull() ?: error("Invalid number")
    }

    private fun take(char: Char): Boolean {
        if (position < source.length && source[position] == char) {
            position++
            return true
        }
        return false
    }

    private fun skipSpaces() {
        while (position < source.length && source[position].isWhitespace()) position++
    }

}
