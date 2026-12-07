package org.kurodev.dotnote.core

/**
 * Simple LaTeX as plain Unicode text: `E=mc^2` → "E=mc²", `\alpha \le \frac{1}{2}` → "α ≤ 1/2",
 * `x_{i}^{2}` → "xᵢ²". For places that can only show text (the home-screen widget's inline
 * formulas). A formula that doesn't fit in text (an unknown command, a matrix, a superscript
 * with no Unicode form) gives null, and the caller shows it another way.
 */
object MathUnicode {
    /** [latex] as text, or null when it can't be written in Unicode. */
    fun convert(latex: String): String? =
        try {
            val parser = Parser(latex.trim())
            val text = parser.sequence(untilBrace = false)
            text.replace(Regex(" {2,}"), " ").trim()
        } catch (e: Unsupported) {
            null
        }

    private class Unsupported : Exception()

    private class Parser(
        val source: String,
    ) {
        var index = 0

        /** Atoms up to the end, or up to the `}` that closes the current group. */
        fun sequence(untilBrace: Boolean): String {
            val out = StringBuilder()
            while (index < source.length) {
                val char = source[index]
                if (char == '}') {
                    if (!untilBrace) throw Unsupported()
                    index++
                    return out.toString()
                }
                when (char) {
                    '^' -> {
                        index++
                        out.append(script(atom(), SUPERSCRIPT))
                    }
                    '_' -> {
                        index++
                        out.append(script(atom(), SUBSCRIPT))
                    }
                    '&' -> throw Unsupported() // alignment (matrices, cases)
                    else -> out.append(atom())
                }
            }
            if (untilBrace) throw Unsupported() // a group never closed
            return out.toString()
        }

        /** One thing: a `{group}`, a `\command` with its arguments, or a character. */
        fun atom(): String {
            if (index >= source.length) throw Unsupported()
            val char = source[index]
            return when (char) {
                '{' -> {
                    index++
                    sequence(untilBrace = true)
                }
                '\\' -> command()
                else -> {
                    index++
                    char.toString()
                }
            }
        }

        /** The required `{argument}` (or single character) after a command. */
        fun argument(): String {
            while (index < source.length && source[index] == ' ') index++
            return atom()
        }

        fun command(): String {
            index++ // the backslash
            if (index >= source.length) throw Unsupported()
            val start = index
            if (source[index].isLetter()) {
                while (index < source.length && source[index].isLetter()) index++
            } else {
                index++
            }
            val name = source.substring(start, index)
            SYMBOLS[name]?.let { return it }
            return when (name) {
                "frac", "dfrac", "tfrac" -> {
                    val top = argument()
                    val bottom = argument()
                    "${grouped(top)}/${grouped(bottom)}"
                }
                "sqrt" -> {
                    var root: String? = null
                    if (index < source.length && source[index] == '[') {
                        val close = source.indexOf(']', index)
                        if (close < 0) throw Unsupported()
                        root = source.substring(index + 1, close).trim()
                        index = close + 1
                    }
                    val sign =
                        when (root) {
                            null, "2" -> "√"
                            "3" -> "∛"
                            "4" -> "∜"
                            else -> throw Unsupported()
                        }
                    val body = argument()
                    sign + if (body.length == 1) body else "($body)"
                }
                "text", "mathrm", "mathit", "mathbf", "mathsf", "textrm", "textbf", "textit", "operatorname", "boldsymbol" ->
                    argument()
                "left", "right", "big", "Big", "bigg", "Bigg" -> {
                    // The delimiter after it stays; "." means none.
                    val delimiter = argument()
                    if (delimiter == ".") "" else delimiter
                }
                else -> throw Unsupported()
            }
        }

        /** [text] in super- or subscript characters; every character must have one. */
        fun script(
            text: String,
            map: Map<Char, Char>,
        ): String =
            buildString {
                for (char in text) {
                    if (char == ' ') continue
                    append(map[char] ?: throw Unsupported())
                }
            }

        /** A fraction's part, in parentheses when it's more than one number or letter. */
        fun grouped(part: String): String = if (part.all { it.isLetterOrDigit() || it == '.' }) part else "($part)"
    }

    private val SYMBOLS: Map<String, String> =
        mapOf(
            // Greek
            "alpha" to "α",
            "beta" to "β",
            "gamma" to "γ",
            "delta" to "δ",
            "epsilon" to "ε",
            "varepsilon" to "ε",
            "zeta" to "ζ",
            "eta" to "η",
            "theta" to "θ",
            "vartheta" to "ϑ",
            "iota" to "ι",
            "kappa" to "κ",
            "lambda" to "λ",
            "mu" to "μ",
            "nu" to "ν",
            "xi" to "ξ",
            "pi" to "π",
            "varpi" to "ϖ",
            "rho" to "ρ",
            "sigma" to "σ",
            "varsigma" to "ς",
            "tau" to "τ",
            "upsilon" to "υ",
            "phi" to "φ",
            "varphi" to "φ",
            "chi" to "χ",
            "psi" to "ψ",
            "omega" to "ω",
            "Gamma" to "Γ",
            "Delta" to "Δ",
            "Theta" to "Θ",
            "Lambda" to "Λ",
            "Xi" to "Ξ",
            "Pi" to "Π",
            "Sigma" to "Σ",
            "Upsilon" to "Υ",
            "Phi" to "Φ",
            "Psi" to "Ψ",
            "Omega" to "Ω",
            // Operators and relations
            "cdot" to "·",
            "times" to "×",
            "div" to "÷",
            "pm" to "±",
            "mp" to "∓",
            "ast" to "∗",
            "le" to "≤",
            "leq" to "≤",
            "ge" to "≥",
            "geq" to "≥",
            "ne" to "≠",
            "neq" to "≠",
            "approx" to "≈",
            "sim" to "∼",
            "simeq" to "≃",
            "equiv" to "≡",
            "propto" to "∝",
            "ll" to "≪",
            "gg" to "≫",
            "in" to "∈",
            "notin" to "∉",
            "ni" to "∋",
            "subset" to "⊂",
            "subseteq" to "⊆",
            "supset" to "⊃",
            "supseteq" to "⊇",
            "cup" to "∪",
            "cap" to "∩",
            "emptyset" to "∅",
            "varnothing" to "∅",
            "forall" to "∀",
            "exists" to "∃",
            "neg" to "¬",
            "lnot" to "¬",
            "land" to "∧",
            "wedge" to "∧",
            "lor" to "∨",
            "vee" to "∨",
            "oplus" to "⊕",
            "otimes" to "⊗",
            "to" to "→",
            "rightarrow" to "→",
            "leftarrow" to "←",
            "gets" to "←",
            "leftrightarrow" to "↔",
            "Rightarrow" to "⇒",
            "implies" to "⇒",
            "Leftarrow" to "⇐",
            "Leftrightarrow" to "⇔",
            "iff" to "⇔",
            "mapsto" to "↦",
            "uparrow" to "↑",
            "downarrow" to "↓",
            "sum" to "∑",
            "prod" to "∏",
            "int" to "∫",
            "iint" to "∬",
            "oint" to "∮",
            "partial" to "∂",
            "nabla" to "∇",
            "infty" to "∞",
            "circ" to "∘",
            "degree" to "°",
            "angle" to "∠",
            "perp" to "⊥",
            "parallel" to "∥",
            "prime" to "′",
            "hbar" to "ℏ",
            "ell" to "ℓ",
            "Re" to "ℜ",
            "Im" to "ℑ",
            "aleph" to "ℵ",
            "therefore" to "∴",
            "because" to "∵",
            "ldots" to "…",
            "dots" to "…",
            "cdots" to "⋯",
            "vdots" to "⋮",
            "langle" to "⟨",
            "rangle" to "⟩",
            "lfloor" to "⌊",
            "rfloor" to "⌋",
            "lceil" to "⌈",
            "rceil" to "⌉",
            "vert" to "|",
            "lvert" to "|",
            "rvert" to "|",
            "mid" to "|",
            "Vert" to "‖",
            // Function names
            "sin" to "sin",
            "cos" to "cos",
            "tan" to "tan",
            "cot" to "cot",
            "sec" to "sec",
            "csc" to "csc",
            "arcsin" to "arcsin",
            "arccos" to "arccos",
            "arctan" to "arctan",
            "sinh" to "sinh",
            "cosh" to "cosh",
            "tanh" to "tanh",
            "log" to "log",
            "ln" to "ln",
            "exp" to "exp",
            "lim" to "lim",
            "max" to "max",
            "min" to "min",
            "sup" to "sup",
            "inf" to "inf",
            "det" to "det",
            "gcd" to "gcd",
            "mod" to "mod",
            "bmod" to "mod",
            // Spacing and escapes
            "," to " ",
            ";" to " ",
            ":" to " ",
            "!" to "",
            " " to " ",
            "quad" to " ",
            "qquad" to " ",
            "{" to "{",
            "}" to "}",
            "%" to "%",
            "$" to "$",
            "#" to "#",
            "&" to "&",
            "_" to "_",
            "\\" to " ",
        )

    private val SUPERSCRIPT: Map<Char, Char> =
        (
            "0123456789+-=()".zip("⁰¹²³⁴⁵⁶⁷⁸⁹⁺⁻⁼⁽⁾") +
                "abcdefghijklmnoprstuvwxyz".zip("ᵃᵇᶜᵈᵉᶠᵍʰⁱʲᵏˡᵐⁿᵒᵖʳˢᵗᵘᵛʷˣʸᶻ") +
                "ABDEGHIJKLMNOPRTUVW".zip("ᴬᴮᴰᴱᴳᴴᴵᴶᴷᴸᴹᴺᴼᴾᴿᵀᵁⱽᵂ") +
                listOf(
                    '−' to '⁻',
                    '∘' to '°',
                    '°' to '°',
                    '′' to '′',
                    '\'' to '′',
                    '*' to '*',
                    'θ' to 'ᶿ',
                    'β' to 'ᵝ',
                    'γ' to 'ᵞ',
                    'δ' to 'ᵟ',
                    'φ' to 'ᵠ',
                    'χ' to 'ᵡ',
                )
        ).toMap()

    private val SUBSCRIPT: Map<Char, Char> =
        (
            "0123456789+-=()".zip("₀₁₂₃₄₅₆₇₈₉₊₋₌₍₎") +
                "aehijklmnoprstuvx".zip("ₐₑₕᵢⱼₖₗₘₙₒₚᵣₛₜᵤᵥₓ") +
                listOf('−' to '₋', 'β' to 'ᵦ', 'γ' to 'ᵧ', 'ρ' to 'ᵨ', 'φ' to 'ᵩ', 'χ' to 'ᵪ')
        ).toMap()
}
