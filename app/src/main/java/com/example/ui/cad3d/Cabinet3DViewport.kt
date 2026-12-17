package com.example.ui.cad3d

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.Formatters
import com.example.model.CabinetDimensions
import com.example.model.PortGeometry
import com.example.model.PortType
import com.example.model.ThieleSmallParams
import com.example.model.UnitSystem
import com.example.model.ViewMode3D
import com.example.ui.theme.CadAmber
import com.example.ui.theme.CadCyan
import com.example.ui.theme.CadEmerald
import com.example.ui.theme.CadObsidian
import com.example.ui.theme.CadOutline
import com.example.ui.theme.CadPanel
import com.example.ui.theme.CadRose
import com.example.ui.theme.CadSlate
import com.example.ui.theme.CadTextPrimary
import com.example.ui.theme.JetBrainsMonoFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private data class Vec3(val x: Float, val y: Float, val z: Float) {
  operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
  operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
  operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
  fun cross(o: Vec3) = Vec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
  fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z
  fun normalized(): Vec3 {
    val len = kotlin.math.sqrt(x * x + y * y + z * z).coerceAtLeast(1e-6f)
    return Vec3(x / len, y / len, z / len)
  }
}

private data class QuadFace(
  val p0: Vec3,
  val p1: Vec3,
  val p2: Vec3,
  val p3: Vec3,
  val baseColor: Color,
  val strokeColor: Color,
  val strokeWidth: Float = 1.6f,
  val fillAlpha: Float = 1f,
  val depthBias: Float = 0f,
)

private data class ProjectedQuad(
  val pts: List<Offset>,
  val depth: Float,
  val fillColor: Color,
  val strokeColor: Color,
  val strokeWidth: Float,
)

@Composable
fun Cabinet3DViewport(
  dimensions: CabinetDimensions,
  port: PortGeometry,
  driver: ThieleSmallParams,
  peakPortVelocityMs: Double,
  viewMode: ViewMode3D,
  unitSystem: UnitSystem,
  showDimensions: Boolean,
  isAcousticPulseActive: Boolean,
  yawDeg: Float,
  pitchDeg: Float,
  zoom: Float,
  onOrbit: (deltaYaw: Float, deltaPitch: Float) -> Unit,
  onZoom: (factor: Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val textMeasurer = rememberTextMeasurer()

  val infiniteTransition = rememberInfiniteTransition(label = "acoustic_pulse")
  val pulsePhase by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 1350, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "pulse_phase",
    )

  val activePhase = if (isAcousticPulseActive) pulsePhase else 0f

  Box(
    modifier =
      modifier
        .background(
          Brush.radialGradient(
            colors = listOf(Color(0xFF151E2E), CadObsidian),
          )
        )
        .pointerInput(Unit) {
          detectTransformGestures { _, pan, gestureZoom, _ ->
            if (gestureZoom != 1f) {
              onZoom(gestureZoom)
            }
            if (pan.x != 0f || pan.y != 0f) {
              onOrbit(pan.x * 0.42f, pan.y * 0.35f)
            }
          }
        }
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val maxDimMm =
        max(
          dimensions.externalWidthMm,
          max(dimensions.externalHeightMm, dimensions.externalDepthMm),
        )
          .toFloat()
          .coerceAtLeast(100f)

      val scaleToWorld = 1f / maxDimMm
      val w = dimensions.externalWidthMm.toFloat() * scaleToWorld
      val h = dimensions.externalHeightMm.toFloat() * scaleToWorld
      val d = dimensions.externalDepthMm.toFloat() * scaleToWorld
      val t = dimensions.wallThicknessMm.toFloat() * scaleToWorld

      val iw = dimensions.internalWidthMm.toFloat() * scaleToWorld
      val ih = dimensions.internalHeightMm.toFloat() * scaleToWorld
      val id = dimensions.internalDepthMm.toFloat() * scaleToWorld

      val hw = w / 2f
      val hh = h / 2f
      val hd = d / 2f
      val ihw = iw / 2f
      val ihh = ih / 2f
      val ihd = id / 2f

      val yawRad = yawDeg * (PI.toFloat() / 180f)
      val pitchRad = pitchDeg * (PI.toFloat() / 180f)

      val camDist = 2.65f
      val focalScale = size.minDimension * 1.45f * zoom
      val center = Offset(size.width * 0.5f, size.height * 0.52f)

      fun rotatePoint(v: Vec3): Vec3 {
        val cosY = cos(yawRad)
        val sinY = sin(yawRad)
        val x1 = v.x * cosY + v.z * sinY
        val z1 = -v.x * sinY + v.z * cosY

        val cosP = cos(pitchRad)
        val sinP = sin(pitchRad)
        val y2 = v.y * cosP - z1 * sinP
        val z2 = v.y * sinP + z1 * cosP
        return Vec3(x1, y2, z2)
      }

      fun project(v: Vec3): Pair<Offset, Float> {
        val r = rotatePoint(v)
        val zCamera = (camDist - r.z).coerceAtLeast(0.4f)
        val perspective = focalScale / zCamera
        return Offset(center.x + r.x * perspective, center.y - r.y * perspective) to r.z
      }

      // 1. Draw 3D CAD floor grid below enclosure
      drawFloorGrid(floorY = -hh - 0.03f, gridHalf = 0.85f, project = ::project)

      // 2. Build 3D Geometry faces (Cabinet, Internal Bracing, Port, Driver)
      val faces = mutableListOf<QuadFace>()
      val lightDir = Vec3(0.42f, 0.72f, 0.55f).normalized()

      val outerWallAlpha =
        when (viewMode) {
          ViewMode3D.SOLID -> 0.96f
          ViewMode3D.CUTAWAY -> 0.88f
          ViewMode3D.XRAY -> 0.14f
          ViewMode3D.WIREFRAME -> 0.0f
        }

      val wallFillColor =
        when (viewMode) {
          ViewMode3D.SOLID -> Color(0xFF242D3F)
          ViewMode3D.CUTAWAY -> Color(0xFF222B3D)
          ViewMode3D.XRAY -> Color(0xFF00E5FF)
          ViewMode3D.WIREFRAME -> Color.Transparent
        }

      val edgeStrokeColor =
        when (viewMode) {
          ViewMode3D.WIREFRAME -> CadCyan
          ViewMode3D.XRAY -> CadCyan.copy(alpha = 0.75f)
          ViewMode3D.CUTAWAY -> Color(0xFF64748B)
          ViewMode3D.SOLID -> Color(0xFF475569)
        }

      // Outer box faces (with cutaway omitting +X right wall and front-right top strip)
      if (viewMode != ViewMode3D.CUTAWAY) {
        addBoxFaces(
          faces = faces,
          min = Vec3(-hw, -hh, -hd),
          max = Vec3(hw, hh, hd),
          fillColor = wallFillColor,
          strokeColor = edgeStrokeColor,
          strokeWidth = if (viewMode == ViewMode3D.WIREFRAME) 2.2f else 1.5f,
          fillAlpha = outerWallAlpha,
        )
      } else {
        // Cutaway mode: Left wall, Back wall, Bottom wall, Top wall (half), Front baffle (thick)
        // Bottom slab
        addBoxFaces(
          faces = faces,
          min = Vec3(-hw, -hh, -hd),
          max = Vec3(hw, -ihh, hd),
          fillColor = Color(0xFF2A3448),
          strokeColor = CadOutline,
          fillAlpha = 0.95f,
        )
        // Top slab
        addBoxFaces(
          faces = faces,
          min = Vec3(-hw, ihh, -hd),
          max = Vec3(hw, hh, hd),
          fillColor = Color(0xFF2A3448),
          strokeColor = CadOutline,
          fillAlpha = 0.95f,
        )
        // Left wall
        addBoxFaces(
          faces = faces,
          min = Vec3(-hw, -ihh, -hd),
          max = Vec3(-ihw, ihh, hd),
          fillColor = Color(0xFF242D3F),
          strokeColor = CadOutline,
          fillAlpha = 0.95f,
        )
        // Back wall
        addBoxFaces(
          faces = faces,
          min = Vec3(-ihw, -ihh, -hd),
          max = Vec3(hw, ihh, -ihd),
          fillColor = Color(0xFF1E2636),
          strokeColor = CadOutline,
          fillAlpha = 0.95f,
        )
        // Front baffle left half + cutaway frame
        addBoxFaces(
          faces = faces,
          min = Vec3(-ihw, -ihh, ihd),
          max = Vec3(0f, ihh, hd),
          fillColor = Color(0xFF2E394F),
          strokeColor = CadCyan.copy(alpha = 0.55f),
          fillAlpha = 0.95f,
        )
      }

      // Internal cavity wireframe outline in XRAY
      if (viewMode == ViewMode3D.XRAY) {
        addBoxFaces(
          faces = faces,
          min = Vec3(-ihw, -ihh, -ihd),
          max = Vec3(ihw, ihh, ihd),
          fillColor = Color.Transparent,
          strokeColor = Color(0xFF334155),
          strokeWidth = 1.0f,
          fillAlpha = 0f,
          depthBias = -0.01f,
        )
      }

      // 3. Internal Window Brace (visible in XRAY, CUTAWAY, WIREFRAME)
      if (viewMode != ViewMode3D.SOLID) {
        val braceThickness = t * 0.85f
        val braceDepth = 0.045f
        val braceY = hh * 0.08f
        // Horizontal brace frame rails on left, right, back
        addBoxFaces(
          faces = faces,
          min = Vec3(-ihw, braceY - braceThickness / 2f, -ihd),
          max = Vec3(-ihw + braceDepth, braceY + braceThickness / 2f, ihd),
          fillColor = Color(0xFF475569),
          strokeColor = CadAmber.copy(alpha = 0.45f),
          fillAlpha = if (viewMode == ViewMode3D.WIREFRAME) 0f else 0.55f,
        )
        addBoxFaces(
          faces = faces,
          min = Vec3(ihw - braceDepth, braceY - braceThickness / 2f, -ihd),
          max = Vec3(ihw, braceY + braceThickness / 2f, ihd),
          fillColor = Color(0xFF475569),
          strokeColor = CadAmber.copy(alpha = 0.45f),
          fillAlpha = if (viewMode == ViewMode3D.WIREFRAME) 0f else 0.55f,
        )
        addBoxFaces(
          faces = faces,
          min = Vec3(-ihw + braceDepth, braceY - braceThickness / 2f, -ihd),
          max = Vec3(ihw - braceDepth, braceY + braceThickness / 2f, -ihd + braceDepth),
          fillColor = Color(0xFF475569),
          strokeColor = CadAmber.copy(alpha = 0.45f),
          fillAlpha = if (viewMode == ViewMode3D.WIREFRAME) 0f else 0.55f,
        )
      }

      // 4. Port Geometry (Slot Vent with L-bend OR Round Tube(s))
      val portAlpha = if (viewMode == ViewMode3D.WIREFRAME) 0.12f else 0.72f
      val portFill =
        when {
          peakPortVelocityMs > 22.0 -> CadRose
          peakPortVelocityMs > 15.0 -> CadAmber
          else -> CadCyan
        }

      if (port.type == PortType.SLOT) {
        val sw = port.slotWidthMm.toFloat() * scaleToWorld
        val sh = port.slotHeightMm.toFloat() * scaleToWorld
        val leg1 = port.leg1LengthMm.toFloat() * scaleToWorld
        val leg2 = port.leg2LengthMm.toFloat() * scaleToWorld

        val pxMin = -sw / 2f
        val pxMax = sw / 2f
        val pyBottom = -ihh
        val pyTop = -ihh + sh
        val pzFront = hd
        val pzBack1 = (hd - leg1).coerceAtLeast(-ihd + 0.005f)

        // Internal port air channel volume (tinted glowing channel)
        if (viewMode != ViewMode3D.SOLID) {
          addBoxFaces(
            faces = faces,
            min = Vec3(pxMin, pyBottom, pzBack1),
            max = Vec3(pxMax, pyTop, pzFront),
            fillColor = portFill,
            strokeColor = portFill,
            strokeWidth = 1.8f,
            fillAlpha = portAlpha * 0.42f,
          )
          // Port divider shelf panel
          addBoxFaces(
            faces = faces,
            min = Vec3(pxMin, pyTop, pzBack1),
            max = Vec3(pxMax, pyTop + t, ihd),
            fillColor = Color(0xFF64748B),
            strokeColor = portFill.copy(alpha = 0.85f),
            fillAlpha = if (viewMode == ViewMode3D.WIREFRAME) 0f else 0.78f,
          )
          if (port.isFolded && leg2 > 0.005f) {
            val pzFoldFront = (pzBack1 - t).coerceAtLeast(-ihd)
            val pyFoldTop = (pyTop + leg2).coerceAtMost(ihh)
            // Vertical air column along rear wall
            addBoxFaces(
              faces = faces,
              min = Vec3(pxMin, pyBottom, -ihd),
              max = Vec3(pxMax, pyFoldTop, -ihd + sh),
              fillColor = portFill,
              strokeColor = portFill,
              strokeWidth = 1.8f,
              fillAlpha = portAlpha * 0.42f,
            )
            // Vertical port fold wall
            addBoxFaces(
              faces = faces,
              min = Vec3(pxMin, pyTop + t, -ihd + sh),
              max = Vec3(pxMax, pyFoldTop, (-ihd + sh + t).coerceAtMost(pzFoldFront + sh + t)),
              fillColor = Color(0xFF64748B),
              strokeColor = portFill.copy(alpha = 0.85f),
              fillAlpha = if (viewMode == ViewMode3D.WIREFRAME) 0f else 0.78f,
            )
          }
        }
      } else {
        // Round port cylinder(s) positioned below driver
        val rPort = (port.roundDiameterMm.toFloat() / 2f) * scaleToWorld
        val portLen = port.physicalLengthMm.toFloat() * scaleToWorld
        val portY = -ihh + rPort + (ih * 0.06f)
        val count = port.roundCount.coerceIn(1, 3)
        val spacing = (iw / (count + 1))

        for (idx in 0 until count) {
          val cx = -ihw + spacing * (idx + 1)
          val zStart = hd
          val zEnd = (hd - portLen).coerceAtLeast(-ihd + 0.01f)
          if (viewMode != ViewMode3D.SOLID) {
            addCylinderFaces(
              faces = faces,
              cx = cx,
              cy = portY,
              zFront = zStart,
              zBack = zEnd,
              radius = rPort,
              segments = 14,
              fillColor = portFill,
              strokeColor = portFill,
              fillAlpha = portAlpha * 0.45f,
            )
          }
        }
      }

      // 5. Speaker Driver Assembly (Cone + Surround + Magnet + Basket)
      val driverRadius = (driver.outerDiameterMm.toFloat() / 2f) * scaleToWorld
      val cutoutRadius = (driver.cutoutDiameterMm.toFloat() / 2f) * scaleToWorld
      val magnetDepth = (driver.mountingDepthMm.toFloat()) * scaleToWorld
      val portSpaceOffset =
        if (port.type == PortType.SLOT) {
          (port.slotHeightMm.toFloat() + dimensions.wallThicknessMm.toFloat()) * scaleToWorld * 0.52f
        } else {
          (port.roundDiameterMm.toFloat()) * scaleToWorld * 0.52f
        }
      val driverCenterY = (portSpaceOffset).coerceIn(-ihh + driverRadius, ihh - driverRadius)
      val excursionOffset =
        if (isAcousticPulseActive) {
          sin(activePhase * 2f * PI.toFloat()) * 0.014f
        } else {
          0f
        }

      // Internal magnet & motor assembly (hidden in opaque solid mode except front cone)
      if (viewMode != ViewMode3D.SOLID) {
        addCylinderFaces(
          faces = faces,
          cx = 0f,
          cy = driverCenterY,
          zFront = hd - t * 0.4f,
          zBack = (hd - magnetDepth * 0.65f).coerceAtLeast(-ihd + 0.02f),
          radius = cutoutRadius * 0.52f,
          segments = 14,
          fillColor = Color(0xFF475569),
          strokeColor = CadAmber.copy(alpha = 0.7f),
          fillAlpha = if (viewMode == ViewMode3D.WIREFRAME) 0f else 0.78f,
        )
        addCylinderFaces(
          faces = faces,
          cx = 0f,
          cy = driverCenterY,
          zFront = (hd - magnetDepth * 0.65f).coerceAtLeast(-ihd + 0.025f),
          zBack = (hd - magnetDepth).coerceAtLeast(-ihd + 0.01f),
          radius = cutoutRadius * 0.46f,
          segments = 14,
          fillColor = Color(0xFF334155),
          strokeColor = CadAmber,
          fillAlpha = if (viewMode == ViewMode3D.WIREFRAME) 0f else 0.90f,
        )
      }

      // 6. Sort faces by depth (Painter's algorithm) & draw
      val projected =
        faces.map { f ->
          val p0 = project(f.p0)
          val p1 = project(f.p1)
          val p2 = project(f.p2)
          val p3 = project(f.p3)

          val e1 = f.p1 - f.p0
          val e2 = f.p3 - f.p0
          val normal = e1.cross(e2).normalized()
          val intensity = (0.45f + 0.55f * kotlin.math.abs(normal.dot(lightDir))).coerceIn(0.3f, 1f)
          val shaded =
            Color(
              red = (f.baseColor.red * intensity).coerceIn(0f, 1f),
              green = (f.baseColor.green * intensity).coerceIn(0f, 1f),
              blue = (f.baseColor.blue * intensity).coerceIn(0f, 1f),
              alpha = f.fillAlpha,
            )
          val avgZ = ((p0.second + p1.second + p2.second + p3.second) / 4f) + f.depthBias
          ProjectedQuad(
            pts = listOf(p0.first, p1.first, p2.first, p3.first),
            depth = avgZ,
            fillColor = shaded,
            strokeColor = f.strokeColor,
            strokeWidth = f.strokeWidth,
          )
        }.sortedBy { it.depth }

      for (q in projected) {
        val path =
          Path().apply {
            moveTo(q.pts[0].x, q.pts[0].y)
            lineTo(q.pts[1].x, q.pts[1].y)
            lineTo(q.pts[2].x, q.pts[2].y)
            lineTo(q.pts[3].x, q.pts[3].y)
            close()
          }
        if (q.fillColor.alpha > 0.01f) {
          drawPath(path = path, color = q.fillColor)
        }
        drawPath(
          path = path,
          color = q.strokeColor,
          style = Stroke(width = q.strokeWidth, join = StrokeJoin.Round),
        )
      }

      // 7. Draw Front Baffle Driver Cone & Port Opening on front face (+Z)
      val frontVisible = rotatePoint(Vec3(0f, 0f, 1f)).z > -0.25f
      if (frontVisible || viewMode == ViewMode3D.XRAY || viewMode == ViewMode3D.WIREFRAME) {
        drawSpeakerCone3D(
          cx = 0f,
          cy = driverCenterY,
          zBaffle = hd + 0.004f,
          outerR = driverRadius,
          coneR = cutoutRadius * 0.92f,
          excursionZ = excursionOffset,
          isWireframe = viewMode == ViewMode3D.WIREFRAME,
          project = ::project,
        )
        drawPortMouth3D(
          port = port,
          scaleToWorld = scaleToWorld,
          ihw = ihw,
          ihh = ihh,
          iw = iw,
          ih = ih,
          zBaffle = hd + 0.005f,
          portColor = portFill,
          pulsePhase = activePhase,
          isAcousticPulseActive = isAcousticPulseActive,
          project = ::project,
        )
      }

      // 8. Draw 3D CAD Dimension Callout Lines & Badges
      if (showDimensions) {
        drawDimensionCallouts(
          hw = hw,
          hh = hh,
          hd = hd,
          dimensions = dimensions,
          port = port,
          unitSystem = unitSystem,
          project = ::project,
          textMeasurer = textMeasurer,
        )
      }

      // 9. Draw XYZ Orientation Axis Gizmo in bottom-left
      drawAxisGizmo(
        origin = Offset(44.dp.toPx(), size.height - 44.dp.toPx()),
        rotatePoint = ::rotatePoint,
        textMeasurer = textMeasurer,
      )
    }
  }
}

private fun addBoxFaces(
  faces: MutableList<QuadFace>,
  min: Vec3,
  max: Vec3,
  fillColor: Color,
  strokeColor: Color,
  strokeWidth: Float = 1.5f,
  fillAlpha: Float = 1f,
  depthBias: Float = 0f,
) {
  val v000 = Vec3(min.x, min.y, min.z)
  val v100 = Vec3(max.x, min.y, min.z)
  val v110 = Vec3(max.x, max.y, min.z)
  val v010 = Vec3(min.x, max.y, min.z)
  val v001 = Vec3(min.x, min.y, max.z)
  val v101 = Vec3(max.x, min.y, max.z)
  val v111 = Vec3(max.x, max.y, max.z)
  val v011 = Vec3(min.x, max.y, max.z)

  // Back (-Z)
  faces.add(QuadFace(v000, v010, v110, v100, fillColor, strokeColor, strokeWidth, fillAlpha, depthBias))
  // Front (+Z)
  faces.add(QuadFace(v001, v101, v111, v011, fillColor, strokeColor, strokeWidth, fillAlpha, depthBias))
  // Left (-X)
  faces.add(QuadFace(v000, v001, v011, v010, fillColor, strokeColor, strokeWidth, fillAlpha, depthBias))
  // Right (+X)
  faces.add(QuadFace(v100, v110, v111, v101, fillColor, strokeColor, strokeWidth, fillAlpha, depthBias))
  // Bottom (-Y)
  faces.add(QuadFace(v000, v100, v101, v001, fillColor, strokeColor, strokeWidth, fillAlpha, depthBias))
  // Top (+Y)
  faces.add(QuadFace(v010, v011, v111, v110, fillColor, strokeColor, strokeWidth, fillAlpha, depthBias))
}

private fun addCylinderFaces(
  faces: MutableList<QuadFace>,
  cx: Float,
  cy: Float,
  zFront: Float,
  zBack: Float,
  radius: Float,
  segments: Int,
  fillColor: Color,
  strokeColor: Color,
  fillAlpha: Float,
) {
  for (i in 0 until segments) {
    val a0 = (i.toFloat() / segments) * 2f * PI.toFloat()
    val a1 = ((i + 1).toFloat() / segments) * 2f * PI.toFloat()
    val x0 = cx + cos(a0) * radius
    val y0 = cy + sin(a0) * radius
    val x1 = cx + cos(a1) * radius
    val y1 = cy + sin(a1) * radius

    faces.add(
      QuadFace(
        p0 = Vec3(x0, y0, zBack),
        p1 = Vec3(x1, y1, zBack),
        p2 = Vec3(x1, y1, zFront),
        p3 = Vec3(x0, y0, zFront),
        baseColor = fillColor,
        strokeColor = strokeColor.copy(alpha = 0.55f),
        strokeWidth = 1.1f,
        fillAlpha = fillAlpha,
      )
    )
  }
}

private fun DrawScope.drawFloorGrid(
  floorY: Float,
  gridHalf: Float,
  project: (Vec3) -> Pair<Offset, Float>,
) {
  val steps = 8
  val step = (gridHalf * 2f) / steps
  for (i in 0..steps) {
    val coord = -gridHalf + i * step
    val isMajor = i == steps / 2
    val col = if (isMajor) CadCyan.copy(alpha = 0.22f) else CadOutline.copy(alpha = 0.35f)
    val a1 = project(Vec3(coord, floorY, -gridHalf)).first
    val a2 = project(Vec3(coord, floorY, gridHalf)).first
    drawLine(col, a1, a2, strokeWidth = if (isMajor) 1.5f else 1.0f)

    val b1 = project(Vec3(-gridHalf, floorY, coord)).first
    val b2 = project(Vec3(gridHalf, floorY, coord)).first
    drawLine(col, b1, b2, strokeWidth = if (isMajor) 1.5f else 1.0f)
  }
}

private fun DrawScope.drawSpeakerCone3D(
  cx: Float,
  cy: Float,
  zBaffle: Float,
  outerR: Float,
  coneR: Float,
  excursionZ: Float,
  isWireframe: Boolean,
  project: (Vec3) -> Pair<Offset, Float>,
) {
  val segments = 32
  val outerRing = Path()
  val surroundRing = Path()
  val dustCapRing = Path()

  val capR = coneR * 0.32f
  val coneDepth = -coneR * 0.22f + excursionZ
  val capDepth = coneDepth + coneR * 0.08f

  for (i in 0..segments) {
    val ang = (i.toFloat() / segments) * 2f * PI.toFloat()
    val cosA = cos(ang)
    val sinA = sin(ang)

    val pOut = project(Vec3(cx + cosA * outerR, cy + sinA * outerR, zBaffle)).first
    val pSur = project(Vec3(cx + cosA * coneR, cy + sinA * coneR, zBaffle + excursionZ * 0.4f)).first
    val pCap = project(Vec3(cx + cosA * capR, cy + sinA * capR, zBaffle + capDepth)).first

    if (i == 0) {
      outerRing.moveTo(pOut.x, pOut.y)
      surroundRing.moveTo(pSur.x, pSur.y)
      dustCapRing.moveTo(pCap.x, pCap.y)
    } else {
      outerRing.lineTo(pOut.x, pOut.y)
      surroundRing.lineTo(pSur.x, pSur.y)
      dustCapRing.lineTo(pCap.x, pCap.y)
    }
  }
  outerRing.close()
  surroundRing.close()
  dustCapRing.close()

  if (!isWireframe) {
    drawPath(outerRing, color = Color(0xFF151B26))
    drawPath(surroundRing, color = Color(0xFF222A3A))
    drawPath(dustCapRing, color = Color(0xFF0E131D))
  }
  drawPath(outerRing, color = Color(0xFF64748B), style = Stroke(width = 2.0f))
  drawPath(surroundRing, color = CadAmber, style = Stroke(width = 2.4f))
  drawPath(dustCapRing, color = CadCyan.copy(alpha = 0.8f), style = Stroke(width = 1.6f))

  // Radial cone ribs
  for (i in 0 until 8) {
    val ang = (i.toFloat() / 8f) * 2f * PI.toFloat()
    val p1 =
      project(Vec3(cx + cos(ang) * coneR, cy + sin(ang) * coneR, zBaffle + excursionZ * 0.4f)).first
    val p2 = project(Vec3(cx + cos(ang) * capR, cy + sin(ang) * capR, zBaffle + capDepth)).first
    drawLine(Color(0xFF475569).copy(alpha = 0.7f), p1, p2, strokeWidth = 1.2f)
  }
}

private fun DrawScope.drawPortMouth3D(
  port: PortGeometry,
  scaleToWorld: Float,
  ihw: Float,
  ihh: Float,
  iw: Float,
  ih: Float,
  zBaffle: Float,
  portColor: Color,
  pulsePhase: Float,
  isAcousticPulseActive: Boolean,
  project: (Vec3) -> Pair<Offset, Float>,
) {
  if (port.type == PortType.SLOT) {
    val sw = port.slotWidthMm.toFloat() * scaleToWorld
    val sh = port.slotHeightMm.toFloat() * scaleToWorld
    val p0 = project(Vec3(-sw / 2f, -ihh, zBaffle)).first
    val p1 = project(Vec3(sw / 2f, -ihh, zBaffle)).first
    val p2 = project(Vec3(sw / 2f, -ihh + sh, zBaffle)).first
    val p3 = project(Vec3(-sw / 2f, -ihh + sh, zBaffle)).first
    val mouth =
      Path().apply {
        moveTo(p0.x, p0.y)
        lineTo(p1.x, p1.y)
        lineTo(p2.x, p2.y)
        lineTo(p3.x, p3.y)
        close()
      }
    drawPath(mouth, color = Color(0xFF06080C))
    drawPath(mouth, color = portColor, style = Stroke(width = 2.4f))

    if (isAcousticPulseActive) {
      for (wave in 0..1) {
        val tWave = (pulsePhase + wave * 0.5f) % 1f
        val zOut = zBaffle + tWave * 0.24f
        val expand = tWave * 0.03f
        val alpha = (1f - tWave) * 0.65f
        val w0 = project(Vec3(-sw / 2f - expand, -ihh - expand * 0.5f, zOut)).first
        val w1 = project(Vec3(sw / 2f + expand, -ihh - expand * 0.5f, zOut)).first
        val w2 = project(Vec3(sw / 2f + expand, -ihh + sh + expand * 0.5f, zOut)).first
        val w3 = project(Vec3(-sw / 2f - expand, -ihh + sh + expand * 0.5f, zOut)).first
        val wavePath =
          Path().apply {
            moveTo(w0.x, w0.y)
            lineTo(w1.x, w1.y)
            lineTo(w2.x, w2.y)
            lineTo(w3.x, w3.y)
            close()
          }
        drawPath(wavePath, color = portColor.copy(alpha = alpha), style = Stroke(width = 1.6f))
      }
    }
  } else {
    val rPort = (port.roundDiameterMm.toFloat() / 2f) * scaleToWorld
    val portY = -ihh + rPort + (ih * 0.06f)
    val count = port.roundCount.coerceIn(1, 3)
    val spacing = iw / (count + 1)
    for (idx in 0 until count) {
      val cx = -ihw + spacing * (idx + 1)
      val ring = Path()
      val segs = 20
      for (s in 0..segs) {
        val ang = (s.toFloat() / segs) * 2f * PI.toFloat()
        val pt = project(Vec3(cx + cos(ang) * rPort, portY + sin(ang) * rPort, zBaffle)).first
        if (s == 0) ring.moveTo(pt.x, pt.y) else ring.lineTo(pt.x, pt.y)
      }
      ring.close()
      drawPath(ring, color = Color(0xFF06080C))
      drawPath(ring, color = portColor, style = Stroke(width = 2.4f))

      if (isAcousticPulseActive) {
        val tWave = pulsePhase
        val zOut = zBaffle + tWave * 0.24f
        val rOut = rPort * (1f + tWave * 0.45f)
        val waveRing = Path()
        for (s in 0..segs) {
          val ang = (s.toFloat() / segs) * 2f * PI.toFloat()
          val pt = project(Vec3(cx + cos(ang) * rOut, portY + sin(ang) * rOut, zOut)).first
          if (s == 0) waveRing.moveTo(pt.x, pt.y) else waveRing.lineTo(pt.x, pt.y)
        }
        waveRing.close()
        drawPath(
          waveRing,
          color = portColor.copy(alpha = (1f - tWave) * 0.65f),
          style = Stroke(width = 1.6f),
        )
      }
    }
  }
}

private fun DrawScope.drawDimensionCallouts(
  hw: Float,
  hh: Float,
  hd: Float,
  dimensions: CabinetDimensions,
  port: PortGeometry,
  unitSystem: UnitSystem,
  project: (Vec3) -> Pair<Offset, Float>,
  textMeasurer: TextMeasurer,
) {
  val offsetDist = 0.08f
  val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
  val dimColor = CadCyan.copy(alpha = 0.85f)

  // Width (bottom front)
  val wStart = project(Vec3(-hw, -hh - offsetDist, hd)).first
  val wEnd = project(Vec3(hw, -hh - offsetDist, hd)).first
  drawLine(dimColor, wStart, wEnd, strokeWidth = 1.6f)
  drawLine(
    dimColor.copy(alpha = 0.45f),
    project(Vec3(-hw, -hh, hd)).first,
    wStart,
    strokeWidth = 1.1f,
    pathEffect = dash,
  )
  drawLine(
    dimColor.copy(alpha = 0.45f),
    project(Vec3(hw, -hh, hd)).first,
    wEnd,
    strokeWidth = 1.1f,
    pathEffect = dash,
  )
  drawDimensionBadge(
    text = "W ${Formatters.lengthShort(dimensions.externalWidthMm, unitSystem)}",
    pos = Offset((wStart.x + wEnd.x) / 2f, (wStart.y + wEnd.y) / 2f),
    accent = CadCyan,
    textMeasurer = textMeasurer,
  )

  // Height (left front)
  val hStart = project(Vec3(-hw - offsetDist, -hh, hd)).first
  val hEnd = project(Vec3(-hw - offsetDist, hh, hd)).first
  drawLine(dimColor, hStart, hEnd, strokeWidth = 1.6f)
  drawLine(
    dimColor.copy(alpha = 0.45f),
    project(Vec3(-hw, -hh, hd)).first,
    hStart,
    strokeWidth = 1.1f,
    pathEffect = dash,
  )
  drawLine(
    dimColor.copy(alpha = 0.45f),
    project(Vec3(-hw, hh, hd)).first,
    hEnd,
    strokeWidth = 1.1f,
    pathEffect = dash,
  )
  drawDimensionBadge(
    text = "H ${Formatters.lengthShort(dimensions.externalHeightMm, unitSystem)}",
    pos = Offset((hStart.x + hEnd.x) / 2f, (hStart.y + hEnd.y) / 2f),
    accent = CadCyan,
    textMeasurer = textMeasurer,
  )

  // Depth (right bottom)
  val dStart = project(Vec3(hw + offsetDist, -hh, hd)).first
  val dEnd = project(Vec3(hw + offsetDist, -hh, -hd)).first
  drawLine(CadAmber.copy(alpha = 0.85f), dStart, dEnd, strokeWidth = 1.6f)
  drawDimensionBadge(
    text = "D ${Formatters.lengthShort(dimensions.externalDepthMm, unitSystem)}",
    pos = Offset((dStart.x + dEnd.x) / 2f, (dStart.y + dEnd.y) / 2f),
    accent = CadAmber,
    textMeasurer = textMeasurer,
  )

  // Port Length badge near top-right
  val portPos = project(Vec3(0f, hh + 0.05f, 0f)).first
  val foldLabel = if (port.isFolded) " (L-Fold)" else ""
  drawDimensionBadge(
    text = "Port Lp ${Formatters.lengthShort(port.physicalLengthMm, unitSystem)}$foldLabel",
    pos = portPos,
    accent = CadEmerald,
    textMeasurer = textMeasurer,
  )
}

private fun DrawScope.drawDimensionBadge(
  text: String,
  pos: Offset,
  accent: Color,
  textMeasurer: TextMeasurer,
) {
  val measured =
    textMeasurer.measure(
      text = text,
      style =
        TextStyle(
          fontFamily = JetBrainsMonoFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 10.sp,
          color = CadTextPrimary,
        ),
    )
  val padX = 10f
  val padY = 5f
  val boxW = measured.size.width + padX * 2f
  val boxH = measured.size.height + padY * 2f
  val topLeft =
    Offset(
      x = (pos.x - boxW / 2f).coerceIn(6f, size.width - boxW - 6f),
      y = (pos.y - boxH / 2f).coerceIn(6f, size.height - boxH - 6f),
    )
  drawRoundRect(
    color = CadPanel.copy(alpha = 0.90f),
    topLeft = topLeft,
    size = androidx.compose.ui.geometry.Size(boxW, boxH),
    cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f),
  )
  drawRoundRect(
    color = accent.copy(alpha = 0.65f),
    topLeft = topLeft,
    size = androidx.compose.ui.geometry.Size(boxW, boxH),
    cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f),
    style = Stroke(width = 1.2f),
  )
  drawText(
    textLayoutResult = measured,
    topLeft = Offset(topLeft.x + padX, topLeft.y + padY),
  )
}

private fun DrawScope.drawAxisGizmo(
  origin: Offset,
  rotatePoint: (Vec3) -> Vec3,
  textMeasurer: TextMeasurer,
) {
  val len = 26f
  val axes =
    listOf(
      Triple(Vec3(1f, 0f, 0f), CadRose, "X"),
      Triple(Vec3(0f, 1f, 0f), CadEmerald, "Y"),
      Triple(Vec3(0f, 0f, 1f), CadCyan, "Z"),
    )
  drawCircle(color = CadSlate.copy(alpha = 0.72f), radius = 34f, center = origin)
  drawCircle(
    color = CadOutline,
    radius = 34f,
    center = origin,
    style = Stroke(width = 1.2f),
  )
  for ((vec, col, label) in axes) {
    val r = rotatePoint(vec)
    val end = Offset(origin.x + r.x * len, origin.y - r.y * len)
    drawLine(col, origin, end, strokeWidth = 2.2f, cap = StrokeCap.Round)
    val tm =
      textMeasurer.measure(
        text = label,
        style =
          TextStyle(
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            color = col,
          ),
      )
    drawText(
      tm,
      topLeft =
        Offset(
          end.x - tm.size.width / 2f + (r.x * 7f),
          end.y - tm.size.height / 2f - (r.y * 7f),
        ),
    )
  }
}
