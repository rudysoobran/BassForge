package com.example.viewmodel

import androidx.lifecycle.ViewModel
import com.example.engine.DriverPresets
import com.example.engine.ThieleSmallEngine
import com.example.model.AlignmentType
import com.example.model.AspectPreset
import com.example.model.BoxDamping
import com.example.model.CameraPreset
import com.example.model.ChartMetric
import com.example.model.ComputedEnclosure
import com.example.model.DriverPreset
import com.example.model.EnclosureDesignParams
import com.example.model.PortType
import com.example.model.ThieleSmallParams
import com.example.model.UnitSystem
import com.example.model.ViewMode3D
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class AppTab(val label: String) {
  MODEL_3D("3D Model"),
  DRIVER_TS("Driver T/S"),
  ACOUSTICS("Acoustics"),
  CUT_SHEET("Cut Sheet"),
}

data class CadUiState(
  val selectedTab: AppTab = AppTab.MODEL_3D,
  val unitSystem: UnitSystem = UnitSystem.METRIC,
  val selectedPresetId: String = DriverPresets.all.first().id,
  val presets: List<DriverPreset> = DriverPresets.all,
  val driver: ThieleSmallParams = DriverPresets.all.first().params,
  val design: EnclosureDesignParams = initialDesignFor(DriverPresets.all.first().params),
  val computed: ComputedEnclosure =
    ThieleSmallEngine.compute(
      DriverPresets.all.first().params,
      initialDesignFor(DriverPresets.all.first().params),
    ),
  val viewMode3D: ViewMode3D = ViewMode3D.XRAY,
  val showDimensions3D: Boolean = true,
  val isAcousticPulseActive: Boolean = true,
  val cameraYawDeg: Float = CameraPreset.ISO.yawDeg,
  val cameraPitchDeg: Float = CameraPreset.ISO.pitchDeg,
  val cameraZoom: Float = 1.0f,
  val selectedChartMetric: ChartMetric = ChartMetric.SPL,
  val inspectedFreqHz: Double = 35.0,
) {
  companion object {
    private fun initialDesignFor(driver: ThieleSmallParams): EnclosureDesignParams {
      val (vb, fb) = ThieleSmallEngine.solveAlignment(driver, AlignmentType.QB3_B4)
      return EnclosureDesignParams(
        alignment = AlignmentType.QB3_B4,
        netVolumeLiters = vb,
        tuningFreqHz = fb,
        portType = PortType.SLOT,
        slotPortHeightMm = 38.0,
        roundPortDiameterMm = 102.0,
        inputPowerWatts = driver.peWatts * 0.7,
      )
    }
  }
}

class CadViewModel : ViewModel() {

  private val _uiState = MutableStateFlow(CadUiState())
  val uiState: StateFlow<CadUiState> = _uiState.asStateFlow()

  fun selectTab(tab: AppTab) {
    _uiState.update { it.copy(selectedTab = tab) }
  }

  fun toggleUnitSystem() {
    _uiState.update {
      val next =
        if (it.unitSystem == UnitSystem.METRIC) UnitSystem.IMPERIAL else UnitSystem.METRIC
      it.copy(unitSystem = next)
    }
  }

  fun setUnitSystem(unitSystem: UnitSystem) {
    _uiState.update { it.copy(unitSystem = unitSystem) }
  }

  fun selectDriverPreset(preset: DriverPreset) {
    _uiState.update { state ->
      val driver = preset.params
      val alignment =
        if (state.design.alignment == AlignmentType.CUSTOM) AlignmentType.QB3_B4
        else state.design.alignment
      val (vb, fb) = ThieleSmallEngine.solveAlignment(driver, alignment)
      val recommendedSlotH = (driver.nominalDiameterInches * 3.6).coerceIn(24.0, 68.0)
      val recommendedRoundD = (driver.nominalDiameterInches * 9.5).coerceIn(50.0, 160.0)
      val newDesign =
        state.design.copy(
          alignment = alignment,
          netVolumeLiters = vb,
          tuningFreqHz = fb,
          slotPortHeightMm = recommendedSlotH,
          roundPortDiameterMm = recommendedRoundD,
          inputPowerWatts = (driver.peWatts * 0.75).coerceAtLeast(50.0),
        )
      state.copy(
        selectedPresetId = preset.id,
        driver = driver,
        design = newDesign,
        computed = ThieleSmallEngine.compute(driver, newDesign),
        inspectedFreqHz = fb,
      )
    }
  }

  fun updateDriver(transform: (ThieleSmallParams) -> ThieleSmallParams) {
    _uiState.update { state ->
      val updatedDriver = transform(state.driver)
      val updatedDesign =
        if (state.design.alignment != AlignmentType.CUSTOM) {
          val (vb, fb) = ThieleSmallEngine.solveAlignment(updatedDriver, state.design.alignment)
          state.design.copy(netVolumeLiters = vb, tuningFreqHz = fb)
        } else {
          state.design
        }
      state.copy(
        selectedPresetId = "custom",
        driver = updatedDriver,
        design = updatedDesign,
        computed = ThieleSmallEngine.compute(updatedDriver, updatedDesign),
      )
    }
  }

  fun applyAlignment(alignment: AlignmentType) {
    _uiState.update { state ->
      val newDesign =
        if (alignment == AlignmentType.CUSTOM) {
          state.design.copy(alignment = AlignmentType.CUSTOM)
        } else {
          val (vb, fb) = ThieleSmallEngine.solveAlignment(state.driver, alignment)
          state.design.copy(alignment = alignment, netVolumeLiters = vb, tuningFreqHz = fb)
        }
      state.copy(
        design = newDesign,
        computed = ThieleSmallEngine.compute(state.driver, newDesign),
        inspectedFreqHz = newDesign.tuningFreqHz,
      )
    }
  }

  fun updateDesign(
    switchToCustomIfVolumeOrTuning: Boolean = true,
    transform: (EnclosureDesignParams) -> EnclosureDesignParams,
  ) {
    _uiState.update { state ->
      val raw = transform(state.design)
      val finalDesign =
        if (
          switchToCustomIfVolumeOrTuning &&
            (raw.netVolumeLiters != state.design.netVolumeLiters ||
              raw.tuningFreqHz != state.design.tuningFreqHz)
        ) {
          raw.copy(alignment = AlignmentType.CUSTOM)
        } else {
          raw
        }
      state.copy(
        design = finalDesign,
        computed = ThieleSmallEngine.compute(state.driver, finalDesign),
      )
    }
  }

  fun setPortType(portType: PortType) = updateDesign(false) { it.copy(portType = portType) }

  fun setAspectPreset(preset: AspectPreset) = updateDesign(false) { it.copy(aspectPreset = preset) }

  fun setDamping(damping: BoxDamping) = updateDesign(false) { it.copy(damping = damping) }

  fun setViewMode3D(mode: ViewMode3D) {
    _uiState.update { it.copy(viewMode3D = mode) }
  }

  fun toggleDimensions3D() {
    _uiState.update { it.copy(showDimensions3D = !it.showDimensions3D) }
  }

  fun toggleAcousticPulse() {
    _uiState.update { it.copy(isAcousticPulseActive = !it.isAcousticPulseActive) }
  }

  fun orbitCamera(deltaYawDeg: Float, deltaPitchDeg: Float) {
    _uiState.update {
      it.copy(
        cameraYawDeg = (it.cameraYawDeg + deltaYawDeg) % 360f,
        cameraPitchDeg = (it.cameraPitchDeg + deltaPitchDeg).coerceIn(-85f, 85f),
      )
    }
  }

  fun zoomCamera(zoomFactor: Float) {
    _uiState.update {
      it.copy(cameraZoom = (it.cameraZoom * zoomFactor).coerceIn(0.55f, 2.2f))
    }
  }

  fun applyCameraPreset(preset: CameraPreset) {
    _uiState.update {
      it.copy(
        cameraYawDeg = preset.yawDeg,
        cameraPitchDeg = preset.pitchDeg,
        cameraZoom = 1.0f,
      )
    }
  }

  fun selectChartMetric(metric: ChartMetric) {
    _uiState.update { it.copy(selectedChartMetric = metric) }
  }

  fun setInspectedFrequency(freqHz: Double) {
    _uiState.update { it.copy(inspectedFreqHz = freqHz.coerceIn(14.0, 250.0)) }
  }
}
