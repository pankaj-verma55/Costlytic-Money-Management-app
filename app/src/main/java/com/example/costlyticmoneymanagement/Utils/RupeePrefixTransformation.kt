package com.example.costlyticmoneymanagement.Utils

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

class RupeePrefixTransformation(private val prefix: String = "₹ ") : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val out = prefix + text.text
        val prefixLength = prefix.length

        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                return offset + prefixLength
            }

            override fun transformedToOriginal(offset: Int): Int {
                return (offset - prefixLength).coerceAtLeast(0)
            }
        }

        return TransformedText(AnnotatedString(out), offsetMapping)
    }
}