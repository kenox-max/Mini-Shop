package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.core.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMono
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.roundToLong

object ShopCalculatorEngine {
    private val MC = MathContext(16, RoundingMode.HALF_UP)

    fun evaluate(expression: String): BigDecimal? {
        val clean = expression
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace(" ", "")
        if (clean.isBlank()) return BigDecimal.ZERO

        return runCatching {
            val tokens = tokenize(clean)
            if (tokens.isEmpty()) return null
            val rpn = toRpn(tokens)
            evalRpn(rpn).stripTrailingZeros()
        }.getOrNull()
    }

    fun formatResult(value: BigDecimal?): String {
        if (value == null) return "Error"
        val normalized = if (value.compareTo(BigDecimal.ZERO) == 0) BigDecimal.ZERO else value.stripTrailingZeros()
        val str = normalized.toPlainString()
        return if (str.length > 16) normalized.round(MathContext(10, RoundingMode.HALF_UP)).toPlainString() else str
    }

    private fun tokenize(expr: String): List<String> {
        val out = mutableListOf<String>()
        val num = StringBuilder()
        var i = 0
        while (i < expr.length) {
            val c = expr[i]
            val isUnaryMinus = c == '-' && (out.isEmpty() || out.last() in listOf("+", "-", "*", "/")) && num.isEmpty()
            if (c.isDigit() || c == '.' || isUnaryMinus) {
                num.append(c)
            } else if (c in charArrayOf('+', '-', '*', '/', '%')) {
                if (num.isNotEmpty()) {
                    out += num.toString()
                    num.clear()
                }
                if (c == '%') {
                    if (out.isNotEmpty()) {
                        val prev = out.removeAt(out.lastIndex).toBigDecimal()
                        val pct = prev.divide(BigDecimal(100), MC)
                        if (out.size >= 2 && out.last() in listOf("+", "-")) {
                            val base = runCatching { BigDecimal(out[out.lastIndex - 1]) }.getOrNull()
                            if (base != null) {
                                out += base.multiply(pct, MC).toPlainString()
                            } else {
                                out += pct.toPlainString()
                            }
                        } else {
                            out += pct.toPlainString()
                        }
                    }
                } else {
                    if (out.isNotEmpty() && out.last() in listOf("+", "-", "*", "/")) {
                        out.removeAt(out.lastIndex)
                    }
                    out += c.toString()
                }
            }
            i++
        }
        if (num.isNotEmpty()) out += num.toString()
        while (out.isNotEmpty() && out.last() in listOf("+", "-", "*", "/")) {
            out.removeAt(out.lastIndex)
        }
        return out
    }

    private fun precedence(op: String): Int = when (op) {
        "+", "-" -> 1
        "*", "/" -> 2
        else -> 0
    }

    private fun toRpn(tokens: List<String>): List<String> {
        val output = mutableListOf<String>()
        val ops = ArrayDeque<String>()
        for (t in tokens) {
            if (t in listOf("+", "-", "*", "/")) {
                while (ops.isNotEmpty() && precedence(ops.last()) >= precedence(t)) {
                    output += ops.removeLast()
                }
                ops.addLast(t)
            } else {
                output += t
            }
        }
        while (ops.isNotEmpty()) output += ops.removeLast()
        return output
    }

    private fun evalRpn(rpn: List<String>): BigDecimal {
        val stack = ArrayDeque<BigDecimal>()
        for (t in rpn) {
            when (t) {
                "+" -> {
                    val b = stack.removeLast(); val a = stack.removeLast()
                    stack.addLast(a.add(b, MC))
                }
                "-" -> {
                    val b = stack.removeLast(); val a = stack.removeLast()
                    stack.addLast(a.subtract(b, MC))
                }
                "*" -> {
                    val b = stack.removeLast(); val a = stack.removeLast()
                    stack.addLast(a.multiply(b, MC))
                }
                "/" -> {
                    val b = stack.removeLast(); val a = stack.removeLast()
                    if (b.compareTo(BigDecimal.ZERO) == 0) throw ArithmeticException("Divide by zero")
                    stack.addLast(a.divide(b, 8, RoundingMode.HALF_UP))
                }
                else -> stack.addLast(BigDecimal(t))
            }
        }
        return stack.single()
    }
}

@Composable
fun CalculatorDialog(
    currency: String = "ETB",
    onApplyAmountCents: ((Long) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    var expression by remember { mutableStateOf("") }
    var evaluatedDisplay by remember { mutableStateOf("0") }
    var lastNumericValue by remember { mutableStateOf<BigDecimal?>(BigDecimal.ZERO) }

    fun recompute(expr: String) {
        if (expr.isBlank()) {
            evaluatedDisplay = "0"
            lastNumericValue = BigDecimal.ZERO
            return
        }
        val res = ShopCalculatorEngine.evaluate(expr)
        lastNumericValue = res
        evaluatedDisplay = ShopCalculatorEngine.formatResult(res)
    }

    fun appendToken(token: String) {
        val operators = setOf("+", "−", "×", "÷")
        if (token in operators) {
            if (expression.isEmpty()) {
                if (evaluatedDisplay != "0" && evaluatedDisplay != "Error") {
                    expression = evaluatedDisplay + token
                }
                return
            }
            val lastChar = expression.last().toString()
            expression = if (lastChar in operators) {
                expression.dropLast(1) + token
            } else {
                expression + token
            }
        } else if (token == ".") {
            val lastSegment = expression.split('+', '−', '×', '÷').lastOrNull().orEmpty()
            if (!lastSegment.contains('.')) {
                expression += if (lastSegment.isEmpty()) "0." else "."
            }
        } else {
            expression += token
        }
        recompute(expression)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Calculate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(strings.calculatorTitle, style = MaterialTheme.typography.titleLarge)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("calc_close_button")) {
                        Icon(Icons.Default.Close, contentDescription = strings.close)
                    }
                }

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = expression.ifBlank { " " },
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                            modifier = Modifier.fillMaxWidth().testTag("calc_expression_text")
                        )
                        Text(
                            text = evaluatedDisplay,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                            modifier = Modifier.fillMaxWidth().testTag("calc_result_text")
                        )
                    }
                }

                val rows = listOf(
                    listOf("C", "⌫", "%", "÷"),
                    listOf("7", "8", "9", "×"),
                    listOf("4", "5", "6", "−"),
                    listOf("1", "2", "3", "+"),
                    listOf("00", "0", ".", "=")
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            row.forEach { key ->
                                val isOperator = key in listOf("÷", "×", "−", "+", "%")
                                val isEquals = key == "="
                                val isClear = key == "C"
                                val modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("calc_key_$key")

                                when {
                                    isEquals -> {
                                        Button(
                                            onClick = {
                                                val res = ShopCalculatorEngine.evaluate(expression)
                                                lastNumericValue = res
                                                val formatted = ShopCalculatorEngine.formatResult(res)
                                                evaluatedDisplay = formatted
                                                if (res != null) expression = formatted
                                            },
                                            modifier = modifier
                                        ) {
                                            Text("=", style = MaterialTheme.typography.titleLarge)
                                        }
                                    }
                                    isClear -> {
                                        OutlinedButton(
                                            onClick = {
                                                expression = ""
                                                evaluatedDisplay = "0"
                                                lastNumericValue = BigDecimal.ZERO
                                            },
                                            modifier = modifier
                                        ) {
                                            Text(
                                                "C",
                                                color = MaterialTheme.colorScheme.error,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    key == "⌫" -> {
                                        FilledTonalButton(
                                            onClick = {
                                                if (expression.isNotEmpty()) {
                                                    expression = expression.dropLast(1)
                                                    recompute(expression)
                                                }
                                            },
                                            modifier = modifier
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.Backspace,
                                                contentDescription = strings.backspaceDesc,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    isOperator -> {
                                        FilledTonalButton(
                                            onClick = { appendToken(key) },
                                            colors = ButtonDefaults.filledTonalButtonColors(
                                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                            ),
                                            modifier = modifier
                                        ) {
                                            Text(key, style = MaterialTheme.typography.titleLarge)
                                        }
                                    }
                                    else -> {
                                        FilledTonalButton(
                                            onClick = { appendToken(key) },
                                            colors = ButtonDefaults.filledTonalButtonColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                contentColor = MaterialTheme.colorScheme.onSurface
                                            ),
                                            modifier = modifier
                                        ) {
                                            Text(
                                                key,
                                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (onApplyAmountCents != null) {
                    val cents = ((lastNumericValue?.toDouble() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
                    Button(
                        onClick = {
                            onApplyAmountCents(cents)
                            onDismiss()
                        },
                        enabled = lastNumericValue != null && cents > 0L,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("calc_apply_button")
                    ) {
                        Text("${strings.apply}: $evaluatedDisplay $currency")
                    }
                } else {
                    Spacer(Modifier.height(2.dp))
                }
            }
        }
    }
}
