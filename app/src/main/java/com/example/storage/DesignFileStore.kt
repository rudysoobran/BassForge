package com.example.storage

import com.example.model.AlignmentType
import com.example.model.AspectPreset
import com.example.model.BoxDamping
import com.example.model.DimensionMode
import com.example.model.EnclosureDesignParams
import com.example.model.PortType
import com.example.model.SavedCabinetDesign
import com.example.model.ThieleSmallParams
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

class DesignFileStore(private val filesDir: File) {

  val storageFile: File
    get() = File(filesDir, FILE_NAME)

  fun loadAll(): List<SavedCabinetDesign> {
    val file = storageFile
    if (!file.exists()) return emptyList()
    return runCatching {
      val content = file.readText(Charsets.UTF_8)
      parseDesignsJson(content)
    }.getOrDefault(emptyList())
  }

  fun saveDesign(entry: SavedCabinetDesign): List<SavedCabinetDesign> {
    val current = loadAll().toMutableList()
    val existingIdx = current.indexOfFirst { it.id == entry.id }
    if (existingIdx >= 0) {
      current[existingIdx] = entry
    } else {
      current.add(0, entry)
    }
    writeAll(current)
    return current
  }

  fun deleteDesign(id: String): List<SavedCabinetDesign> {
    val updated = loadAll().filterNot { it.id == id }
    writeAll(updated)
    return updated
  }

  fun importFromJson(rawJson: String): List<SavedCabinetDesign> {
    val parsed = parseDesignsJson(rawJson)
    if (parsed.isEmpty()) return loadAll()
    val current = loadAll().toMutableList()
    parsed.forEach { incoming ->
      val idx = current.indexOfFirst { it.id == incoming.id }
      if (idx >= 0) current[idx] = incoming else current.add(0, incoming)
    }
    writeAll(current)
    return current
  }

  fun serializeSingleDesign(entry: SavedCabinetDesign): String {
    return toJsonObject(entry).toString(2)
  }

  private fun writeAll(designs: List<SavedCabinetDesign>) {
    if (!filesDir.exists()) {
      filesDir.mkdirs()
    }
    val root = JSONObject()
    root.put("schemaVersion", 1)
    val arr = JSONArray()
    designs.forEach { arr.put(toJsonObject(it)) }
    root.put("designs", arr)
    storageFile.writeText(root.toString(2), Charsets.UTF_8)
  }

  fun parseDesignsJson(rawJson: String): List<SavedCabinetDesign> {
    val trimmed = rawJson.trim()
    if (trimmed.isEmpty()) return emptyList()
    val list = mutableListOf<SavedCabinetDesign>()
    if (trimmed.startsWith("[")) {
      val arr = JSONArray(trimmed)
      for (i in 0 until arr.length()) {
        fromJsonObject(arr.getJSONObject(i))?.let(list::add)
      }
    } else {
      val obj = JSONObject(trimmed)
      if (obj.has("designs")) {
        val arr = obj.getJSONArray("designs")
        for (i in 0 until arr.length()) {
          fromJsonObject(arr.getJSONObject(i))?.let(list::add)
        }
      } else {
        fromJsonObject(obj)?.let(list::add)
      }
    }
    return list
  }

  private fun toJsonObject(entry: SavedCabinetDesign): JSONObject {
    val d = entry.driver
    val p = entry.design
    val driverObj =
      JSONObject().apply {
        put("name", d.name)
        put("nominalDiameterInches", d.nominalDiameterInches)
        put("cutoutDiameterMm", d.cutoutDiameterMm)
        put("outerDiameterMm", d.outerDiameterMm)
        put("mountingDepthMm", d.mountingDepthMm)
        put("driverDisplacementL", d.driverDisplacementL)
        put("fsHz", d.fsHz)
        put("qts", d.qts)
        put("qes", d.qes)
        put("qms", d.qms)
        put("vasLiters", d.vasLiters)
        put("sdCm2", d.sdCm2)
        put("xmaxMm", d.xmaxMm)
        put("peWatts", d.peWatts)
        put("reOhms", d.reOhms)
        put("leMh", d.leMh)
        put("zNomOhms", d.zNomOhms)
      }
    val designObj =
      JSONObject().apply {
        put("alignment", p.alignment.name)
        put("dimensionMode", p.dimensionMode.name)
        put("netVolumeLiters", p.netVolumeLiters)
        put("manualWidthMm", p.manualWidthMm)
        put("manualHeightMm", p.manualHeightMm)
        put("manualDepthMm", p.manualDepthMm)
        put("tuningFreqHz", p.tuningFreqHz)
        put("portType", p.portType.name)
        put("roundPortDiameterMm", p.roundPortDiameterMm)
        put("roundPortCount", p.roundPortCount)
        put("slotPortHeightMm", p.slotPortHeightMm)
        put("slotPortWidthRatio", p.slotPortWidthRatio)
        put("wallThicknessMm", p.wallThicknessMm)
        put("aspectPreset", p.aspectPreset.name)
        put("damping", p.damping.name)
        put("bracingPercent", p.bracingPercent)
        put("inputPowerWatts", p.inputPowerWatts)
      }
    return JSONObject().apply {
      put("id", entry.id)
      put("name", entry.name)
      put("savedAtEpochMs", entry.savedAtEpochMs)
      put("driver", driverObj)
      put("design", designObj)
    }
  }

  private fun fromJsonObject(obj: JSONObject): SavedCabinetDesign? {
    return runCatching {
      val dObj = obj.getJSONObject("driver")
      val pObj = obj.getJSONObject("design")
      val driver =
        ThieleSmallParams(
          name = dObj.getString("name"),
          nominalDiameterInches = dObj.optDouble("nominalDiameterInches", 10.0),
          cutoutDiameterMm = dObj.getDouble("cutoutDiameterMm"),
          outerDiameterMm = dObj.getDouble("outerDiameterMm"),
          mountingDepthMm = dObj.getDouble("mountingDepthMm"),
          driverDisplacementL = dObj.optDouble("driverDisplacementL", 1.5),
          fsHz = dObj.getDouble("fsHz"),
          qts = dObj.getDouble("qts"),
          qes = dObj.getDouble("qes"),
          qms = dObj.optDouble("qms", 4.5),
          vasLiters = dObj.getDouble("vasLiters"),
          sdCm2 = dObj.getDouble("sdCm2"),
          xmaxMm = dObj.getDouble("xmaxMm"),
          peWatts = dObj.optDouble("peWatts", 300.0),
          reOhms = dObj.optDouble("reOhms", 4.0),
          leMh = dObj.optDouble("leMh", 1.2),
          zNomOhms = dObj.optDouble("zNomOhms", 4.0),
        )
      val design =
        EnclosureDesignParams(
          alignment = enumOrDefault(pObj.optString("alignment"), AlignmentType.CUSTOM),
          dimensionMode = enumOrDefault(pObj.optString("dimensionMode"), DimensionMode.BY_VOLUME),
          netVolumeLiters = pObj.getDouble("netVolumeLiters"),
          manualWidthMm = pObj.optDouble("manualWidthMm", 360.0),
          manualHeightMm = pObj.optDouble("manualHeightMm", 510.0),
          manualDepthMm = pObj.optDouble("manualDepthMm", 395.0),
          tuningFreqHz = pObj.getDouble("tuningFreqHz"),
          portType = enumOrDefault(pObj.optString("portType"), PortType.SLOT),
          roundPortDiameterMm = pObj.optDouble("roundPortDiameterMm", 102.0),
          roundPortCount = pObj.optInt("roundPortCount", 1),
          slotPortHeightMm = pObj.optDouble("slotPortHeightMm", 38.0),
          slotPortWidthRatio = pObj.optDouble("slotPortWidthRatio", 1.0),
          wallThicknessMm = pObj.optDouble("wallThicknessMm", 19.0),
          aspectPreset = enumOrDefault(pObj.optString("aspectPreset"), AspectPreset.STUDIO),
          damping = enumOrDefault(pObj.optString("damping"), BoxDamping.STANDARD),
          bracingPercent = pObj.optDouble("bracingPercent", 4.0),
          inputPowerWatts = pObj.optDouble("inputPowerWatts", 250.0),
        )
      SavedCabinetDesign(
        id = obj.getString("id"),
        name = obj.getString("name"),
        savedAtEpochMs = obj.optLong("savedAtEpochMs", System.currentTimeMillis()),
        driver = driver,
        design = design,
      )
    }.getOrNull()
  }

  private inline fun <reified T : Enum<T>> enumOrDefault(name: String, fallback: T): T {
    return runCatching { enumValueOf<T>(name) }.getOrDefault(fallback)
  }

  companion object {
    const val FILE_NAME = "custom_designs.json"
  }
}
