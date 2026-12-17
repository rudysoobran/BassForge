package com.example

import com.example.engine.DriverPresets
import com.example.engine.ThieleSmallEngine
import com.example.model.AlignmentType
import com.example.model.EnclosureDesignParams
import com.example.model.PortType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThieleSmallEngineTest {

  @Test
  fun qb3AlignmentMatchesExpectedVentedTargets() {
    val driver = DriverPresets.all.first().params
    val (vb, fb) = ThieleSmallEngine.solveAlignment(driver, AlignmentType.QB3_B4)
    assertTrue("Vb should be positive and reasonable", vb in 20.0..120.0)
    assertTrue("Fb should be near Fs", fb in 20.0..50.0)
  }

  @Test
  fun grossVolumeEqualsSumOfNetAndDisplacements() {
    val driver = DriverPresets.all.first().params
    val design =
      EnclosureDesignParams(
        alignment = AlignmentType.CUSTOM,
        netVolumeLiters = 45.0,
        tuningFreqHz = 32.0,
        portType = PortType.SLOT,
        slotPortHeightMm = 36.0,
        wallThicknessMm = 19.0,
        bracingPercent = 4.0,
      )
    val result = ThieleSmallEngine.compute(driver, design)
    val dim = result.dimensions
    val sum =
      dim.netVolumeLiters +
        dim.driverDisplacementLiters +
        dim.bracingDisplacementLiters +
        dim.portDisplacementLiters

    assertEquals(sum, dim.grossVolumeLiters, 0.05)
    assertEquals(dim.internalWidthMm + 38.0, dim.externalWidthMm, 0.01)
    assertEquals(dim.internalHeightMm + 38.0, dim.externalHeightMm, 0.01)
    assertEquals(dim.internalDepthMm + 38.0, dim.externalDepthMm, 0.01)
  }

  @Test
  fun lowTuningLargeSlotPortTriggersFoldedPortGeometry() {
    val driver = DriverPresets.all[1].params // 8" Compact Sub
    val design =
      EnclosureDesignParams(
        alignment = AlignmentType.CUSTOM,
        netVolumeLiters = 26.0,
        tuningFreqHz = 28.0,
        portType = PortType.SLOT,
        slotPortHeightMm = 38.0,
        slotPortWidthRatio = 1.0,
      )
    val result = ThieleSmallEngine.compute(driver, design)
    assertTrue("Long low-tuned slot port should fold 90 degrees", result.port.isFolded)
    assertTrue("Folded leg2 should be > 0", result.port.leg2LengthMm > 0.0)
    assertTrue(
      "Cut sheet should include fold wall",
      result.cutSheet.any { it.name.contains("Fold", ignoreCase = true) },
    )
  }

  @Test
  fun acousticCurveHasExcursionNullAndImpedanceSaddleNearFb() {
    val driver = DriverPresets.all.first().params
    val (vb, fb) = ThieleSmallEngine.solveAlignment(driver, AlignmentType.QB3_B4)
    val design =
      EnclosureDesignParams(
        alignment = AlignmentType.QB3_B4,
        netVolumeLiters = vb,
        tuningFreqHz = fb,
        portType = PortType.ROUND,
        roundPortDiameterMm = 102.0,
        inputPowerWatts = 200.0,
      )
    val result = ThieleSmallEngine.compute(driver, design)
    val curve = result.metrics.curve
    assertEquals(120, curve.size)
    assertTrue("All curve values must be finite", curve.all { it.splDb.isFinite() && it.excursionMm.isFinite() && it.portVelocityMs.isFinite() && it.impedanceOhms.isFinite() && it.groupDelayMs.isFinite() })

    // Impedance minimum near Fb should be lower than peaks on either side
    val nearFb = curve.minBy { kotlin.math.abs(it.freqHz - fb) }
    val belowFbPeak = curve.filter { it.freqHz < fb * 0.85 }.maxOf { it.impedanceOhms }
    val aboveFbPeak = curve.filter { it.freqHz > fb * 1.15 }.maxOf { it.impedanceOhms }
    assertTrue("Impedance saddle should exist near Fb", nearFb.impedanceOhms < belowFbPeak && nearFb.impedanceOhms < aboveFbPeak)
  }

  @Test
  fun metricAndImperialRoundTripConversionsAreAccurate() {
    val vasL = 54.0
    val vasCuFt = com.example.engine.Formatters.litersToDisplay(vasL, com.example.model.UnitSystem.IMPERIAL)
    assertEquals(vasL, com.example.engine.Formatters.displayToLiters(vasCuFt, com.example.model.UnitSystem.IMPERIAL), 0.01)

    val sdCm2 = 346.0
    val sdIn2 = com.example.engine.Formatters.cm2ToDisplay(sdCm2, com.example.model.UnitSystem.IMPERIAL)
    assertEquals(sdCm2, com.example.engine.Formatters.displayToCm2(sdIn2, com.example.model.UnitSystem.IMPERIAL), 0.01)

    val xmaxMm = 13.5
    val xmaxIn = com.example.engine.Formatters.mmToDisplay(xmaxMm, com.example.model.UnitSystem.IMPERIAL)
    assertEquals(xmaxMm, com.example.engine.Formatters.displayToMm(xmaxIn, com.example.model.UnitSystem.IMPERIAL), 0.001)
  }

  @Test
  fun manualDimensionsModelNetVolumeAndAcousticResponse() {
    val driver = DriverPresets.all.first().params
    val smallBox =
      EnclosureDesignParams(
        alignment = AlignmentType.CUSTOM,
        dimensionMode = com.example.model.DimensionMode.MANUAL_DIMENSIONS,
        manualWidthMm = 320.0,
        manualHeightMm = 420.0,
        manualDepthMm = 340.0,
        tuningFreqHz = 36.0,
        wallThicknessMm = 19.0,
      )
    val largeBox =
      smallBox.copy(
        manualWidthMm = 420.0,
        manualHeightMm = 580.0,
        manualDepthMm = 460.0,
      )
    val smallRes = ThieleSmallEngine.compute(driver, smallBox)
    val largeRes = ThieleSmallEngine.compute(driver, largeBox)

    assertEquals(320.0, smallRes.dimensions.externalWidthMm, 0.01)
    assertEquals(420.0, smallRes.dimensions.externalHeightMm, 0.01)
    assertEquals(340.0, smallRes.dimensions.externalDepthMm, 0.01)
    assertTrue(
      "Larger enclosure dimensions must yield larger net volume",
      largeRes.dimensions.netVolumeLiters > smallRes.dimensions.netVolumeLiters,
    )
    assertTrue(
      "Larger box at same Fb needs shorter port",
      largeRes.port.physicalLengthMm < smallRes.port.physicalLengthMm,
    )
    assertTrue(
      "Changing dimensions updates acoustic F3 response",
      largeRes.metrics.f3Hz != smallRes.metrics.f3Hz,
    )
  }
}
