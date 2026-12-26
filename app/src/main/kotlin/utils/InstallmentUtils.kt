package utils

data class Installment(val number: Int, val total: Int)

// The "Parcela" keyword is required in free text, otherwise dates such as 12/03 would be read as installments.
private val markerInText = Regex(
    """[\s\-–(]*\bparc(?:ela\b|\.)?\s*(\d{1,2})\s*(?:/|de)\s*(\d{1,2})\b\)?""",
    RegexOption.IGNORE_CASE,
)

fun parseInstallment(value: String): Installment? {
    val (number, total) = Regex("""(\d{1,3})/(\d{1,3})""").matchEntire(value.trim())?.destructured ?: return null
    return Installment(number.toInt(), total.toInt()).takeIf { it.number in 1..it.total }
}

fun findInstallmentInText(text: String): Installment? =
    markerInText.find(text)?.destructured?.let { (number, total) -> parseInstallment("$number/$total") }

fun removeInstallmentMarker(text: String): String = markerInText.replace(text, "").trim()
