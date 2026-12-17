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
import com.example.model.DimensionMode
import com.example.model.DriverPreset
import com.example.model.EnclosureDesignParams
import com.example.model.PortType
import com.example.model.SavedCabinetDesign
import com.example.model.ThieleSmallParams
import com.example.model.UnitSystem
import com.example.model.ViewMode3D
import com.example.storage.DesignFileStore
import java.io.File
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.round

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
  val savedDesigns: List<SavedCabinetDesign> = emptyList(),
  val storageFileName: String = DesignFileStore.FILE_NAME,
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
      val base =
        EnclosureDesignParams(
          alignment = AlignmentType.QB3_B4,
          dimensionMode = DimensionMode.BY_VOLUME,
          netVolumeLiters = vb,
          tuningFreqHz = fb,
          portType = PortType.SLOT,
          slotPortHeightMm = 38.0,
          roundPortDiameterMm = 102.0,
          inputPowerWatts = driver.peWatts * 0.7,
        )
      val initialComputed = ThieleSmallEngine.compute(driver, base)
      return base.copy(
        manualWidthMm = round(initialComputed.dimensions.externalWidthMm),
        manualHeightMm = round(initialComputed.dimensions.externalHeightMm),
        manualDepthMm = round(initialComputed.dimensions.externalDepthMm),
      )
    }
  }
}

class CadViewModel : ViewModel() {

  private val _uiState = MutableStateFlow(CadUiState())
  val uiState: StateFlow<CadUiState> = _uiState.asStateFlow()

  private var fileStore: DesignFileStore? = null

  fun initStorage(filesDir: File) {
    if (fileStore != null) return
    val store = DesignFileStore(filesDir)
    fileStore = store
    val loaded = store.loadAll()
    _uiState.update { it.copy(savedDesigns = loaded, storageFileName = store.storageFile.name) }
  }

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
          dimensionMode = DimensionMode.BY_VOLUME,
          netVolumeLiters = vb,
          tuningFreqHz = fb,
          slotPortHeightMm = recommendedSlotH,
          roundPortDiameterMm = recommendedRoundD,
          inputPowerWatts = (driver.peWatts * 0.75).coerceAtLeast(50.0),
        )
      val computed = ThieleSmallEngine.compute(driver, newDesign)
      val syncedDesign =
        newDesign.copy(
          manualWidthMm = round(computed.dimensions.externalWidthMm),
          manualHeightMm = round(computed.dimensions.externalHeightMm),
          manualDepthMm = round(computed.dimensions.externalDepthMm),
        )
      state.copy(
        selectedPresetId = preset.id,
        driver = driver,
        design = syncedDesign,
        computed = computed,
        inspectedFreqHz = fb,
      )
    }
  }

  fun updateDriver(transform: (ThieleSmallParams) -> ThieleSmallParams) {
    _uiState.update { state ->
      val updatedDriver = transform(state.driver)
      val updatedDesign =
        if (
          state.design.alignment != AlignmentType.CUSTOM &&
            state.design.dimensionMode == DimensionMode.BY_VOLUME
        ) {
          val (vb, fb) = ThieleSmallEngine.solveAlignment(updatedDriver, state.design.alignment)
          state.design.copy(netVolumeLiters = vb, tuningFreqHz = fb)
        } else {
          state.design
        }
      val computed = ThieleSmallEngine.compute(updatedDriver, updatedDesign)
      val syncedDesign =
        if (updatedDesign.dimensionMode == DimensionMode.BY_VOLUME) {
          updatedDesign.copy(
            manualWidthMm = round(computed.dimensions.externalWidthMm),
            manualHeightMm = round(computed.dimensions.externalHeightMm),
            manualDepthMm = round(computed.dimensions.externalDepthMm),
          )
        } else {
          updatedDesign.copy(netVolumeLiters = computed.dimensions.netVolumeLiters)
        }
      state.copy(
        selectedPresetId = "custom",
        driver = updatedDriver,
        design = syncedDesign,
        computed = computed,
      )
    }
  }

  fun importParsedDriver(params: ThieleSmallParams) {
    updateDriver { params }
  }

  fun applyAlignment(alignment: AlignmentType) {
    _uiState.update { state ->
      val newDesign =
        if (alignment == AlignmentType.CUSTOM) {
          state.design.copy(alignment = AlignmentType.CUSTOM)
        } else {
          val (vb, fb) = ThieleSmallEngine.solveAlignment(state.driver, alignment)
          state.design.copy(
            alignment = alignment,
            dimensionMode = DimensionMode.BY_VOLUME,
            netVolumeLiters = vb,
            tuningFreqHz = fb,
          )
        }
      val computed = ThieleSmallEngine.compute(state.driver, newDesign)
      val syncedDesign =
        if (newDesign.dimensionMode == DimensionMode.BY_VOLUME) {
          newDesign.copy(
            manualWidthMm = round(computed.dimensions.externalWidthMm),
            manualHeightMm = round(computed.dimensions.externalHeightMm),
            manualDepthMm = round(computed.dimensions.externalDepthMm),
          )
        } else {
          newDesign
        }
      state.copy(
        design = syncedDesign,
        computed = computed,
        inspectedFreqHz = syncedDesign.tuningFreqHz,
      )
    }
  }

  fun setDimensionMode(mode: DimensionMode) {
    _uiState.update { state ->
      val dim = state.computed.dimensions
      val updated =
        if (mode == DimensionMode.MANUAL_DIMENSIONS) {
          state.design.copy(
            dimensionMode = mode,
            alignment = AlignmentType.CUSTOM,
            manualWidthMm = round(dim.externalWidthMm),
            manualHeightMm = round(dim.externalHeightMm),
            manualDepthMm = round(dim.externalDepthMm),
          )
        } else {
          state.design.copy(
            dimensionMode = mode,
            netVolumeLiters = round(dim.netVolumeLiters * 10.0) / 10.0,
          )
        }
      state.copy(
        design = updated,
        computed = ThieleSmallEngine.compute(state.driver, updated),
      )
    }
  }

  fun updateManualDimensions(
    widthMm: Double = _uiState.value.design.manualWidthMm,
    heightMm: Double = _uiState.value.design.manualHeightMm,
    depthMm: Double = _uiState.value.design.manualDepthMm,
  ) {
    _uiState.update { state ->
      val raw =
        state.design.copy(
          dimensionMode = DimensionMode.MANUAL_DIMENSIONS,
          alignment = AlignmentType.CUSTOM,
          manualWidthMm = widthMm,
          manualHeightMm = heightMm,
          manualDepthMm = depthMm,
        )
      val computed = ThieleSmallEngine.compute(state.driver, raw)
      val synced = raw.copy(netVolumeLiters = computed.dimensions.netVolumeLiters)
      state.copy(design = synced, computed = computed)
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
      val computed = ThieleSmallEngine.compute(state.driver, finalDesign)
      val syncedDesign =
        if (finalDesign.dimensionMode == DimensionMode.BY_VOLUME) {
          finalDesign.copy(
            manualWidthMm = round(computed.dimensions.externalWidthMm),
            manualHeightMm = round(computed.dimensions.externalHeightMm),
            manualDepthMm = round(computed.dimensions.externalDepthMm),
          )
        } else {
          finalDesign.copy(netVolumeLiters = computed.dimensions.netVolumeLiters)
        }
      state.copy(
        design = syncedDesign,
        computed = computed,
      )
    }
  }

  fun setPortType(portType: PortType) = updateDesign(false) { it.copy(portType = portType) }

  fun setAspectPreset(preset: AspectPreset) = updateDesign(false) { it.copy(aspectPreset = preset) }

  fun setDamping(damping: BoxDamping) = updateDesign(false) { it.copy(damping = damping) }

  fun saveCurrentDesign(name: String): SavedCabinetDesign {
    val state = _uiState.value
    val cleanName = name.trim().ifEmpty { "${state.driver.name} (${state.computed.dimensions.netVolumeLiters.toInt()}L)" }
    val entry =
      SavedCabinetDesign(
        id = UUID.randomUUID().toString(),
        name = cleanName,
        savedAtEpochMs = System.currentTimeMillis(),
        driver = state.driver,
        design = state.design,
      )
    val updatedList = fileStore?.saveDesign(entry) ?: (listOf(entry) + state.savedDesigns)
    _uiState.update { it.copy(savedDesigns = updatedList) }
    return entry
  }

  fun loadSavedDesign(entry: SavedCabinetDesign) {
    val computed = ThieleSmallEngine.compute(entry.driver, entry.design)
    _uiState.update { state ->
      state.copy(
        selectedPresetId = "custom",
        driver = entry.driver,
        design = entry.design,
        computed = computed,
        inspectedFreqHz = entry.design.tuningFreqHz,
      )
    }
  }

  fun deleteSavedDesign(id: String) {
    val updatedList =
      fileStore?.deleteDesign(id) ?: _uiState.value.savedDesigns.filterNot { it.id == id }
    _uiState.update { it.copy(savedDesigns = updatedList) }
  }

  fun serializeCurrentDesignForExport(name: String): String {
    val state = _uiState.value
    val entry =
      SavedCabinetDesign(
        id = UUID.randomUUID().toString(),
        name = name.trim().ifEmpty { state.driver.name },
        savedAtEpochMs = System.currentTimeMillis(),
        driver = state.driver,
        design = state.design,
      )
    return fileStore?.serializeSingleDesign(entry) ?: ""
  }

  fun serializeSavedDesignForExport(entry: SavedCabinetDesign): String {
    return fileStore?.serializeSingleDesign(entry) ?: ""
  }

  fun importDesignJson(rawJson: String): Int {
    val store = fileStore ?: return 0
    val imported = store.parseDesignsJson(rawJson)
    if (imported.isEmpty()) return 0
    val updated = store.importFromJson(rawJson)
    _uiState.update { it.copy(savedDesigns = updated) }
    loadSavedDesign(imported.first())
    return imported.size
  }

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
