package com.example.model

enum class UnitSystem(val label: String) {
  METRIC("Metric"),
  IMPERIAL("Imperial"),
}

enum class PortType(val label: String) {
  SLOT("Slot Vent"),
  ROUND("Round Tube"),
}

enum class AlignmentType(val label: String, val subtitle: String) {
  QB3_B4("QB3 / B4", "Maximally flat studio response"),
  EBS("EBS", "Extended deep bass shelf"),
  BOOM("SPL Punch", "Chebyshev +2 dB low-end emphasis"),
  CUSTOM("Custom", "Manual Vb & Fb tuning"),
}

enum class AspectPreset(
  val label: String,
  val widthRatio: Float,
  val heightRatio: Float,
  val depthRatio: Float,
) {
  GOLDEN("Golden 1:1.62:0.62", 1.0f, 1.618f, 0.618f * 1.35f),
  STUDIO("Monitor 1:1.45:1.1", 1.0f, 1.45f, 1.10f),
  SUB_CUBE("Sub Cube 1:1.05:1.15", 1.0f, 1.05f, 1.15f),
  TOWER("Tower 1:2.2:1.1", 1.0f, 2.20f, 1.10f),
  WEDGE("Low Profile 1.5:1:1.2", 1.5f, 1.0f, 1.20f),
}

enum class BoxDamping(val label: String, val ql: Double) {
  BARE("Unlined (QL=15)", 15.0),
  STANDARD("Polyfill Walls (QL=7)", 7.0),
  HEAVY("Dense Damping (QL=4.5)", 4.5),
}

enum class ViewMode3D(val label: String) {
  XRAY("X-Ray"),
  CUTAWAY("Cutaway"),
  SOLID("Solid"),
  WIREFRAME("Wire"),
}

enum class CameraPreset(val label: String, val yawDeg: Float, val pitchDeg: Float) {
  ISO("ISO", -34f, 22f),
  FRONT("Front", 0f, 0f),
  SIDE("Side", -90f, 0f),
  TOP("Top", 0f, 82f),
}

enum class ChartMetric(val label: String, val unit: String) {
  SPL("SPL Response", "dB"),
  EXCURSION("Cone Excursion", "mm"),
  PORT_VELOCITY("Port Velocity", "m/s"),
  IMPEDANCE("Impedance", "Ω"),
  GROUP_DELAY("Group Delay", "ms"),
}

data class ThieleSmallParams(
  val name: String,
  val nominalDiameterInches: Double,
  val cutoutDiameterMm: Double,
  val outerDiameterMm: Double,
  val mountingDepthMm: Double,
  val driverDisplacementL: Double,
  val fsHz: Double,
  val qts: Double,
  val qes: Double,
  val qms: Double,
  val vasLiters: Double,
  val sdCm2: Double,
  val xmaxMm: Double,
  val peWatts: Double,
  val reOhms: Double,
  val leMh: Double,
  val zNomOhms: Double,
) {
  val ebp: Double
    get() = if (qes > 0.0) fsHz / qes else 0.0

  val vdCm3: Double
    get() = sdCm2 * xmaxMm * 0.1
}

data class DriverPreset(
  val id: String,
  val category: String,
  val params: ThieleSmallParams,
)

enum class DimensionMode(val label: String) {
  BY_VOLUME("Target Volume"),
  MANUAL_DIMENSIONS("Manual W×H×D"),
}

data class EnclosureDesignParams(
  val alignment: AlignmentType = AlignmentType.QB3_B4,
  val dimensionMode: DimensionMode = DimensionMode.BY_VOLUME,
  val netVolumeLiters: Double = 48.0,
  val manualWidthMm: Double = 360.0,
  val manualHeightMm: Double = 510.0,
  val manualDepthMm: Double = 395.0,
  val tuningFreqHz: Double = 33.0,
  val portType: PortType = PortType.SLOT,
  val roundPortDiameterMm: Double = 102.0,
  val roundPortCount: Int = 1,
  val slotPortHeightMm: Double = 42.0,
  val slotPortWidthRatio: Double = 1.0, // fraction of internal width (up to 1.0)
  val wallThicknessMm: Double = 19.0,
  val aspectPreset: AspectPreset = AspectPreset.STUDIO,
  val damping: BoxDamping = BoxDamping.STANDARD,
  val bracingPercent: Double = 4.0,
  val inputPowerWatts: Double = 250.0,
)

data class SavedCabinetDesign(
  val id: String,
  val name: String,
  val savedAtEpochMs: Long,
  val driver: ThieleSmallParams,
  val design: EnclosureDesignParams,
)

data class PortGeometry(
  val type: PortType,
  val crossSectionAreaCm2: Double,
  val equivalentDiameterMm: Double,
  val slotWidthMm: Double,
  val slotHeightMm: Double,
  val roundDiameterMm: Double,
  val roundCount: Int,
  val acousticLengthMm: Double,
  val physicalLengthMm: Double,
  val isFolded: Boolean,
  val leg1LengthMm: Double,
  val leg2LengthMm: Double,
  val minRecommendedDiameterMm: Double,
  val firstPipeResonanceHz: Double,
  val portDisplacementLiters: Double,
  val fitsInsideBox: Boolean,
)

data class CabinetDimensions(
  val internalWidthMm: Double,
  val internalHeightMm: Double,
  val internalDepthMm: Double,
  val externalWidthMm: Double,
  val externalHeightMm: Double,
  val externalDepthMm: Double,
  val netVolumeLiters: Double,
  val driverDisplacementLiters: Double,
  val bracingDisplacementLiters: Double,
  val portDisplacementLiters: Double,
  val grossVolumeLiters: Double,
  val wallThicknessMm: Double,
  val surfaceAreaM2: Double,
  val approxWeightKg: Double,
)

data class CutSheetPanel(
  val name: String,
  val quantity: Int,
  val widthMm: Double,
  val heightMm: Double,
  val thicknessMm: Double,
  val notes: String,
)

data class FrequencyPoint(
  val freqHz: Double,
  val splDb: Double, // normalized relative to passband (0 dB)
  val splAbsoluteDb: Double, // at inputPowerWatts, 1m
  val excursionMm: Double,
  val portVelocityMs: Double,
  val impedanceOhms: Double,
  val groupDelayMs: Double,
)

data class AcousticMetrics(
  val sensitivity1W1mDb: Double,
  val maxSplAtPowerDb: Double,
  val f3Hz: Double,
  val f6Hz: Double,
  val f10Hz: Double,
  val peakRippleDb: Double,
  val peakExcursionMm: Double,
  val peakExcursionFreqHz: Double,
  val peakPortVelocityMs: Double,
  val peakPortMach: Double,
  val peakPortVelocityFreqHz: Double,
  val peakGroupDelayMs: Double,
  val minImpedanceOhms: Double,
  val isChuffingRisk: Boolean,
  val isOverExcursionRisk: Boolean,
  val ebp: Double,
  val ebpGuidance: String,
  val curve: List<FrequencyPoint>,
)

data class ComputedEnclosure(
  val dimensions: CabinetDimensions,
  val port: PortGeometry,
  val metrics: AcousticMetrics,
  val cutSheet: List<CutSheetPanel>,
  val warnings: List<String>,
)
