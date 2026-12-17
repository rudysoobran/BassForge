package com.example

import com.example.engine.DriverPresets
import com.example.engine.Formatters
import com.example.engine.ThieleSmallEngine
import com.example.engine.TsSpecParser
import com.example.model.EnclosureDesignParams
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TsSpecParserTest {

  @Test
  fun parseMetricDatasheetExtractsAllFields() {
    val raw =
      """
      Peerless XLS-P830452
      Fs: 22.8 Hz
      Qts: 0.25
      Qes: 0.27
      Qms: 3.10
      Vas: 53.0 L
      Sd: 353 cm2
      Xmax: 12.5 mm
      Pe: 300 W
      Re: 3.4 Ohm
      Le: 1.9 mH
      Cutout Diameter: 233 mm
      Mounting Depth: 145 mm
      """
        .trimIndent()

    val result = TsSpecParser.parse(raw, DriverPresets.all.first().params)
    assertEquals("Peerless XLS-P830452", result.params.name)
    assertEquals(22.8, result.params.fsHz, 0.01)
    assertEquals(0.25, result.params.qts, 0.001)
    assertEquals(0.27, result.params.qes, 0.001)
    assertEquals(3.10, result.params.qms, 0.01)
    assertEquals(53.0, result.params.vasLiters, 0.01)
    assertEquals(353.0, result.params.sdCm2, 0.1)
    assertEquals(12.5, result.params.xmaxMm, 0.01)
    assertEquals(300.0, result.params.peWatts, 0.1)
    assertEquals(3.4, result.params.reOhms, 0.01)
    assertEquals(1.9, result.params.leMh, 0.01)
    assertEquals(233.0, result.params.cutoutDiameterMm, 0.1)
    assertEquals(145.0, result.params.mountingDepthMm, 0.1)
    assertTrue(result.matchedFields.containsAll(listOf("Fs", "Qts", "Vas", "Sd", "Xmax")))
  }

  @Test
  fun parseImperialDatasheetConvertsUnitsToMetric() {
    val raw =
      """
      Custom 10 Subwoofer
      Fs = 25.6 Hz  Qts = 0.45  Vas = 1.907 ft³
      Sd = 55.23 in²  Xmax = 0.484 in
      Cutout: 9.25"  Mounting Depth: 5.37 in
      """
        .trimIndent()

    val result = TsSpecParser.parse(raw, DriverPresets.all.first().params)
    assertEquals("Custom 10 Subwoofer", result.params.name)
    assertEquals(1.907 * Formatters.LITERS_PER_CUFT, result.params.vasLiters, 0.2)
    assertEquals(55.23 * Formatters.CM2_PER_IN2, result.params.sdCm2, 0.5)
    assertEquals(0.484 * Formatters.MM_PER_INCH, result.params.xmaxMm, 0.2)
    assertEquals(9.25 * Formatters.MM_PER_INCH, result.params.cutoutDiameterMm, 0.5)
    assertEquals(5.37 * Formatters.MM_PER_INCH, result.params.mountingDepthMm, 0.5)
  }

  @Test
  fun allImportedSpeakerPresetsComputeCleanly() {
    assertEquals(12, DriverPresets.all.size)
    DriverPresets.all.forEach { preset ->
      val design =
        EnclosureDesignParams(
          netVolumeLiters = (preset.params.vasLiters * 0.85).coerceIn(12.0, 220.0),
          tuningFreqHz = (preset.params.fsHz * 1.1).coerceIn(22.0, 55.0),
          roundPortDiameterMm = (preset.params.nominalDiameterInches * 8.0).coerceIn(45.0, 140.0),
        )
      val computed = ThieleSmallEngine.compute(preset.params, design)
      assertTrue("${preset.id} f3 invalid", computed.metrics.f3Hz.isFinite() && computed.metrics.f3Hz > 10.0)
      assertTrue("${preset.id} spl invalid", computed.metrics.sensitivity1W1mDb in 75.0..108.0)
      assertTrue("${preset.id} cutSheet empty", computed.cutSheet.isNotEmpty())
      assertTrue("${preset.id} curve size", computed.metrics.curve.size >= 40)
    }
  }
}
