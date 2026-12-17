package com.example.engine

import com.example.model.AcousticMetrics
import com.example.model.AlignmentType
import com.example.model.CabinetDimensions
import com.example.model.ComputedEnclosure
import com.example.model.CutSheetPanel
import com.example.model.DimensionMode
import com.example.model.EnclosureDesignParams
import com.example.model.FrequencyPoint
import com.example.model.PortGeometry
import com.example.model.PortType
import com.example.model.ThieleSmallParams
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object ThieleSmallEngine {

  private const val SPEED_OF_SOUND_MS = 344.0
  private const val SPEED_OF_SOUND_CMS = 34400.0
  private const val AIR_DENSITY_KGM3 = 1.204
  private const val MDF_DENSITY_KG_M3 = 730.0

  /**
   * Solves recommended net volume (L) and tuning frequency (Hz) for standard Keele/Small alignments.
   */
  fun solveAlignment(
    driver: ThieleSmallParams,
    alignment: AlignmentType,
  ): Pair<Double, Double> {
    val qts = driver.qts.coerceIn(0.18, 0.85)
    val vas = driver.vasLiters.coerceAtLeast(1.0)
    val fs = driver.fsHz.coerceAtLeast(12.0)

    return when (alignment) {
      AlignmentType.QB3_B4 -> {
        val vb = (15.0 * qts.pow(2.87) * vas).coerceIn(vas * 0.25, vas * 4.5)
        val fb = (0.42 * qts.pow(-0.90) * fs).coerceIn(fs * 0.65, fs * 1.6)
        round1(vb) to round1(fb)
      }
      AlignmentType.EBS -> {
        val vb = (26.0 * qts.pow(2.65) * vas).coerceIn(vas * 0.45, vas * 6.0)
        val fb = (0.34 * qts.pow(-0.85) * fs).coerceIn(fs * 0.55, fs * 1.2)
        round1(vb) to round1(fb)
      }
      AlignmentType.BOOM -> {
        val vb = (10.5 * qts.pow(2.70) * vas).coerceIn(vas * 0.20, vas * 3.5)
        val fb = (0.49 * qts.pow(-0.92) * fs).coerceIn(fs * 0.75, fs * 1.8)
        round1(vb) to round1(fb)
      }
      AlignmentType.CUSTOM -> {
        round1(vas) to round1(fs)
      }
    }
  }

  /**
   * Full deterministic calculation of box geometry, port dimensions, cut-sheet, and acoustic curves.
   */
  fun compute(
    driver: ThieleSmallParams,
    design: EnclosureDesignParams,
  ): ComputedEnclosure {
    val fbHz = design.tuningFreqHz.coerceIn(14.0, 150.0)
    val wallMm = design.wallThicknessMm.coerceIn(9.0, 40.0)
    val powerW = design.inputPowerWatts.coerceIn(1.0, 5000.0)
    val bracingFrac = design.bracingPercent.coerceIn(0.0, 18.0) / 100.0

    val driverDispL = driver.driverDisplacementL.coerceAtLeast(0.0)

    // Minimum recommended port diameter (cm) based on Vd & Fb to limit air velocity
    val vdLiters = driver.vdCm3 / 1000.0
    val minRecAreaCm2 = (0.85 * fbHz * vdLiters * 1000.0 / 1700.0) * 10.0 // targeting ~17 m/s
    val minRecDiamMm = (sqrt((4.0 * max(12.0, minRecAreaCm2)) / PI) * 10.0).coerceAtLeast(35.0)

    var netVbLiters: Double
    var bracingDispL: Double
    var grossVbLiters: Double
    var internalW: Double
    var internalH: Double
    var internalD: Double
    var extW: Double
    var extH: Double
    var extD: Double
    var portGeo: PortGeometry

    if (design.dimensionMode == DimensionMode.MANUAL_DIMENSIONS) {
      extW = design.manualWidthMm.coerceIn(100.0, 2000.0)
      extH = design.manualHeightMm.coerceIn(100.0, 2000.0)
      extD = design.manualDepthMm.coerceIn(100.0, 2000.0)
      internalW = (extW - 2.0 * wallMm).coerceAtLeast(50.0)
      internalH = (extH - 2.0 * wallMm).coerceAtLeast(50.0)
      internalD = (extD - 2.0 * wallMm).coerceAtLeast(50.0)
      grossVbLiters = (internalW * internalH * internalD) / 1_000_000.0

      netVbLiters = (grossVbLiters - driverDispL - 2.0).coerceAtLeast(2.0)
      portGeo =
        computePortGeometry(
          design = design,
          netVbLiters = netVbLiters,
          fbHz = fbHz,
          internalWidthMm = internalW,
          internalHeightMm = internalH,
          internalDepthMm = internalD,
          wallThicknessMm = wallMm,
          minRecDiamMm = minRecDiamMm,
        )
      repeat(6) {
        netVbLiters =
          ((grossVbLiters - driverDispL - portGeo.portDisplacementLiters) / (1.0 + bracingFrac))
            .coerceIn(2.0, 1500.0)
        portGeo =
          computePortGeometry(
            design = design,
            netVbLiters = netVbLiters,
            fbHz = fbHz,
            internalWidthMm = internalW,
            internalHeightMm = internalH,
            internalDepthMm = internalD,
            wallThicknessMm = wallMm,
            minRecDiamMm = minRecDiamMm,
          )
      }
      bracingDispL = netVbLiters * bracingFrac
    } else {
      netVbLiters = design.netVolumeLiters.coerceIn(2.0, 1200.0)
      bracingDispL = netVbLiters * bracingFrac
      grossVbLiters = netVbLiters + driverDispL + bracingDispL + 2.0
      internalW = 300.0
      internalH = 400.0
      internalD = 300.0
      portGeo =
        computePortGeometry(
          design = design,
          netVbLiters = netVbLiters,
          fbHz = fbHz,
          internalWidthMm = internalW,
          internalHeightMm = internalH,
          internalDepthMm = internalD,
          wallThicknessMm = wallMm,
          minRecDiamMm = minRecDiamMm,
        )

      repeat(5) {
        grossVbLiters = netVbLiters + driverDispL + bracingDispL + portGeo.portDisplacementLiters
        val grossMm3 = grossVbLiters * 1_000_000.0
        val rw = design.aspectPreset.widthRatio.toDouble()
        val rh = design.aspectPreset.heightRatio.toDouble()
        val rd = design.aspectPreset.depthRatio.toDouble()
        val k = cbrt(grossMm3 / (rw * rh * rd))
        internalW = rw * k
        internalH = rh * k
        internalD = rd * k

        // Ensure front baffle can physically fit driver + port cleanly
        val minBaffleW = driver.outerDiameterMm + 28.0
        if (internalW < minBaffleW) {
          val scaleW = minBaffleW / internalW
          internalW = minBaffleW
          internalD /= sqrt(scaleW)
          internalH /= sqrt(scaleW)
        }
        val minBaffleH =
          driver.outerDiameterMm +
            (if (design.portType == PortType.SLOT) design.slotPortHeightMm else design.roundPortDiameterMm) +
            42.0
        if (internalH < minBaffleH) {
          val scaleH = minBaffleH / internalH
          internalH = minBaffleH
          internalD /= scaleH
        }

        portGeo =
          computePortGeometry(
            design = design,
            netVbLiters = netVbLiters,
            fbHz = fbHz,
            internalWidthMm = internalW,
            internalHeightMm = internalH,
            internalDepthMm = internalD,
            wallThicknessMm = wallMm,
            minRecDiamMm = minRecDiamMm,
          )
      }

      extW = internalW + 2.0 * wallMm
      extH = internalH + 2.0 * wallMm
      extD = internalD + 2.0 * wallMm
    }

    val surfaceAreaM2 = 2.0 * (extW * extH + extW * extD + extH * extD) / 1_000_000.0
    val woodVolumeM3 =
      ((extW * extH * extD) - (internalW * internalH * internalD)) / 1_000_000_000.0 +
        (portGeo.portDisplacementLiters * 0.25 / 1000.0)
    val approxWeightKg = woodVolumeM3 * MDF_DENSITY_KG_M3 + (driver.nominalDiameterInches * 0.45)

    val dimensions =
      CabinetDimensions(
        internalWidthMm = internalW,
        internalHeightMm = internalH,
        internalDepthMm = internalD,
        externalWidthMm = extW,
        externalHeightMm = extH,
        externalDepthMm = extD,
        netVolumeLiters = netVbLiters,
        driverDisplacementLiters = driverDispL,
        bracingDisplacementLiters = bracingDispL,
        portDisplacementLiters = portGeo.portDisplacementLiters,
        grossVolumeLiters = grossVbLiters,
        wallThicknessMm = wallMm,
        surfaceAreaM2 = surfaceAreaM2,
        approxWeightKg = approxWeightKg,
      )

    val metrics =
      computeAcousticMetrics(
        driver = driver,
        netVbLiters = netVbLiters,
        fbHz = fbHz,
        ql = design.damping.ql,
        portAreaCm2 = portGeo.crossSectionAreaCm2,
        powerWatts = powerW,
      )

    val cutSheet = buildCutSheet(driver, dimensions, portGeo)
    val warnings = buildWarnings(driver, dimensions, portGeo, metrics, fbHz)

    return ComputedEnclosure(
      dimensions = dimensions,
      port = portGeo,
      metrics = metrics,
      cutSheet = cutSheet,
      warnings = warnings,
    )
  }

  private fun computePortGeometry(
    design: EnclosureDesignParams,
    netVbLiters: Double,
    fbHz: Double,
    internalWidthMm: Double,
    internalHeightMm: Double,
    internalDepthMm: Double,
    wallThicknessMm: Double,
    minRecDiamMm: Double,
  ): PortGeometry {
    val vbCm3 = netVbLiters * 1000.0

    val portAreaCm2: Double
    val endCorrectionK: Double
    val slotWmm: Double
    val slotHmm: Double
    val roundDmm: Double
    val roundCount: Int
    val perPortRadiusCm: Double

    if (design.portType == PortType.SLOT) {
      slotWmm = (internalWidthMm * design.slotPortWidthRatio.coerceIn(0.35, 1.0)).coerceAtLeast(30.0)
      slotHmm = design.slotPortHeightMm.coerceIn(14.0, internalHeightMm * 0.45)
      portAreaCm2 = (slotWmm * slotHmm) / 100.0
      roundDmm = sqrt(4.0 * portAreaCm2 / PI) * 10.0
      roundCount = 1
      perPortRadiusCm = sqrt(portAreaCm2 / PI)
      // Slot port sharing 3 internal walls (bottom + left + right) has higher end correction
      endCorrectionK = if (design.slotPortWidthRatio >= 0.95) 2.227 else 1.85
    } else {
      roundCount = design.roundPortCount.coerceIn(1, 3)
      roundDmm = design.roundPortDiameterMm.coerceIn(25.0, internalWidthMm * 0.65)
      val singleAreaCm2 = PI * (roundDmm / 20.0).pow(2)
      portAreaCm2 = singleAreaCm2 * roundCount
      slotWmm = roundDmm
      slotHmm = roundDmm
      perPortRadiusCm = (roundDmm / 20.0)
      endCorrectionK = 1.463 // Flanged on front baffle, free inside
    }

    val eqDiamMm = sqrt((4.0 * portAreaCm2) / PI) * 10.0
    val rawAcousticLengthCm =
      (SPEED_OF_SOUND_CMS.pow(2) * portAreaCm2) / (4.0 * PI * PI * fbHz * fbHz * vbCm3)
    val endCorrCm = endCorrectionK * perPortRadiusCm
    val physicalLengthCm = max(1.5, rawAcousticLengthCm - endCorrCm)
    val physicalLengthMm = physicalLengthCm * 10.0
    val acousticLengthMm = rawAcousticLengthCm * 10.0

    // Pipe resonance frequency (half-wave organ pipe resonance in port)
    val firstPipeResonanceHz = SPEED_OF_SOUND_MS / (2.0 * (acousticLengthMm / 1000.0).coerceAtLeast(0.02))

    // Check folding for slot port (or clearance for round port)
    val maxStraightDepthMm =
      if (design.portType == PortType.SLOT) {
        (internalDepthMm - slotHmm).coerceAtLeast(40.0)
      } else {
        (internalDepthMm - max(45.0, roundDmm * 0.75)).coerceAtLeast(40.0)
      }

    val isFolded = design.portType == PortType.SLOT && physicalLengthMm > maxStraightDepthMm
    val leg1Mm: Double
    val leg2Mm: Double
    val fitsInsideBox: Boolean

    if (design.portType == PortType.SLOT) {
      if (isFolded) {
        leg1Mm = maxStraightDepthMm
        // Along back wall, keeping slotHmm spacing from rear wall
        leg2Mm = (physicalLengthMm - leg1Mm).coerceAtLeast(0.0)
        val maxLeg2 = internalHeightMm - slotHmm - 40.0
        fitsInsideBox = leg2Mm <= maxLeg2
      } else {
        leg1Mm = physicalLengthMm
        leg2Mm = 0.0
        fitsInsideBox = true
      }
    } else {
      leg1Mm = physicalLengthMm
      leg2Mm = 0.0
      fitsInsideBox = physicalLengthMm <= maxStraightDepthMm
    }

    // Port displacement inside enclosure (air column inside box + port walls)
    val portDispLiters =
      if (design.portType == PortType.SLOT) {
        val airL = (slotWmm * slotHmm * physicalLengthMm) / 1_000_000.0
        val wallPanelL = (slotWmm * wallThicknessMm * physicalLengthMm) / 1_000_000.0
        airL + wallPanelL
      } else {
        val outerRcm = (roundDmm / 20.0) + 0.35
        val tubeLenInBoxCm = (physicalLengthMm / 10.0 - wallThicknessMm / 10.0).coerceAtLeast(0.5)
        roundCount * (PI * outerRcm * outerRcm * tubeLenInBoxCm) / 1000.0
      }

    return PortGeometry(
      type = design.portType,
      crossSectionAreaCm2 = portAreaCm2,
      equivalentDiameterMm = eqDiamMm,
      slotWidthMm = slotWmm,
      slotHeightMm = slotHmm,
      roundDiameterMm = roundDmm,
      roundCount = roundCount,
      acousticLengthMm = acousticLengthMm,
      physicalLengthMm = physicalLengthMm,
      isFolded = isFolded,
      leg1LengthMm = leg1Mm,
      leg2LengthMm = leg2Mm,
      minRecommendedDiameterMm = minRecDiamMm,
      firstPipeResonanceHz = firstPipeResonanceHz,
      portDisplacementLiters = portDispLiters,
      fitsInsideBox = fitsInsideBox,
    )
  }

  private fun computeAcousticMetrics(
    driver: ThieleSmallParams,
    netVbLiters: Double,
    fbHz: Double,
    ql: Double,
    portAreaCm2: Double,
    powerWatts: Double,
  ): AcousticMetrics {
    val fs = driver.fsHz.coerceAtLeast(10.0)
    val qts = driver.qts.coerceIn(0.12, 1.2)
    val qes = driver.qes.coerceIn(0.12, 1.5)
    val qms = driver.qms.coerceIn(0.5, 15.0)
    val vasM3 = driver.vasLiters / 1000.0
    val sdM2 = (driver.sdCm2 / 10000.0).coerceAtLeast(0.001)
    val avM2 = (portAreaCm2 / 10000.0).coerceAtLeast(0.0005)
    val re = driver.reOhms.coerceAtLeast(0.5)
    val leH = driver.leMh / 1000.0

    val h = fbHz / fs
    val alpha = driver.vasLiters / netVbLiters

    // Reference Efficiency eta0 & 1W/1m sensitivity
    val eta0 =
      ((4.0 * PI * PI) / SPEED_OF_SOUND_MS.pow(3)) *
        ((fs.pow(3) * vasM3) / qes)
    val sensitivity1W1m = 112.1 + 10.0 * log10(eta0.coerceAtLeast(1e-7))
    val powerGainDb = 10.0 * log10(powerWatts)

    // Transfer function coefficients
    val a3 = (h / ql) + (1.0 / qts)
    val a2 = 1.0 + alpha + h * h + (h / (ql * qts))
    val a1 = (h * h / qts) + (h / ql)
    val a0 = h * h

    // Mechanical-only denominator coefficients for impedance
    val b3 = (h / ql) + (1.0 / qms)
    val b2 = 1.0 + alpha + h * h + (h / (ql * qms))
    val b1 = (h * h / qms) + (h / ql)
    val b0 = h * h

    // Peak DC excursion scale X_ref (meters)
    val xRefM =
      (1.0 / (2.0 * PI * sdM2 * SPEED_OF_SOUND_MS)) *
        sqrt((2.0 * powerWatts * vasM3) / (fs * qes * AIR_DENSITY_KGM3))
    val omegaS = 2.0 * PI * fs
    val portVelScale = (omegaS * sdM2 * xRefM) / avM2

    // Sample 120 logarithmically spaced points from 14 Hz to 250 Hz
    val numPoints = 120
    val fMin = 14.0
    val fMax = 250.0
    val rawPhases = DoubleArray(numPoints)
    val omegas = DoubleArray(numPoints)
    val freqs = DoubleArray(numPoints)
    val splRelArr = DoubleArray(numPoints)
    val excArr = DoubleArray(numPoints)
    val portVelArr = DoubleArray(numPoints)
    val impArr = DoubleArray(numPoints)

    for (i in 0 until numPoints) {
      val frac = i.toDouble() / (numPoints - 1)
      val f = fMin * (fMax / fMin).pow(frac)
      freqs[i] = f
      val omega = 2.0 * PI * f
      omegas[i] = omega
      val u = f / fs

      val dRe = u.pow(4) - a2 * u * u + a0
      val dIm = a1 * u - a3 * u.pow(3)
      val dMag = sqrt(dRe * dRe + dIm * dIm).coerceAtLeast(1e-9)

      // SPL Magnitude |G(ju)| = u^4 / |D(ju)|
      val magG = (u.pow(4) / dMag).coerceAtLeast(1e-6)
      splRelArr[i] = 20.0 * log10(magG)

      // Phase of G(ju) = -atan2(dIm, dRe) (numerator u^4 is real positive)
      rawPhases[i] = -atan2(dIm, dRe)

      // Cone Excursion: |( -u^2 + h^2 ) + j( h/ql * u )| / |D(ju)|
      val numXRe = -u * u + h * h
      val numXIm = (h / ql) * u
      val numXMag = sqrt(numXRe * numXRe + numXIm * numXIm)
      excArr[i] = (xRefM * (numXMag / dMag)) * 1000.0 // mm

      // Port Air Velocity: portVelScale * (h^2 * u) / |D(ju)|
      portVelArr[i] = portVelScale * ((h * h * u) / dMag)

      // Electrical Impedance Z(jw) = Re + jwLe + Re*(Qms/Qes)* numZ / denZ
      val zNumRe = -(h / ql) * u * u
      val zNumIm = u * (h * h - u * u)
      val zDenRe = u.pow(4) - b2 * u * u + b0
      val zDenIm = b1 * u - b3 * u.pow(3)
      val zDenMag2 = (zDenRe * zDenRe + zDenIm * zDenIm).coerceAtLeast(1e-12)
      val zScale = re * (qms / qes)
      val zMotRe = zScale * ((zNumRe * zDenRe + zNumIm * zDenIm) / zDenMag2)
      val zMotIm = zScale * ((zNumIm * zDenRe - zNumRe * zDenIm) / zDenMag2)
      val zTotRe = re + zMotRe
      val zTotIm = (omega * leH) + zMotIm
      impArr[i] = sqrt(zTotRe * zTotRe + zTotIm * zTotIm)
    }

    // Unwrap phase and compute Group Delay: -d(phase)/d(omega) in ms
    val unwrapped = DoubleArray(numPoints)
    unwrapped[0] = rawPhases[0]
    for (i in 1 until numPoints) {
      var diff = rawPhases[i] - rawPhases[i - 1]
      while (diff > PI) diff -= 2.0 * PI
      while (diff < -PI) diff += 2.0 * PI
      unwrapped[i] = unwrapped[i - 1] + diff
    }

    val curve = ArrayList<FrequencyPoint>(numPoints)
    var maxPeakDb = -99.0
    var peakExcursion = 0.0
    var peakExcursionFreq = 20.0
    var peakPortVel = 0.0
    var peakPortVelFreq = fbHz
    var peakGroupDelay = 0.0
    var minImp = Double.MAX_VALUE
    var maxAbsSpl = 0.0

    for (i in 0 until numPoints) {
      val gdSec =
        when (i) {
          0 -> -(unwrapped[1] - unwrapped[0]) / (omegas[1] - omegas[0])
          numPoints - 1 ->
            -(unwrapped[numPoints - 1] - unwrapped[numPoints - 2]) /
              (omegas[numPoints - 1] - omegas[numPoints - 2])
          else -> -(unwrapped[i + 1] - unwrapped[i - 1]) / (omegas[i + 1] - omegas[i - 1])
        }
      val gdMs = max(0.0, gdSec * 1000.0)
      val absSpl = sensitivity1W1m + powerGainDb + splRelArr[i]

      if (splRelArr[i] > maxPeakDb) maxPeakDb = splRelArr[i]
      if (absSpl > maxAbsSpl) maxAbsSpl = absSpl
      if (excArr[i] > peakExcursion) {
        peakExcursion = excArr[i]
        peakExcursionFreq = freqs[i]
      }
      if (portVelArr[i] > peakPortVel) {
        peakPortVel = portVelArr[i]
        peakPortVelFreq = freqs[i]
      }
      if (gdMs > peakGroupDelay) peakGroupDelay = gdMs
      if (impArr[i] < minImp) minImp = impArr[i]

      curve.add(
        FrequencyPoint(
          freqHz = freqs[i],
          splDb = splRelArr[i],
          splAbsoluteDb = absSpl,
          excursionMm = excArr[i],
          portVelocityMs = portVelArr[i],
          impedanceOhms = impArr[i],
          groupDelayMs = gdMs,
        )
      )
    }

    val f3 = findCutoffFreq(curve, -3.0)
    val f6 = findCutoffFreq(curve, -6.0)
    val f10 = findCutoffFreq(curve, -10.0)

    val ebp = driver.ebp
    val ebpGuidance =
      when {
        ebp >= 90.0 -> "Ideal for Vented (EBP ${ebp.toInt()})"
        ebp >= 50.0 -> "Versatile Vented / Sealed (EBP ${ebp.toInt()})"
        else -> "Low EBP (${ebp.toInt()}) — monitor ripple"
      }

    return AcousticMetrics(
      sensitivity1W1mDb = sensitivity1W1m,
      maxSplAtPowerDb = maxAbsSpl,
      f3Hz = f3,
      f6Hz = f6,
      f10Hz = f10,
      peakRippleDb = maxPeakDb,
      peakExcursionMm = peakExcursion,
      peakExcursionFreqHz = peakExcursionFreq,
      peakPortVelocityMs = peakPortVel,
      peakPortMach = peakPortVel / SPEED_OF_SOUND_MS,
      peakPortVelocityFreqHz = peakPortVelFreq,
      peakGroupDelayMs = peakGroupDelay,
      minImpedanceOhms = minImp,
      isChuffingRisk = peakPortVel > 20.0,
      isOverExcursionRisk = peakExcursion > driver.xmaxMm && peakExcursionFreq > (fbHz * 0.7),
      ebp = ebp,
      ebpGuidance = ebpGuidance,
      curve = curve,
    )
  }

  private fun findCutoffFreq(curve: List<FrequencyPoint>, targetDb: Double): Double {
    // Walk down from passband (index last down to 0) to find first crossing below targetDb
    for (i in curve.size - 1 downTo 1) {
      val curr = curve[i]
      val prev = curve[i - 1]
      if (curr.splDb >= targetDb && prev.splDb < targetDb) {
        val ratio = (targetDb - prev.splDb) / (curr.splDb - prev.splDb).coerceAtLeast(1e-6)
        return prev.freqHz + ratio * (curr.freqHz - prev.freqHz)
      }
    }
    return curve.first().freqHz
  }

  private fun buildCutSheet(
    driver: ThieleSmallParams,
    dim: CabinetDimensions,
    port: PortGeometry,
  ): List<CutSheetPanel> {
    val t = dim.wallThicknessMm
    val list = mutableListOf<CutSheetPanel>()
    // Standard butt-joint cabinet construction:
    // Top & Bottom span full external width & depth
    list.add(
      CutSheetPanel(
        name = "Top & Bottom Panels",
        quantity = 2,
        widthMm = dim.externalWidthMm,
        heightMm = dim.externalDepthMm,
        thicknessMm = t,
        notes = "Full outer footprint",
      )
    )
    // Left & Right sides fit between Top & Bottom, full external depth
    list.add(
      CutSheetPanel(
        name = "Left & Right Side Walls",
        quantity = 2,
        widthMm = dim.externalDepthMm,
        heightMm = dim.internalHeightMm,
        thicknessMm = t,
        notes = "Fits between top & bottom",
      )
    )
    // Front & Back fit inside Top/Bottom and Left/Right
    val frontNotes =
      if (port.type == PortType.SLOT) {
        "Cutout Ø${driver.cutoutDiameterMm.toInt()} mm + Slot ${port.slotWidthMm.toInt()}×${port.slotHeightMm.toInt()} mm"
      } else {
        "Cutout Ø${driver.cutoutDiameterMm.toInt()} mm + ${port.roundCount}× Port Ø${port.roundDiameterMm.toInt()} mm"
      }
    list.add(
      CutSheetPanel(
        name = "Front Baffle",
        quantity = 1,
        widthMm = dim.internalWidthMm,
        heightMm = dim.internalHeightMm,
        thicknessMm = t,
        notes = frontNotes,
      )
    )
    list.add(
      CutSheetPanel(
        name = "Rear Panel",
        quantity = 1,
        widthMm = dim.internalWidthMm,
        heightMm = dim.internalHeightMm,
        thicknessMm = t,
        notes = "Binding post / terminal cup cutout",
      )
    )
    if (port.type == PortType.SLOT) {
      if (port.isFolded) {
        list.add(
          CutSheetPanel(
            name = "Port Divider (Horizontal Leg 1)",
            quantity = 1,
            widthMm = port.slotWidthMm,
            heightMm = (port.leg1LengthMm - t).coerceAtLeast(20.0),
            thicknessMm = t,
            notes = "Mounted ${port.slotHeightMm.toInt()} mm above bottom",
          )
        )
        list.add(
          CutSheetPanel(
            name = "Port Fold Wall (Vertical Leg 2)",
            quantity = 1,
            widthMm = port.slotWidthMm,
            heightMm = port.leg2LengthMm,
            thicknessMm = t,
            notes = "90° fold spaced ${port.slotHeightMm.toInt()} mm from rear",
          )
        )
      } else {
        list.add(
          CutSheetPanel(
            name = "Slot Port Shelf Wall",
            quantity = 1,
            widthMm = port.slotWidthMm,
            heightMm = (port.physicalLengthMm - t).coerceAtLeast(15.0),
            thicknessMm = t,
            notes = "Flush to front baffle, ${port.slotHeightMm.toInt()} mm gap",
          )
        )
      }
    } else {
      list.add(
        CutSheetPanel(
          name = "Flared Port Tube(s)",
          quantity = port.roundCount,
          widthMm = port.roundDiameterMm,
          heightMm = port.physicalLengthMm,
          thicknessMm = 4.0,
          notes = "ABS/PVC tube Ø${port.roundDiameterMm.toInt()} mm × L ${port.physicalLengthMm.toInt()} mm",
        )
      )
    }
    return list
  }

  private fun buildWarnings(
    driver: ThieleSmallParams,
    dim: CabinetDimensions,
    port: PortGeometry,
    metrics: AcousticMetrics,
    fbHz: Double,
  ): List<String> {
    val warnings = mutableListOf<String>()
    val minBaffleW = driver.outerDiameterMm + 12.0
    val portH = if (port.type == PortType.SLOT) port.slotHeightMm else port.roundDiameterMm
    val minBaffleH = driver.outerDiameterMm + portH + 16.0
    if (dim.internalWidthMm < minBaffleW || dim.internalHeightMm < minBaffleH) {
      warnings.add(
        "Front baffle (${dim.internalWidthMm.toInt()}×${dim.internalHeightMm.toInt()} mm internal) is tight for driver Ø${driver.outerDiameterMm.toInt()} mm + port."
      )
    }
    if (!port.fitsInsideBox) {
      warnings.add(
        "Port length (${port.physicalLengthMm.toInt()} mm) exceeds available internal depth/height. Reduce port area or raise tuning."
      )
    }
    if (metrics.isChuffingRisk) {
      warnings.add(
        "High port velocity (${String.format("%.1f", metrics.peakPortVelocityMs)} m/s) near ${metrics.peakPortVelocityFreqHz.toInt()} Hz — risk of port chuffing. Increase port area."
      )
    }
    if (metrics.isOverExcursionRisk) {
      warnings.add(
        "Cone excursion (${String.format("%.1f", metrics.peakExcursionMm)} mm) exceeds Xmax (${driver.xmaxMm} mm) above tuning. Apply a subsonic HPF at ${(fbHz * 0.78).toInt()} Hz."
      )
    }
    if (driver.mountingDepthMm > dim.internalDepthMm - 25.0) {
      warnings.add(
        "Tight magnet clearance: driver depth (${driver.mountingDepthMm.toInt()} mm) is close to internal depth (${dim.internalDepthMm.toInt()} mm)."
      )
    }
    if (port.firstPipeResonanceHz < 300.0) {
      warnings.add(
        "Port pipe resonance at ${port.firstPipeResonanceHz.toInt()} Hz — keep crossover below ${(port.firstPipeResonanceHz * 0.5).toInt()} Hz."
      )
    }
    return warnings
  }

  private fun round1(v: Double): Double = kotlin.math.round(v * 10.0) / 10.0
}
