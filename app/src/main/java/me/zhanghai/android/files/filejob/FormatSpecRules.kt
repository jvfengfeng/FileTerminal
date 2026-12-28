package me.zhanghai.android.files.filejob

// 第163批：格式化占位符纯逻辑解析。解析说明符，%%跳过；%1$s记位置1类型s；无位置按出现顺序编号。
object FormatSpecRules {
    data class Spec(val position: Int, val type: Char)
    fun parse(raw: String): List<Spec> {
        val out = mutableListOf<Spec>()
        var implicitPos = 0
        var i = 0
        while (i < raw.length) {
            if (raw[i] != '%') { i++; continue }
            if (i + 1 >= raw.length) { break }
            if (raw[i + 1] == '%') { i += 2; continue }
            var j = i + 1
            var posDigits = ""
            while (j < raw.length && raw[j].isDigit()) { posDigits += raw[j]; j++ }
            var explicitPos: Int? = null
            if (posDigits.isNotEmpty() && j < raw.length && raw[j] == '$') {
                explicitPos = posDigits.toIntOrNull(); j++
            } else { j = i + 1 }
            while (j < raw.length && (raw[j].isDigit() || raw[j] == '.' || raw[j] == ',' || raw[j] == '-' || raw[j] == '+' || raw[j] == ' ' || raw[j] == '#')) { j++ }
            if (j >= raw.length) { break }
            val typeChar = raw[j]
            if (!typeChar.isLetter()) { i = j + 1; continue }
            val resolvedPos: Int
            if (explicitPos != null && explicitPos > 0) { resolvedPos = explicitPos } else { implicitPos++; resolvedPos = implicitPos }
            out.add(Spec(resolvedPos, typeChar)); i = j + 1
        }
        return out
    }
    fun sameSpecs(a: String, b: String): Boolean = parse(a) == parse(b)
    fun requiredArgCount(raw: String): Int {
        var maxPos = 0
        for (spec in parse(raw)) { if (spec.position > maxPos) maxPos = spec.position }
        return maxPos
    }
}
