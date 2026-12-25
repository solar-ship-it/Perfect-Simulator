package com.example.domain.calculators

enum class LogicCellValue(val symbol: String) {
    ZERO("0"),
    ONE("1"),
    DONT_CARE("X");

    fun next(): LogicCellValue = when (this) {
        ZERO -> ONE
        ONE -> DONT_CARE
        DONT_CARE -> ZERO
    }
}

enum class LogicSimplificationForm(val label: String) {
    SOP("SOP (Sum of Products)"),
    POS("POS (Product of Sums)")
}

data class ImplicantGroup(
    val term: String,
    val pattern: String,
    val coveredMinterms: Set<Int>
)

data class LogicPreset(
    val id: String,
    val label: String,
    val varCount: Int,
    val expression: String,
    val dontCares: Set<Int> = emptySet()
)

data class LogicAnalysisResult(
    val varCount: Int,
    val variables: List<String>,
    val values: List<LogicCellValue>,
    val minterms: List<Int>,
    val maxterms: List<Int>,
    val dontCares: List<Int>,
    val sopExpression: String,
    val posExpression: String,
    val sopGroups: List<ImplicantGroup>,
    val posGroups: List<ImplicantGroup>,
    val sopLiteralCount: Int,
    val posLiteralCount: Int
) {
    val mintermNotation: String
        get() = if (minterms.isEmpty()) "Σm()" else "Σm(${minterms.joinToString(", ")})" +
            if (dontCares.isNotEmpty()) " + d(${dontCares.joinToString(", ")})" else ""

    val maxtermNotation: String
        get() = if (maxterms.isEmpty()) "ΠM()" else "ΠM(${maxterms.joinToString(", ")})" +
            if (dontCares.isNotEmpty()) " · D(${dontCares.joinToString(", ")})" else ""
}

data class LogicExpressionEval(
    val values: List<LogicCellValue>?,
    val error: String?
)

object BooleanLogicEngine {

    val allVars = listOf("A", "B", "C", "D")

    val presets: List<LogicPreset> = listOf(
        LogicPreset(
            id = "mux2",
            label = "Mux 2:1",
            varCount = 3,
            expression = "A'B + AC"
        ),
        LogicPreset(
            id = "majority",
            label = "Majority",
            varCount = 3,
            expression = "AB + BC + AC"
        ),
        LogicPreset(
            id = "carry",
            label = "FA Carry",
            varCount = 3,
            expression = "AB + C(A ^ B)"
        ),
        LogicPreset(
            id = "xor3",
            label = "3-Var XOR",
            varCount = 3,
            expression = "A ^ B ^ C"
        ),
        LogicPreset(
            id = "bcd_seg_a",
            label = "7-Seg 'a'",
            varCount = 4,
            expression = "A + C + BD + B'D'",
            dontCares = setOf(10, 11, 12, 13, 14, 15)
        ),
        LogicPreset(
            id = "hazard_free",
            label = "4-Var Wrap",
            varCount = 4,
            expression = "B'D' + B'C + A'BD"
        )
    )

    fun variablesFor(varCount: Int): List<String> = allVars.take(varCount.coerceIn(2, 4))

    fun rowGrayCodes(varCount: Int): List<Int> = when (varCount.coerceIn(2, 4)) {
        2 -> listOf(0, 1)
        3 -> listOf(0, 1)
        else -> listOf(0, 1, 3, 2)
    }

    fun colGrayCodes(varCount: Int): List<Int> = when (varCount.coerceIn(2, 4)) {
        2 -> listOf(0, 1)
        3 -> listOf(0, 1, 3, 2)
        else -> listOf(0, 1, 3, 2)
    }

    fun rowHeaderLabel(varCount: Int): String = when (varCount.coerceIn(2, 4)) {
        2 -> "A"
        3 -> "A"
        else -> "AB"
    }

    fun colHeaderLabel(varCount: Int): String = when (varCount.coerceIn(2, 4)) {
        2 -> "B"
        3 -> "BC"
        else -> "CD"
    }

    fun grayBitLabel(code: Int, bits: Int): String = code.toString(2).padStart(bits, '0')

    fun mintermAt(varCount: Int, rowGray: Int, colGray: Int): Int {
        val colBits = if (varCount == 2) 1 else 2
        return (rowGray shl colBits) or colGray
    }

    /**
     * Evaluates a Boolean expression over 2..4 variables (A, B, [C, [D]]).
     * Supports: ! ~ ' NOT, & && · * AND (plus implicit juxtaposition like AB / A'B),
     * | || + OR, ^ ⊕ XOR, ( ), constants 0 and 1.
     */
    fun evaluateExpression(
        rawExpression: String,
        varCount: Int,
        existingDontCares: Set<Int> = emptySet()
    ): LogicExpressionEval {
        val n = varCount.coerceIn(2, 4)
        val trimmed = rawExpression.trim()
        if (trimmed.isEmpty()) {
            return LogicExpressionEval(null, "Enter a Boolean expression using A–${allVars[n - 1]}")
        }
        val tokens = tokenize(trimmed, n) ?: return LogicExpressionEval(
            null,
            "Invalid character or variable (use A–${allVars[n - 1]}, +, ·, ', ^, !, (, ), 0, 1)"
        )
        if (tokens.isEmpty()) {
            return LogicExpressionEval(null, "Expression is empty")
        }

        val size = 1 shl n
        val results = MutableList(size) { LogicCellValue.ZERO }
        for (m in 0 until size) {
            if (m in existingDontCares) {
                results[m] = LogicCellValue.DONT_CARE
                continue
            }
            val parser = BoolParser(tokens, m, n)
            val evaluated = runCatching { parser.parseFull() }.getOrElse { ex ->
                return LogicExpressionEval(null, ex.message ?: "Syntax error in expression")
            }
            results[m] = if (evaluated) LogicCellValue.ONE else LogicCellValue.ZERO
        }
        return LogicExpressionEval(results, null)
    }

    fun analyze(valuesRaw: List<LogicCellValue>, varCount: Int): LogicAnalysisResult {
        val n = varCount.coerceIn(2, 4)
        val size = 1 shl n
        val values = List(size) { idx -> valuesRaw.getOrElse(idx) { LogicCellValue.ZERO } }
        val vars = variablesFor(n)

        val minterms = mutableListOf<Int>()
        val maxterms = mutableListOf<Int>()
        val dontCares = mutableListOf<Int>()
        values.forEachIndexed { idx, v ->
            when (v) {
                LogicCellValue.ONE -> minterms.add(idx)
                LogicCellValue.ZERO -> maxterms.add(idx)
                LogicCellValue.DONT_CARE -> dontCares.add(idx)
            }
        }

        val sopGroups = simplifyQuineMcCluskey(minterms, dontCares, n, isPos = false)
        val posGroups = simplifyQuineMcCluskey(maxterms, dontCares, n, isPos = true)

        val sopExpr = when {
            minterms.isEmpty() -> "0"
            maxterms.isEmpty() -> "1"
            else -> sopGroups.joinToString(" + ") { it.term }.ifBlank { "1" }
        }
        val posExpr = when {
            maxterms.isEmpty() -> "1"
            minterms.isEmpty() -> "0"
            else -> posGroups.joinToString(" · ") { it.term }.ifBlank { "0" }
        }

        return LogicAnalysisResult(
            varCount = n,
            variables = vars,
            values = values,
            minterms = minterms,
            maxterms = maxterms,
            dontCares = dontCares,
            sopExpression = sopExpr,
            posExpression = posExpr,
            sopGroups = if (minterms.isEmpty() || maxterms.isEmpty()) emptyList() else sopGroups,
            posGroups = if (minterms.isEmpty() || maxterms.isEmpty()) emptyList() else posGroups,
            sopLiteralCount = sopGroups.sumOf { countLiterals(it.pattern) },
            posLiteralCount = posGroups.sumOf { countLiterals(it.pattern) }
        )
    }

    private fun countLiterals(pattern: String): Int = pattern.count { it == '0' || it == '1' }

    private data class Implicant(val pattern: String, val covered: Set<Int>)

    /**
     * Exact Quine-McCluskey prime implicant extraction with minimal exact cover selection.
     * When [isPos] is true, [targets] holds maxterms (0-cells) and formats terms as sum clauses.
     */
    private fun simplifyQuineMcCluskey(
        targets: List<Int>,
        dontCares: List<Int>,
        varCount: Int,
        isPos: Boolean
    ): List<ImplicantGroup> {
        if (targets.isEmpty()) return emptyList()
        val allTerms = (targets + dontCares).distinct().sorted()
        val size = 1 shl varCount
        if (allTerms.size == size) {
            return listOf(
                ImplicantGroup(
                    term = if (isPos) "0" else "1",
                    pattern = "-".repeat(varCount),
                    coveredMinterms = targets.toSet()
                )
            )
        }

        var current = allTerms.map { m ->
            Implicant(pattern = m.toString(2).padStart(varCount, '0'), covered = setOf(m))
        }
        val primeImplicants = mutableListOf<Implicant>()

        while (current.isNotEmpty()) {
            val used = mutableSetOf<String>()
            val nextMap = linkedMapOf<String, MutableSet<Int>>()
            val groups = current.groupBy { imp -> imp.pattern.count { it == '1' } }
            val keys = groups.keys.sorted()

            for (k in keys) {
                val g1 = groups[k].orEmpty()
                val g2 = groups[k + 1].orEmpty()
                for (a in g1) {
                    for (b in g2) {
                        val merged = mergePatterns(a.pattern, b.pattern)
                        if (merged != null) {
                            used.add(a.pattern)
                            used.add(b.pattern)
                            nextMap.getOrPut(merged) { mutableSetOf() }.apply {
                                addAll(a.covered)
                                addAll(b.covered)
                            }
                        }
                    }
                }
            }

            current.forEach { imp ->
                if (imp.pattern !in used) {
                    if (primeImplicants.none { it.pattern == imp.pattern }) {
                        primeImplicants.add(imp)
                    }
                }
            }

            current = nextMap.entries.map { (pat, cov) -> Implicant(pat, cov) }
        }

        val targetSet = targets.toSet()
        // Restrict coverage to required target cells (excluding don't-cares).
        val usefulPIs = primeImplicants.filter { pi -> pi.covered.any { it in targetSet } }
        val selected = mutableListOf<Implicant>()
        val remaining = targetSet.toMutableSet()

        // 1. Essential prime implicants
        var changed = true
        while (changed && remaining.isNotEmpty()) {
            changed = false
            for (m in remaining.toList()) {
                val covering = usefulPIs.filter { pi -> m in pi.covered && pi !in selected }
                if (covering.size == 1) {
                    val ess = covering.first()
                    selected.add(ess)
                    remaining.removeAll(ess.covered)
                    changed = true
                }
            }
        }

        // 2. Exact branch-and-bound / greedy cover for remaining cells (fast for <= 4 vars).
        if (remaining.isNotEmpty()) {
            val candidates = usefulPIs.filter { pi -> pi !in selected && pi.covered.any { it in remaining } }
            val extra = findBestCover(candidates, remaining)
            selected.addAll(extra)
        }

        val vars = variablesFor(varCount)
        return selected
            .sortedWith(compareBy({ countLiterals(it.pattern) }, { it.pattern }))
            .map { pi ->
                ImplicantGroup(
                    term = formatImplicantTerm(pi.pattern, vars, isPos),
                    pattern = pi.pattern,
                    coveredMinterms = pi.covered.intersect(targetSet)
                )
            }
    }

    private fun findBestCover(candidates: List<Implicant>, uncovered: Set<Int>): List<Implicant> {
        if (uncovered.isEmpty()) return emptyList()
        if (candidates.size <= 14) {
            var best: List<Implicant>? = null
            var bestCost = Int.MAX_VALUE
            fun dfs(idx: Int, chosen: MutableList<Implicant>, rem: Set<Int>, cost: Int) {
                if (rem.isEmpty()) {
                    if (chosen.size < (best?.size ?: Int.MAX_VALUE) ||
                        (chosen.size == best?.size && cost < bestCost)
                    ) {
                        best = chosen.toList()
                        bestCost = cost
                    }
                    return
                }
                if (idx >= candidates.size || chosen.size >= (best?.size ?: Int.MAX_VALUE)) return
                val pi = candidates[idx]
                val nextRem = rem - pi.covered
                if (nextRem.size < rem.size) {
                    chosen.add(pi)
                    dfs(idx + 1, chosen, nextRem, cost + countLiterals(pi.pattern))
                    chosen.removeAt(chosen.lastIndex)
                }
                dfs(idx + 1, chosen, rem, cost)
            }
            dfs(0, mutableListOf(), uncovered, 0)
            if (best != null) return best
        }

        // Greedy fallback
        val picked = mutableListOf<Implicant>()
        val rem = uncovered.toMutableSet()
        val pool = candidates.toMutableList()
        while (rem.isNotEmpty() && pool.isNotEmpty()) {
            val best = pool.maxByOrNull { pi -> pi.covered.count { it in rem } * 10 - countLiterals(pi.pattern) }
                ?: break
            if (best.covered.none { it in rem }) break
            picked.add(best)
            rem.removeAll(best.covered)
            pool.remove(best)
        }
        return picked
    }

    private fun mergePatterns(a: String, b: String): String? {
        var diffs = 0
        val sb = StringBuilder(a.length)
        for (i in a.indices) {
            if (a[i] == b[i]) {
                sb.append(a[i])
            } else if (a[i] == '-' || b[i] == '-') {
                return null
            } else {
                diffs++
                if (diffs > 1) return null
                sb.append('-')
            }
        }
        return if (diffs == 1) sb.toString() else null
    }

    private fun formatImplicantTerm(pattern: String, vars: List<String>, isPos: Boolean): String {
        val parts = mutableListOf<String>()
        pattern.forEachIndexed { idx, ch ->
            if (ch == '0') parts.add(if (isPos) vars[idx] else "${vars[idx]}'")
            else if (ch == '1') parts.add(if (isPos) "${vars[idx]}'" else vars[idx])
        }
        return if (isPos) {
            if (parts.isEmpty()) "0" else "(${parts.joinToString(" + ")})"
        } else {
            if (parts.isEmpty()) "1" else parts.joinToString("")
        }
    }

    // ---- Tokenizer & Recursive Descent Parser ----

    private sealed class Tok {
        data class Var(val index: Int) : Tok()
        data class Const(val value: Boolean) : Tok()
        data object NotPrefix : Tok()
        data object NotPostfix : Tok()
        data object And : Tok()
        data object Or : Tok()
        data object Xor : Tok()
        data object LParen : Tok()
        data object RParen : Tok()
    }

    private fun tokenize(input: String, varCount: Int): List<Tok>? {
        val raw = mutableListOf<Tok>()
        var i = 0
        while (i < input.length) {
            val c = input[i]
            when {
                c.isWhitespace() -> i++
                c == '(' -> {
                    raw.add(Tok.LParen)
                    i++
                }
                c == ')' -> {
                    raw.add(Tok.RParen)
                    i++
                }
                c == '\'' || c == '’' -> {
                    raw.add(Tok.NotPostfix)
                    i++
                }
                c == '!' || c == '~' || c == '¬' -> {
                    raw.add(Tok.NotPrefix)
                    i++
                }
                c == '+' || c == '|' || c == '∨' -> {
                    if (c == '|' && i + 1 < input.length && input[i + 1] == '|') i += 2 else i++
                    raw.add(Tok.Or)
                }
                c == '&' || c == '*' || c == '·' || c == '•' || c == '.' || c == '∧' -> {
                    if (c == '&' && i + 1 < input.length && input[i + 1] == '&') i += 2 else i++
                    raw.add(Tok.And)
                }
                c == '^' || c == '⊕' -> {
                    raw.add(Tok.Xor)
                    i++
                }
                c == '0' -> {
                    raw.add(Tok.Const(false))
                    i++
                }
                c == '1' -> {
                    raw.add(Tok.Const(true))
                    i++
                }
                c.isLetter() -> {
                    // Check keyword operators first when followed by non-letter or space
                    val rest = input.substring(i)
                    val upper = rest.uppercase()
                    when {
                        upper.startsWith("AND") && (i + 3 >= input.length || !input[i + 3].isLetter()) -> {
                            raw.add(Tok.And); i += 3
                        }
                        upper.startsWith("XOR") && (i + 3 >= input.length || !input[i + 3].isLetter()) -> {
                            raw.add(Tok.Xor); i += 3
                        }
                        upper.startsWith("NOT") && (i + 3 >= input.length || !input[i + 3].isLetter()) -> {
                            raw.add(Tok.NotPrefix); i += 3
                        }
                        upper.startsWith("OR") && (i + 2 >= input.length || !input[i + 2].isLetter()) -> {
                            raw.add(Tok.Or); i += 2
                        }
                        else -> {
                            val idx = allVars.indexOf(c.uppercase())
                            if (idx !in 0 until varCount) return null
                            raw.add(Tok.Var(idx))
                            i++
                        }
                    }
                }
                else -> return null
            }
        }

        // Insert implicit AND between adjacent factors: e.g. AB, A'B, A(B+C), )A, )(, A!B
        val withImplicitAnd = mutableListOf<Tok>()
        for (idx in raw.indices) {
            val tok = raw[idx]
            if (idx > 0) {
                val prev = raw[idx - 1]
                val prevEndsFactor = prev is Tok.Var || prev is Tok.Const || prev is Tok.RParen || prev is Tok.NotPostfix
                val curStartsFactor = tok is Tok.Var || tok is Tok.Const || tok is Tok.LParen || tok is Tok.NotPrefix
                if (prevEndsFactor && curStartsFactor) {
                    withImplicitAnd.add(Tok.And)
                }
            }
            withImplicitAnd.add(tok)
        }
        return withImplicitAnd
    }

    private class BoolParser(
        private val tokens: List<Tok>,
        private val minterm: Int,
        private val varCount: Int
    ) {
        private var pos = 0

        private fun peek(): Tok? = tokens.getOrNull(pos)
        private fun consume(): Tok = tokens[pos++]

        fun parseFull(): Boolean {
            val value = parseOr()
            if (pos != tokens.size) {
                throw IllegalArgumentException("Unexpected token in expression")
            }
            return value
        }

        private fun parseOr(): Boolean {
            var left = parseXor()
            while (peek() is Tok.Or) {
                consume()
                val right = parseXor()
                left = left || right
            }
            return left
        }

        private fun parseXor(): Boolean {
            var left = parseAnd()
            while (peek() is Tok.Xor) {
                consume()
                val right = parseAnd()
                left = left xor right
            }
            return left
        }

        private fun parseAnd(): Boolean {
            var left = parseUnary()
            while (peek() is Tok.And) {
                consume()
                val right = parseUnary()
                left = left && right
            }
            return left
        }

        private fun parseUnary(): Boolean {
            if (peek() is Tok.NotPrefix) {
                consume()
                return !parseUnary()
            }
            var value = parsePrimary()
            while (peek() is Tok.NotPostfix) {
                consume()
                value = !value
            }
            return value
        }

        private fun parsePrimary(): Boolean = when (val tok = peek()) {
            is Tok.Var -> {
                consume()
                val shift = (varCount - 1) - tok.index
                ((minterm shr shift) and 1) == 1
            }
            is Tok.Const -> {
                consume()
                tok.value
            }
            is Tok.LParen -> {
                consume()
                val inner = parseOr()
                if (peek() !is Tok.RParen) throw IllegalArgumentException("Missing closing ')'")
                consume()
                inner
            }
            else -> throw IllegalArgumentException("Incomplete or invalid Boolean expression")
        }
    }
}
