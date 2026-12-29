package com.example.data

import kotlin.math.max
import kotlin.math.min

object DiffEngine {
    private const val MAX_LCS_CELLS = 250_000L

    fun computeLineDiff(original: String, modified: String): DiffResult {
        if (original == modified) {
            return DiffResult(emptyList(), additions = 0, deletions = 0, truncated = false)
        }

        val a = if (original.isEmpty()) emptyList() else original.replace("\r\n", "\n").split("\n")
        val b = if (modified.isEmpty()) emptyList() else modified.replace("\r\n", "\n").split("\n")

        var prefix = 0
        while (prefix < a.size && prefix < b.size && a[prefix] == b[prefix]) {
            prefix++
        }

        var aEnd = a.size - 1
        var bEnd = b.size - 1
        while (aEnd >= prefix && bEnd >= prefix && a[aEnd] == b[bEnd]) {
            aEnd--
            bEnd--
        }

        val midA = if (prefix <= aEnd) a.subList(prefix, aEnd + 1) else emptyList()
        val midB = if (prefix <= bEnd) b.subList(prefix, bEnd + 1) else emptyList()

        val lines = mutableListOf<DiffLine>()
        var additions = 0
        var deletions = 0

        // Prefix context lines (at most last 3 before change)
        val prefixStart = max(0, prefix - 3)
        for (i in prefixStart until prefix) {
            lines.add(
                DiffLine(
                    type = DiffLineType.CONTEXT,
                    oldLine = i + 1,
                    newLine = i + 1,
                    text = a[i]
                )
            )
        }

        var truncated = false
        if (midA.size.toLong() * midB.size.toLong() > MAX_LCS_CELLS) {
            truncated = true
            for (i in midA.indices) {
                lines.add(
                    DiffLine(
                        type = DiffLineType.REMOVE,
                        oldLine = prefix + i + 1,
                        newLine = null,
                        text = midA[i]
                    )
                )
                deletions++
            }
            for (j in midB.indices) {
                lines.add(
                    DiffLine(
                        type = DiffLineType.ADD,
                        oldLine = null,
                        newLine = prefix + j + 1,
                        text = midB[j]
                    )
                )
                additions++
            }
        } else {
            val m = midA.size
            val n = midB.size
            val dp = Array(m + 1) { IntArray(n + 1) }

            for (i in m - 1 downTo 0) {
                for (j in n - 1 downTo 0) {
                    dp[i][j] = if (midA[i] == midB[j]) {
                        dp[i + 1][j + 1] + 1
                    } else {
                        max(dp[i + 1][j], dp[i][j + 1])
                    }
                }
            }

            var i = 0
            var j = 0
            while (i < m && j < n) {
                if (midA[i] == midB[j]) {
                    lines.add(
                        DiffLine(
                            type = DiffLineType.CONTEXT,
                            oldLine = prefix + i + 1,
                            newLine = prefix + j + 1,
                            text = midA[i]
                        )
                    )
                    i++
                    j++
                } else if (dp[i + 1][j] >= dp[i][j + 1]) {
                    lines.add(
                        DiffLine(
                            type = DiffLineType.REMOVE,
                            oldLine = prefix + i + 1,
                            newLine = null,
                            text = midA[i]
                        )
                    )
                    deletions++
                    i++
                } else {
                    lines.add(
                        DiffLine(
                            type = DiffLineType.ADD,
                            oldLine = null,
                            newLine = prefix + j + 1,
                            text = midB[j]
                        )
                    )
                    additions++
                    j++
                }
            }
            while (i < m) {
                lines.add(
                    DiffLine(
                        type = DiffLineType.REMOVE,
                        oldLine = prefix + i + 1,
                        newLine = null,
                        text = midA[i]
                    )
                )
                deletions++
                i++
            }
            while (j < n) {
                lines.add(
                    DiffLine(
                        type = DiffLineType.ADD,
                        oldLine = null,
                        newLine = prefix + j + 1,
                        text = midB[j]
                    )
                )
                additions++
                j++
            }
        }

        // Suffix context lines (at most first 3 after change)
        val suffixStartA = aEnd + 1
        val suffixStartB = bEnd + 1
        val suffixCount = min(3, a.size - suffixStartA)
        for (k in 0 until suffixCount) {
            lines.add(
                DiffLine(
                    type = DiffLineType.CONTEXT,
                    oldLine = suffixStartA + k + 1,
                    newLine = suffixStartB + k + 1,
                    text = a[suffixStartA + k]
                )
            )
        }

        return DiffResult(
            lines = lines,
            additions = additions,
            deletions = deletions,
            truncated = truncated
        )
    }
}
