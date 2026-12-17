package com.example.engine

import com.example.model.ThieleSmallParams

data class ParsedDriverResult(
  val params: ThieleSmallParams,
  val matchedFields: List<String>,
)

object TsSpecParser {

  /**
   * Parses pasted manufacturer spec sheets (from Parts Express, Dayton Audio, Eminence, etc.)
   * supporting both Metric (L, cm2, mm) and Imperial (ft3/cu.ft., in2, in) units.
   */
  fun parse(rawText: String, fallback: ThieleSmallParams): ParsedDriverResult {
    val matched = mutableListOf<String>()

    val firstLineName =
      rawText.lineSequence()
        .map { it.trim() }
        .firstOrNull { line ->
          line.length in 4..60 &&
            !line.contains("fs", ignoreCase = true) &&
            !line.contains("qts", ignoreCase = true) &&
            !line.contains("vas", ignoreCase = true)
        }

    val fs = extractDouble(rawText, """\bFs\b\s*[:=]?\s*(\d+(?:\.\d+)?)""")
      ?.also { matched.add("Fs") } ?: fallback.fsHz

    val qts = extractDouble(rawText, """\bQts\b\s*[:=]?\s*(\d+(?:\.\d+)?)""")
      ?.also { matched.add("Qts") } ?: fallback.qts

    val qes = extractDouble(rawText, """\bQes\b\s*[:=]?\s*(\d+(?:\.\d+)?)""")
      ?.also { matched.add("Qes") } ?: fallback.qes

    val qms = extractDouble(rawText, """\bQms\b\s*[:=]?\s*(\d+(?:\.\d+)?)""")
      ?.also { matched.add("Qms") } ?: fallback.qms

    val vas = extractVasLiters(rawText)?.also { matched.add("Vas") } ?: fallback.vasLiters
    val sd = extractSdCm2(rawText)?.also { matched.add("Sd") } ?: fallback.sdCm2
    val xmax = extractLengthMm(rawText, "Xmax")?.also { matched.add("Xmax") } ?: fallback.xmaxMm

    val pe = extractDouble(rawText, """\b(?:Pe|RMS(?:\s*Power)?|Power\s*Handling)\b\s*[:=]?\s*(\d+(?:\.\d+)?)""")
      ?.also { matched.add("Pe") } ?: fallback.peWatts

    val re = extractDouble(rawText, """\bRe\b\s*[:=]?\s*(\d+(?:\.\d+)?)""")
      ?.also { matched.add("Re") } ?: fallback.reOhms

    val le = extractDouble(rawText, """\bLe\b\s*[:=]?\s*(\d+(?:\.\d+)?)""")
      ?.also { matched.add("Le") } ?: fallback.leMh

    val cutout =
      extractLengthMm(rawText, """(?:Baffle\s*)?Cutout(?:\s*(?:Diameter|Dia\.?|Ø))?""")
        ?.also { matched.add("Cutout") } ?: fallback.cutoutDiameterMm

    val depth =
      extractLengthMm(rawText, """(?:Mounting|Overall)\s*Depth""")
        ?.also { matched.add("Depth") } ?: fallback.mountingDepthMm

    val updated =
      fallback.copy(
        name = firstLineName ?: fallback.name,
        fsHz = fs.coerceIn(12.0, 150.0),
        qts = qts.coerceIn(0.12, 1.2),
        qes = qes.coerceIn(0.12, 1.5),
        qms = qms.coerceIn(0.5, 20.0),
        vasLiters = vas.coerceIn(1.0, 1000.0),
        sdCm2 = sd.coerceIn(20.0, 2500.0),
        xmaxMm = xmax.coerceIn(1.0, 50.0),
        peWatts = pe.coerceIn(10.0, 4000.0),
        reOhms = re.coerceIn(0.5, 32.0),
        leMh = le.coerceIn(0.05, 10.0),
        cutoutDiameterMm = cutout.coerceIn(60.0, 550.0),
        outerDiameterMm = (cutout + 30.0).coerceIn(80.0, 600.0),
        mountingDepthMm = depth.coerceIn(35.0, 350.0),
      )
    return ParsedDriverResult(updated, matched)
  }

  private fun extractDouble(text: String, pattern: String): Double? {
    val regex = Regex(pattern, RegexOption.IGNORE_CASE)
    return regex.find(text)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
  }

  private fun extractVasLiters(text: String): Double? {
    val regex =
      Regex(
        """\bVas\b\s*[:=]?\s*(\d+(?:\.\d+)?)\s*(ft\^?3|ft³|cu\.?\s*ft\.?|l|liters?|dm3|dm³)?""",
        RegexOption.IGNORE_CASE,
      )
    val match = regex.find(text) ?: return null
    val value = match.groupValues[1].toDoubleOrNull() ?: return null
    val unit = match.groupValues.getOrElse(2) { "" }.lowercase()
    return if (unit.contains("ft")) value * Formatters.LITERS_PER_CUFT else value
  }

  private fun extractSdCm2(text: String): Double? {
    val regex =
      Regex(
        """\bSd\b\s*[:=]?\s*(\d+(?:\.\d+)?)\s*(in\^?2|in²|sq\.?\s*in\.?|cm\^?2|cm²|m2|m²)?""",
        RegexOption.IGNORE_CASE,
      )
    val match = regex.find(text) ?: return null
    val value = match.groupValues[1].toDoubleOrNull() ?: return null
    val unit = match.groupValues.getOrElse(2) { "" }.lowercase()
    return when {
      unit.contains("in") -> value * Formatters.CM2_PER_IN2
      unit == "m2" || unit == "m²" -> value * 10000.0
      else -> value
    }
  }

  private fun extractLengthMm(text: String, labelPattern: String): Double? {
    val regex =
      Regex(
        """\b$labelPattern\b\s*[:=]?\s*(\d+(?:\.\d+)?)\s*(in(?:ch|ches)?|"|mm)?""",
        RegexOption.IGNORE_CASE,
      )
    val match = regex.find(text) ?: return null
    val value = match.groupValues[1].toDoubleOrNull() ?: return null
    val unit = match.groupValues.getOrElse(2) { "" }.lowercase()
    return if (unit.startsWith("in") || unit == "\"") value * Formatters.MM_PER_INCH else value
  }
}
