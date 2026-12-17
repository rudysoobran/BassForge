package com.example.engine

import com.example.model.UnitSystem
import java.util.Locale

object Formatters {
  const val MM_PER_INCH = 25.4
  const val LITERS_PER_CUFT = 28.3168466
  const val CM2_PER_IN2 = 6.4516
  const val CM3_PER_IN3 = 16.387064
  private const val MS_TO_MPH = 2.23693629
  private const val KG_TO_LB = 2.20462262

  fun length(mm: Double, unit: UnitSystem, decimals: Int = 1): String {
    return when (unit) {
      UnitSystem.METRIC -> "${fmt(mm, if (decimals > 0 && mm < 100) 1 else 0)} mm"
      UnitSystem.IMPERIAL -> "${fmt(mm / MM_PER_INCH, 2)} in"
    }
  }

  fun lengthShort(mm: Double, unit: UnitSystem): String {
    return when (unit) {
      UnitSystem.METRIC -> "${fmt(mm, 0)}mm"
      UnitSystem.IMPERIAL -> "${fmt(mm / MM_PER_INCH, 1)}\""
    }
  }

  fun volume(liters: Double, unit: UnitSystem): String {
    return when (unit) {
      UnitSystem.METRIC -> "${fmt(liters, 1)} L"
      UnitSystem.IMPERIAL -> "${fmt(liters / LITERS_PER_CUFT, 2)} ft³"
    }
  }

  fun area(cm2: Double, unit: UnitSystem): String {
    return when (unit) {
      UnitSystem.METRIC -> "${fmt(cm2, 0)} cm²"
      UnitSystem.IMPERIAL -> "${fmt(cm2 / CM2_PER_IN2, 1)} in²"
    }
  }

  fun displacementVolume(cm3: Double, unit: UnitSystem): String {
    return when (unit) {
      UnitSystem.METRIC -> "${fmt(cm3, 0)} cm³"
      UnitSystem.IMPERIAL -> "${fmt(cm3 / CM3_PER_IN3, 1)} in³"
    }
  }

  fun velocity(ms: Double, unit: UnitSystem): String {
    return when (unit) {
      UnitSystem.METRIC -> "${fmt(ms, 1)} m/s"
      UnitSystem.IMPERIAL -> "${fmt(ms * MS_TO_MPH, 1)} mph"
    }
  }

  fun weight(kg: Double, unit: UnitSystem): String {
    return when (unit) {
      UnitSystem.METRIC -> "${fmt(kg, 1)} kg"
      UnitSystem.IMPERIAL -> "${fmt(kg * KG_TO_LB, 1)} lb"
    }
  }

  fun mmToDisplay(mm: Double, unit: UnitSystem): Double =
    if (unit == UnitSystem.METRIC) mm else mm / MM_PER_INCH

  fun displayToMm(display: Double, unit: UnitSystem): Double =
    if (unit == UnitSystem.METRIC) display else display * MM_PER_INCH

  fun litersToDisplay(liters: Double, unit: UnitSystem): Double =
    if (unit == UnitSystem.METRIC) liters else liters / LITERS_PER_CUFT

  fun displayToLiters(display: Double, unit: UnitSystem): Double =
    if (unit == UnitSystem.METRIC) display else display * LITERS_PER_CUFT

  fun cm2ToDisplay(cm2: Double, unit: UnitSystem): Double =
    if (unit == UnitSystem.METRIC) cm2 else cm2 / CM2_PER_IN2

  fun displayToCm2(display: Double, unit: UnitSystem): Double =
    if (unit == UnitSystem.METRIC) display else display * CM2_PER_IN2

  fun fmt(value: Double, decimals: Int = 1): String {
    return String.format(Locale.US, "%.${decimals}f", value)
  }
}
