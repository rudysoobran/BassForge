package com.example

import com.example.model.DimensionMode
import com.example.model.UnitSystem
import com.example.viewmodel.CadViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CadViewModelTest {

  @Test
  fun manualDimensionsUpdateNetVolumeAndAcousticResponse() {
    val vm = CadViewModel()
    vm.setDimensionMode(DimensionMode.MANUAL_DIMENSIONS)
    val beforeVb = vm.uiState.value.computed.dimensions.netVolumeLiters
    val beforeF3 = vm.uiState.value.computed.metrics.f3Hz

    vm.updateManualDimensions(widthMm = 560.0, heightMm = 720.0, depthMm = 560.0)

    val state = vm.uiState.value
    assertEquals(DimensionMode.MANUAL_DIMENSIONS, state.design.dimensionMode)
    assertEquals(560.0, state.computed.dimensions.externalWidthMm, 0.01)
    assertEquals(720.0, state.computed.dimensions.externalHeightMm, 0.01)
    assertEquals(560.0, state.computed.dimensions.externalDepthMm, 0.01)
    assertTrue("Larger manual dimensions increase net Vb", state.computed.dimensions.netVolumeLiters > beforeVb)
    assertTrue("Acoustic F3 updates with manual dimensions", state.computed.metrics.f3Hz != beforeF3)
  }

  @Test
  fun saveLoadAndDeleteCustomDesignRestoresState() {
    val vm = CadViewModel()
    vm.setUnitSystem(UnitSystem.IMPERIAL)
    vm.updateManualDimensions(widthMm = 410.0, heightMm = 560.0, depthMm = 430.0)
    vm.updateDesign { it.copy(tuningFreqHz = 29.5) }

    val saved = vm.saveCurrentDesign("My 10in Custom")
    assertEquals(1, vm.uiState.value.savedDesigns.size)

    // Mutate state away from saved design
    vm.updateManualDimensions(widthMm = 300.0, heightMm = 380.0, depthMm = 300.0)
    assertEquals(300.0, vm.uiState.value.computed.dimensions.externalWidthMm, 0.01)

    // Load back saved design
    vm.loadSavedDesign(saved)
    assertEquals(410.0, vm.uiState.value.computed.dimensions.externalWidthMm, 0.01)
    assertEquals(29.5, vm.uiState.value.design.tuningFreqHz, 0.01)

    // Delete saved design
    vm.deleteSavedDesign(saved.id)
    assertEquals(0, vm.uiState.value.savedDesigns.size)
  }
}
