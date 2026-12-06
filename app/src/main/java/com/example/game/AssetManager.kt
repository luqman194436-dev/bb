package com.example.game

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.example.R
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

enum class BusView(val key: String) {
  TOP_FRONT("top_front"),
  TOP_REAR("top_rear"),
  HORIZ("horiz"),
  ISO_1("iso_1"),
  ISO_2("iso_2"),
  ISO_3("iso_3"),
  ISO_4("iso_4"),
  SIDE("side"),
}

/**
 * Loads every sprite file directly from Android assets/ by exact filename:
 * - bus_<color>_<view>.png (SUPERFAST bus sprites: top_front, top_rear, horiz, side, iso_1..4)
 * - bus_exhaust_puff_sheet.png / arrows_strip.png
 *
 * Passenger sprites are intentionally cleared until the new passenger system is specified.
 */
class AssetManager(context: Context) {

  private val appContext = context.applicationContext
  private val androidAssets = appContext.assets

  private val busSprites = ConcurrentHashMap<Pair<VehicleColor, BusView>, ImageBitmap?>()
  private val parkedBusSprites = ConcurrentHashMap<Pair<VehicleColor, Int>, ImageBitmap>()
  private val orthoBusSprites = ConcurrentHashMap<String, ImageBitmap>()
  private val baseGreenBusBitmaps = ConcurrentHashMap<BusView, Pair<Bitmap, IntArray>>()
  private val drawableBitmaps = ConcurrentHashMap<Int, ImageBitmap>()

  @Volatile private var exhaustPuffSheet: ImageBitmap? = null
  @Volatile private var exhaustPuffLoaded = false
  private val passengerStrips = ConcurrentHashMap<VehicleColor, ImageBitmap>()
  private val passengerBusHeads = ConcurrentHashMap<VehicleColor, ImageBitmap>()
  @Volatile private var busHeadsLoaded = false

  private val recolorLock = Any()
  private val assetLoadLock = Any()

  @Volatile private var arrowsStrip: ImageBitmap? = null
  @Volatile private var arrowsStripLoaded = false
  @Volatile private var noAdsAnimSheet: ImageBitmap? = null
  @Volatile private var noAdsAnimLoaded = false
  @Volatile private var starterPackAnimSheet: ImageBitmap? = null
  @Volatile private var starterPackAnimLoaded = false
  @Volatile private var vipHelicopterBody: ImageBitmap? = null
  @Volatile private var vipHelicopterBodyLoaded = false
  @Volatile private var vipHelicopterRotorSheet: ImageBitmap? = null
  @Volatile private var vipHelicopterRotorLoaded = false

  private fun extractPixels(bmp: Bitmap?): IntArray? {
    bmp ?: return null
    return IntArray(bmp.width * bmp.height).also { pixels ->
      bmp.getPixels(pixels, 0, bmp.width, 0, 0, bmp.width, bmp.height)
    }
  }

  private fun loadArgbBitmap(fileName: String): Bitmap? {
    return try {
      androidAssets.open(fileName).use { stream ->
        val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
        BitmapFactory.decodeStream(stream, null, opts)?.let { decoded ->
          if (decoded.config == Bitmap.Config.ARGB_8888) decoded
          else decoded.copy(Bitmap.Config.ARGB_8888, false)
        }
      }
    } catch (_: IOException) {
      null
    }
  }

  private fun loadBitmap(fileName: String): ImageBitmap? {
    return loadArgbBitmap(fileName)?.asImageBitmap()
  }

  fun getRedWalkSheet(): ImageBitmap? = getPassenger3DSheet(VehicleColor.RED)

  fun getPassengerGrid(@Suppress("UNUSED_PARAMETER") color: VehicleColor): Pair<Int, Int> = 10 to 16

  fun getPassengerSprite(color: VehicleColor): ImageBitmap? = getPassenger3DSheet(color)

  fun getPassenger3DSheet(color: VehicleColor): ImageBitmap? {
    passengerStrips[color]?.let { return it }
    synchronized(recolorLock) {
      passengerStrips[color]?.let { return it }
      val bmp = loadBitmap("passenger_3d_${color.assetKey}.png") ?: return null
      passengerStrips[color] = bmp
      return bmp
    }
  }

  fun getPassenger3DBusHead(color: VehicleColor): ImageBitmap? {
    passengerBusHeads[color]?.let { return it }
    if (!busHeadsLoaded) {
      synchronized(recolorLock) {
        if (!busHeadsLoaded) {
          loadArgbBitmap("passenger_3d_bus_heads.png")?.let { strip ->
            val colors = VehicleColor.entries
            val cellW = strip.width / colors.size
            val cellH = strip.height
            if (cellW > 0 && cellH > 0) {
              colors.forEachIndexed { idx, c ->
                val slice = Bitmap.createBitmap(strip, idx * cellW, 0, cellW, cellH)
                passengerBusHeads[c] = slice.asImageBitmap()
              }
            }
          }
          busHeadsLoaded = true
        }
      }
    }
    return passengerBusHeads[color]
  }

  fun getParkedBusSprite(color: VehicleColor, capacity: Int = 16): ImageBitmap {
    val tier = IsoBusSpriteFactory.parkedBusTierForCapacity(capacity)
    val key = color to tier
    parkedBusSprites[key]?.let { return it }
    synchronized(recolorLock) {
      parkedBusSprites[key]?.let { return it }
      val rendered = IsoBusSpriteFactory.renderParkedBus(color, capacity)
      parkedBusSprites[key] = rendered
      return rendered
    }
  }

  fun getWaitingBayBusSprite(color: VehicleColor, capacity: Int = 16): ImageBitmap? {
    return getParkedBusSprite(color, capacity)
  }

  fun getBusExitBlurSheet(color: VehicleColor): ImageBitmap? {
    return getBusSprite(color, BusView.SIDE)
  }

  fun getBusTurnSheet(color: VehicleColor): ImageBitmap? {
    return getBusSprite(color, BusView.ISO_2)
  }

  fun getBusSunroofSheet(color: VehicleColor, capacity: Int = 16): ImageBitmap? {
    return getWaitingBayBusSprite(color, capacity)
  }

  fun getExhaustPuffSheet(): ImageBitmap? {
    if (!exhaustPuffLoaded) {
      synchronized(assetLoadLock) {
        if (!exhaustPuffLoaded) {
          exhaustPuffSheet = loadBitmap("bus_exhaust_puff_sheet.png")
          exhaustPuffLoaded = true
        }
      }
    }
    return exhaustPuffSheet
  }

  private fun ensureGreenBusBase(view: BusView): Pair<Bitmap, IntArray>? {
    baseGreenBusBitmaps[view]?.let { return it }
    synchronized(recolorLock) {
      baseGreenBusBitmaps[view]?.let { return it }
      val bmp = loadArgbBitmap("bus_green_${view.key}.png") ?: return null
      busSprites.putIfAbsent(VehicleColor.GREEN to view, bmp.asImageBitmap())
      val pixels = extractPixels(bmp) ?: return null
      val pair = bmp to pixels
      baseGreenBusBitmaps[view] = pair
      return pair
    }
  }

  fun getBusSprite(color: VehicleColor, view: BusView): ImageBitmap? {
    val key = color to view
    busSprites[key]?.let { return it }

    synchronized(recolorLock) {
      busSprites[key]?.let { return it }

      if (view == BusView.ISO_1 || view == BusView.ISO_2 || view == BusView.ISO_3 || view == BusView.ISO_4) {
        val isoRendered = IsoBusSpriteFactory.renderIsoBus(color, view)
        busSprites[key] = isoRendered
        return isoRendered
      }

      // Load exact full-HD bus sprite if present in assets
      loadBitmap("bus_${color.assetKey}_${view.key}.png")?.let { exact ->
        busSprites[key] = exact
        return exact
      }

      // Fallback: derive from the green bus sprite for any unbundled color (e.g. cyan)
      val (baseBmp, basePixels) = ensureGreenBusBase(view) ?: return null
      val recolored = recolorGreenBusPixels(basePixels, color)
      val outBmp = Bitmap.createBitmap(baseBmp.width, baseBmp.height, Bitmap.Config.ARGB_8888)
      outBmp.setPixels(recolored, 0, baseBmp.width, 0, 0, baseBmp.width, baseBmp.height)
      val img = outBmp.asImageBitmap()
      busSprites[key] = img
      return img
    }
  }

  fun getBestIsoBusSprite(color: VehicleColor, preferred: BusView): ImageBitmap? {
    return getBusSprite(color, preferred)
      ?: getBusSprite(color, BusView.ISO_2)
      ?: getBusSprite(color, BusView.TOP_REAR)
  }

  data class OrthoSpriteSpec(
    val color: VehicleColor,
    val lengthInCells: Float,
    val widthInCells: Float = 0.84f,
    val isMystery: Boolean = false,
    val uprightMysteryGlyph: Boolean = true,
    val angleDeg: Float? = null,
    val isRotate: Boolean = false,
    val rotateAnglePhaseDeg: Int = 0,
  )

  fun getOrthoBusSprite(
    color: VehicleColor,
    angleDeg: Float,
    lengthInCells: Float,
    widthInCells: Float = 0.84f,
    isMystery: Boolean = false,
    uprightMysteryGlyph: Boolean = true,
    isRotate: Boolean = false,
  ): ImageBitmap {
    val normAngle = (((angleDeg % 360f) + 360f) % 360f)
    val qAngle = ((normAngle / 15f).roundToInt() * 15) % 360
    val qLen = (lengthInCells * 100f).roundToInt()
    val qWid = (widthInCells * 100f).roundToInt()
    val colorKey =
      when {
        isMystery && isRotate -> "MYSTERY_ROT"
        isMystery -> if (uprightMysteryGlyph) "MYSTERY_UP" else "MYSTERY_LOCAL"
        isRotate -> "${color.name}_ROT"
        else -> color.name
      }
    val key = "${colorKey}_${qAngle}_${qLen}_${qWid}"
    orthoBusSprites[key]?.let { return it }
    val rendered =
      IsoBusSpriteFactory.renderOrthoBus(
        busColor = color,
        angleDeg = qAngle.toFloat(),
        lengthInCells = qLen / 100f,
        widthInCells = qWid / 100f,
        isMystery = isMystery,
        uprightMysteryGlyph = uprightMysteryGlyph,
        isRotate = isRotate,
      )
    return orthoBusSprites.putIfAbsent(key, rendered) ?: rendered
  }

  fun prewarmOrthoBusSprites(specs: Collection<OrthoSpriteSpec>) {
    if (specs.isEmpty()) return
    val seenKeys = HashSet<String>(specs.size * 2)
    for (spec in specs) {
      val qLen = (spec.lengthInCells * 100f).roundToInt()
      val qWid = (spec.widthInCells * 100f).roundToInt()
      val colorKey =
        when {
          spec.isMystery && spec.isRotate -> "MYSTERY_ROT"
          spec.isMystery -> if (spec.uprightMysteryGlyph) "MYSTERY_UP" else "MYSTERY_LOCAL"
          spec.isRotate -> "${spec.color.name}_ROT"
          else -> spec.color.name
        }
      val archKey = "${colorKey}_${qLen}_${qWid}"
      val targetAngle = spec.angleDeg
      if (targetAngle != null) {
        val normAngle = (((targetAngle % 360f) + 360f) % 360f)
        val qAngle = ((normAngle / 15f).roundToInt() * 15) % 360
        val key = "${archKey}_${qAngle}"
        if (!seenKeys.add(key) || orthoBusSprites.containsKey(key)) continue
        val rendered =
          IsoBusSpriteFactory.renderOrthoBus(
            busColor = spec.color,
            angleDeg = qAngle.toFloat(),
            lengthInCells = qLen / 100f,
            widthInCells = qWid / 100f,
            isMystery = spec.isMystery,
            uprightMysteryGlyph = spec.uprightMysteryGlyph,
            isRotate = spec.isRotate,
          )
        orthoBusSprites.putIfAbsent(key, rendered)
      } else {
        val phase = ((spec.rotateAnglePhaseDeg % 30) + 30) % 30
        if (!seenKeys.add("${archKey}_ALL_${phase}")) continue
        for (qAngle in phase until 360 step 30) {
          val key = "${archKey}_${qAngle}"
          if (orthoBusSprites.containsKey(key)) continue
          val rendered =
            IsoBusSpriteFactory.renderOrthoBus(
              busColor = spec.color,
              angleDeg = qAngle.toFloat(),
              lengthInCells = qLen / 100f,
              widthInCells = qWid / 100f,
              isMystery = spec.isMystery,
              uprightMysteryGlyph = spec.uprightMysteryGlyph,
              isRotate = spec.isRotate,
            )
          orthoBusSprites.putIfAbsent(key, rendered)
        }
      }
    }
  }

  fun getCachedDrawableBitmap(@DrawableRes resId: Int): ImageBitmap? = drawableBitmaps[resId]

  fun getOrLoadDrawableBitmap(@DrawableRes resId: Int): ImageBitmap? {
    drawableBitmaps[resId]?.let { return it }
    val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
    val decoded = BitmapFactory.decodeResource(appContext.resources, resId, opts) ?: return null
    val img = decoded.asImageBitmap()
    return drawableBitmaps.putIfAbsent(resId, img) ?: img
  }

  fun prewarmHomeAssets() {
    getNoAdsAnimSheet()
    getOrLoadDrawableBitmap(R.drawable.home_pink_passenger_sheet)
    getOrLoadDrawableBitmap(R.drawable.home_pink_boarding_sheet)
  }

  fun prewarmSharedGameplayAssets() {
    for (view in BusView.entries) {
      if (view == BusView.ISO_1 || view == BusView.ISO_2 || view == BusView.ISO_3 || view == BusView.ISO_4) continue
      ensureGreenBusBase(view)
    }
    getExhaustPuffSheet()
    getArrowsStrip()
    getVipHelicopterBody()
    getVipHelicopterRotorSheet()
    getPassenger3DBusHead(VehicleColor.BLUE)
    getOrLoadDrawableBitmap(R.drawable.ic_tutorial_hand)
  }

  fun prewarmLevelAssets(levelNumber: Int, state: GameUiState) {
    prewarmSharedGameplayAssets()
    val shape = trackShapeForLevel(levelNumber)
    getOrLoadDrawableBitmap(playBackgroundDrawableForLevel(levelNumber, shape))
    getOrLoadDrawableBitmap(roadDrawableForTrackShape(shape))

    if (state.tunnels.isNotEmpty() || levelNumber >= 9) {
      getOrLoadDrawableBitmap(R.drawable.img_tunnel_portal_purple)
      getOrLoadDrawableBitmap(R.drawable.img_tunnel_portal_purple_frame)
      getOrLoadDrawableBitmap(R.drawable.img_tunnel_glossy_purple_back)
      getOrLoadDrawableBitmap(R.drawable.img_tunnel_glossy_purple_frame)
    }

    val usedColors = HashSet<VehicleColor>(12)
    val parkedPairs = HashSet<Pair<VehicleColor, Int>>(16)
    val nonOrthoViews = HashSet<Pair<VehicleColor, BusView>>(24)

    for (p in state.passengers) {
      usedColors.add(p.color)
    }
    for (v in state.vehicles) {
      usedColors.add(v.color)
      parkedPairs.add(v.color to v.capacity)
      if (!state.isOrthographicLot) {
        val pref =
          when (v.direction) {
            Direction.RIGHT, Direction.UP_RIGHT -> BusView.ISO_1
            Direction.DOWN, Direction.DOWN_RIGHT -> BusView.ISO_2
            Direction.LEFT, Direction.DOWN_LEFT -> BusView.ISO_3
            Direction.UP, Direction.UP_LEFT -> BusView.ISO_4
          }
        nonOrthoViews.add(v.color to pref)
      }
    }
    for (t in state.tunnels) {
      for (q in t.queue) {
        usedColors.add(q.color)
        parkedPairs.add(q.color to q.capacity)
        if (!state.isOrthographicLot) {
          val pref =
            when (q.direction) {
              Direction.RIGHT, Direction.UP_RIGHT -> BusView.ISO_1
              Direction.DOWN, Direction.DOWN_RIGHT -> BusView.ISO_2
              Direction.LEFT, Direction.DOWN_LEFT -> BusView.ISO_3
              Direction.UP, Direction.UP_LEFT -> BusView.ISO_4
            }
          nonOrthoViews.add(q.color to pref)
        }
      }
    }

    for (color in usedColors) {
      getPassenger3DSheet(color)
      getPassenger3DBusHead(color)
      getBusSprite(color, BusView.HORIZ)
      getBusSprite(color, BusView.TOP_FRONT)
      getBusSprite(color, BusView.TOP_REAR)
      getBusSprite(color, BusView.SIDE)
    }
    for ((color, cap) in parkedPairs) {
      getParkedBusSprite(color, cap)
    }
    if (state.isOrthographicLot) {
      val specs = buildList {
        for (v in state.vehicles) {
          val normAng = (((v.effectiveAngleDeg % 360f) + 360f) % 360f)
          val q15 = ((kotlin.math.round(normAng / 15f).toInt()) * 15) % 360
          val phase = q15 % 30
          val ang = if (v.isRotate) null else v.effectiveAngleDeg
          add(OrthoSpriteSpec(v.color, v.lengthInCells, v.widthInCells, v.isMystery, state.uprightMysteryGlyph, ang, v.isRotate, phase))
          if (v.isMystery) {
            add(OrthoSpriteSpec(v.color, v.lengthInCells, v.widthInCells, false, state.uprightMysteryGlyph, ang, v.isRotate, phase))
          }
        }
        for (t in state.tunnels) {
          for (q in t.queue) {
            add(
              OrthoSpriteSpec(
                color = q.color,
                lengthInCells = q.lengthOverrideCells ?: vehicleLengthForCapacity(q.capacity),
                widthInCells = q.widthOverrideCells ?: 0.84f,
                isMystery = false,
                angleDeg = q.direction.angleDeg,
              )
            )
          }
        }
      }
      prewarmOrthoBusSprites(specs)
    } else {
      for ((color, view) in nonOrthoViews) {
        getBestIsoBusSprite(color, view)
      }
    }
  }

  fun prewarmLevelDefinitionHint(levelDef: LevelDefinition) {
    prewarmSharedGameplayAssets()
    val shape = trackShapeForLevel(levelDef.levelNumber)
    getOrLoadDrawableBitmap(playBackgroundDrawableForLevel(levelDef.levelNumber, shape))
    getOrLoadDrawableBitmap(roadDrawableForTrackShape(shape))
    if (levelDef.tunnels.isNotEmpty() || levelDef.levelNumber >= 9) {
      getOrLoadDrawableBitmap(R.drawable.img_tunnel_portal_purple)
      getOrLoadDrawableBitmap(R.drawable.img_tunnel_portal_purple_frame)
      getOrLoadDrawableBitmap(R.drawable.img_tunnel_glossy_purple_back)
      getOrLoadDrawableBitmap(R.drawable.img_tunnel_glossy_purple_frame)
    }

    val usedColors = HashSet<VehicleColor>(12)
    val parkedPairs = HashSet<Pair<VehicleColor, Int>>(16)
    for (c in levelDef.passengerSequence) usedColors.add(c)
    for (v in levelDef.vehicles) {
      usedColors.add(v.color)
      parkedPairs.add(v.color to v.capacity)
    }
    levelDef.busBelt?.buses?.forEach { b ->
      usedColors.add(b.color)
      parkedPairs.add(b.color to b.capacity)
    }
    for (t in levelDef.tunnels) {
      for (q in t.queue) {
        usedColors.add(q.color)
        parkedPairs.add(q.color to q.capacity)
      }
    }

    for (color in usedColors) {
      getPassenger3DSheet(color)
      getPassenger3DBusHead(color)
    }
    for ((color, cap) in parkedPairs) {
      getParkedBusSprite(color, cap)
    }
    if (levelDef.isOrthographicLot) {
      val specs = buildList {
        for (v in levelDef.vehicles) {
          val effAngle = v.customAngleDeg ?: v.direction.angleDeg
          val normAng = (((effAngle % 360f) + 360f) % 360f)
          val q15 = ((kotlin.math.round(normAng / 15f).toInt()) * 15) % 360
          val phase = q15 % 30
          val len = v.lengthOverrideCells ?: vehicleLengthForCapacity(v.capacity)
          val wid = v.widthOverrideCells ?: 0.84f
          val ang = if (v.isRotate) null else effAngle
          add(OrthoSpriteSpec(v.color, len, wid, v.isMystery, levelDef.uprightMysteryGlyph, ang, v.isRotate, phase))
          if (v.isMystery) {
            add(OrthoSpriteSpec(v.color, len, wid, false, levelDef.uprightMysteryGlyph, ang, v.isRotate, phase))
          }
        }
        for (t in levelDef.tunnels) {
          for (q in t.queue) {
            add(
              OrthoSpriteSpec(
                color = q.color,
                lengthInCells = q.lengthOverrideCells ?: vehicleLengthForCapacity(q.capacity),
                widthInCells = q.widthOverrideCells ?: 0.84f,
                isMystery = false,
                angleDeg = q.direction.angleDeg,
              )
            )
          }
        }
      }
      prewarmOrthoBusSprites(specs)
    }
  }

  fun getArrowsStrip(): ImageBitmap? {
    if (!arrowsStripLoaded) {
      synchronized(assetLoadLock) {
        if (!arrowsStripLoaded) {
          arrowsStrip = loadBitmap("arrows_strip.png")
          arrowsStripLoaded = true
        }
      }
    }
    return arrowsStrip
  }

  fun getNoAdsAnimSheet(): ImageBitmap? {
    if (!noAdsAnimLoaded) {
      synchronized(assetLoadLock) {
        if (!noAdsAnimLoaded) {
          noAdsAnimSheet = loadBitmap("no_ads_anim_sheet.png")
          noAdsAnimLoaded = true
        }
      }
    }
    return noAdsAnimSheet
  }

  fun getStarterPackAnimSheet(): ImageBitmap? {
    if (!starterPackAnimLoaded) {
      synchronized(assetLoadLock) {
        if (!starterPackAnimLoaded) {
          starterPackAnimSheet = loadBitmap("starter_pack_anim_sheet.png")
          starterPackAnimLoaded = true
        }
      }
    }
    return starterPackAnimSheet
  }

  fun getVipHelicopterBody(): ImageBitmap? {
    if (!vipHelicopterBodyLoaded) {
      synchronized(assetLoadLock) {
        if (!vipHelicopterBodyLoaded) {
          vipHelicopterBody = loadBitmap("vip_helicopter_body.png")
          vipHelicopterBodyLoaded = true
        }
      }
    }
    return vipHelicopterBody
  }

  fun getVipHelicopterRotorSheet(): ImageBitmap? {
    if (!vipHelicopterRotorLoaded) {
      synchronized(assetLoadLock) {
        if (!vipHelicopterRotorLoaded) {
          vipHelicopterRotorSheet = loadBitmap("vip_helicopter_rotor_sheet.png")
          vipHelicopterRotorLoaded = true
        }
      }
    }
    return vipHelicopterRotorSheet
  }

  companion object {
    @Volatile private var instance: AssetManager? = null

    fun getInstance(context: Context): AssetManager {
      return instance
        ?: synchronized(this) {
          instance ?: AssetManager(context.applicationContext).also { instance = it }
        }
    }
  }
}

internal fun targetRgbForPassenger(color: VehicleColor): Triple<Float, Float, Float> {
  return when (color) {
    VehicleColor.PURPLE -> Triple(0.57f, 0.27f, 0.93f)
    VehicleColor.WHITE -> Triple(0.95f, 0.97f, 1.00f)
    VehicleColor.GREEN -> Triple(0.48f, 0.86f, 0.10f)
    VehicleColor.CYAN -> Triple(0.12f, 0.85f, 0.96f)
    VehicleColor.RED -> Triple(0.95f, 0.24f, 0.37f)
    VehicleColor.PINK -> Triple(0.97f, 0.32f, 0.65f)
    VehicleColor.BLUE -> Triple(0.15f, 0.54f, 0.98f)
    VehicleColor.YELLOW -> Triple(1.00f, 0.86f, 0.10f)
    VehicleColor.ORANGE -> Triple(0.99f, 0.50f, 0.08f)
    VehicleColor.BROWN -> Triple(0.58f, 0.33f, 0.24f)
  }
}

private data class ChibiRamp(
  val shR: Float, val shG: Float, val shB: Float,
  val midR: Float, val midG: Float, val midB: Float,
  val litR: Float, val litG: Float, val litB: Float,
)

private fun chibiRampFor(color: VehicleColor): ChibiRamp {
  return when (color) {
    VehicleColor.RED -> ChibiRamp(0.68f, 0.12f, 0.22f, 0.95f, 0.24f, 0.37f, 1.00f, 0.38f, 0.50f)
    VehicleColor.PINK -> ChibiRamp(0.68f, 0.12f, 0.42f, 0.97f, 0.32f, 0.65f, 1.00f, 0.48f, 0.76f)
    VehicleColor.BLUE -> ChibiRamp(0.08f, 0.34f, 0.72f, 0.15f, 0.54f, 0.98f, 0.28f, 0.68f, 1.00f)
    VehicleColor.GREEN -> ChibiRamp(0.26f, 0.58f, 0.04f, 0.48f, 0.86f, 0.10f, 0.62f, 0.94f, 0.22f)
    VehicleColor.YELLOW -> ChibiRamp(0.80f, 0.56f, 0.04f, 1.00f, 0.86f, 0.10f, 1.00f, 0.94f, 0.26f)
    VehicleColor.PURPLE -> ChibiRamp(0.38f, 0.12f, 0.72f, 0.57f, 0.27f, 0.93f, 0.68f, 0.42f, 0.98f)
    VehicleColor.CYAN -> ChibiRamp(0.06f, 0.56f, 0.72f, 0.12f, 0.85f, 0.96f, 0.30f, 0.96f, 1.00f)
    VehicleColor.ORANGE -> ChibiRamp(0.76f, 0.30f, 0.02f, 0.99f, 0.50f, 0.08f, 1.00f, 0.64f, 0.20f)
    VehicleColor.BROWN -> ChibiRamp(0.38f, 0.20f, 0.14f, 0.58f, 0.33f, 0.24f, 0.68f, 0.44f, 0.34f)
    VehicleColor.WHITE -> ChibiRamp(0.62f, 0.67f, 0.76f, 0.92f, 0.94f, 0.97f, 0.99f, 0.99f, 1.00f)
  }
}

/**
 * Recolors ONLY the sky-blue 3D clay body of `mascot_blue_sheet.png` into [color] while
 * keeping black eyes, white specular eye shines, dark eyebrows/outlines, and pink/red smiles untouched.
 */
internal fun recolorBlueMascotSheetPixels(srcPixels: IntArray, color: VehicleColor): IntArray {
  if (color == VehicleColor.BLUE) return srcPixels.copyOf()

  val (tr, tg, tb) = targetRgbForPassenger(color)
  val isWhite = color == VehicleColor.WHITE
  val out = IntArray(srcPixels.size)

  for (i in srcPixels.indices) {
    val px = srcPixels[i]
    val a = (px ushr 24) and 0xFF
    if (a == 0) {
      out[i] = 0
      continue
    }

    val r = ((px ushr 16) and 0xFF) / 255f
    val g = ((px ushr 8) and 0xFF) / 255f
    val b = (px and 0xFF) / 255f

    val maxC = maxOf(r, maxOf(g, b))
    val minC = minOf(r, minOf(g, b))
    val blueLead = (b - r).coerceAtLeast(0f)

    // Keep neutral dark eyes/brows, neutral white eye shines, and warm pink/red mouth interior untouched
    if (blueLead <= 0.05f || b != maxC) {
      out[i] = px
      continue
    }

    val weight = ((blueLead - 0.05f) / 0.16f).coerceIn(0f, 1f)
    val coolSheen = (g - r).coerceAtLeast(0f)
    val spec = (minC * 0.85f + coolSheen * 0.16f).coerceIn(0f, 0.92f)
    val lum =
      if (isWhite) {
        if (maxC < 0.28f) {
          maxC * 1.05f
        } else {
          val t = ((maxC - 0.28f) / 0.70f).coerceIn(0f, 1f)
          0.34f + 0.64f * (1f - (1f - t) * (1f - t))
        }
      } else {
        (maxC * 0.96f).coerceIn(0f, 1f)
      }

    val invSpec = 1f - spec
    val targetR = ((lum * tr) * invSpec + spec).coerceIn(0f, 1f)
    val targetG = ((lum * tg) * invSpec + spec).coerceIn(0f, 1f)
    val targetB = ((lum * tb) * invSpec + spec).coerceIn(0f, 1f)

    val outR = (r + (targetR - r) * weight).coerceIn(0f, 1f)
    val outG = (g + (targetG - g) * weight).coerceIn(0f, 1f)
    val outB = (b + (targetB - b) * weight).coerceIn(0f, 1f)

    out[i] =
      (a shl 24) or
        ((outR * 255f).roundToInt() shl 16) or
        ((outG * 255f).roundToInt() shl 8) or
        (outB * 255f).roundToInt()
  }
  return out
}

/**
 * Polishes the pearl-white chibi sprite strip so shadows stay clean cool silver while lit tops stay crisp white.
 */
internal fun enhanceWhiteWalkSheetPixels(srcPixels: IntArray): IntArray {
  val out = IntArray(srcPixels.size)
  for (i in srcPixels.indices) {
    val px = srcPixels[i]
    val a = (px ushr 24) and 0xFF
    if (a == 0) {
      out[i] = 0
      continue
    }
    val r = ((px ushr 16) and 0xFF) / 255f
    val g = ((px ushr 8) and 0xFF) / 255f
    val b = (px and 0xFF) / 255f
    val lum = maxOf(r, maxOf(g, b))
    val outR: Float
    val outG: Float
    val outB: Float
    if (lum < 0.26f) {
      val s = (lum / 0.26f).coerceIn(0f, 1f)
      outR = 0.22f + 0.36f * s
      outG = 0.25f + 0.38f * s
      outB = 0.32f + 0.40f * s
    } else {
      val t = ((lum - 0.26f) / 0.67f).coerceIn(0f, 1f)
      val smooth = t * (0.72f + 0.28f * t)
      outR = 0.58f + (0.99f - 0.58f) * smooth
      outG = 0.63f + (0.99f - 0.63f) * smooth
      outB = 0.72f + (1.00f - 0.72f) * smooth
    }
    out[i] =
      (a shl 24) or
        ((outR.coerceIn(0f, 1f) * 255f).roundToInt() shl 16) or
        ((outG.coerceIn(0f, 1f) * 255f).roundToInt() shl 8) or
        (outB.coerceIn(0f, 1f) * 255f).roundToInt()
  }
  return out
}

/**
 * Shades the clean green 3D chibi sprite sheet pixel array into [color] using a rich 3-stop
 * saturated color ramp (deep shadow -> rich midtone -> bright saturated highlight) so every
 * passenger preserves crisp 3D depth with zero chalky white wash.
 */
internal fun recolorGreenWalkSheetPixels(srcPixels: IntArray, color: VehicleColor): IntArray {
  val ramp = chibiRampFor(color)
  val isWhite = color == VehicleColor.WHITE
  val out = IntArray(srcPixels.size)

  for (i in srcPixels.indices) {
    val px = srcPixels[i]
    val a = (px ushr 24) and 0xFF
    if (a == 0) {
      out[i] = 0
      continue
    }

    val r = ((px ushr 16) and 0xFF) / 255f
    val g = ((px ushr 8) and 0xFF) / 255f
    val b = (px and 0xFF) / 255f

    val maxC = maxOf(r, maxOf(g, b))
    val minC = minOf(r, minOf(g, b))
    val signal = (maxC * 0.76f + r * 0.24f).coerceIn(0f, 1f)

    var outR: Float
    var outG: Float
    var outB: Float

    if (signal < 0.16f) {
      val s = (signal / 0.16f).coerceIn(0f, 1f)
      val scale = 0.25f + 0.75f * s
      outR = ramp.shR * scale
      outG = ramp.shG * scale
      outB = ramp.shB * scale
    } else {
      val t = ((signal - 0.16f) / 0.78f).coerceIn(0f, 1f)
      if (t <= 0.56f) {
        val u = (t / 0.56f).coerceIn(0f, 1f)
        outR = ramp.shR + (ramp.midR - ramp.shR) * u
        outG = ramp.shG + (ramp.midG - ramp.shG) * u
        outB = ramp.shB + (ramp.midB - ramp.shB) * u
      } else {
        val u = ((t - 0.56f) / 0.44f).coerceIn(0f, 1f)
        outR = ramp.midR + (ramp.litR - ramp.midR) * u
        outG = ramp.midG + (ramp.litG - ramp.midG) * u
        outB = ramp.midB + (ramp.litB - ramp.midB) * u
      }
      if (!isWhite && signal > 0.88f && minC > 0.14f) {
        val pin = (((signal - 0.88f) / 0.12f) * 0.07f).coerceIn(0f, 0.07f)
        outR = outR + (1f - outR) * pin
        outG = outG + (1f - outG) * pin
        outB = outB + (1f - outB) * pin
      }
    }

    out[i] =
      (a shl 24) or
        ((outR.coerceIn(0f, 1f) * 255f).roundToInt() shl 16) or
        ((outG.coerceIn(0f, 1f) * 255f).roundToInt() shl 8) or
        (outB.coerceIn(0f, 1f) * 255f).roundToInt()
  }
  return out
}

/**
 * Selectively recolors green-painted body panels of a bus sprite sheet into [color] while
 * keeping dark windows, black tires, chrome rims, headlights, taillights, and white chevrons intact.
 */
internal fun recolorGreenBusPixels(srcPixels: IntArray, color: VehicleColor): IntArray {
  if (color == VehicleColor.GREEN) return srcPixels.copyOf()

  val (tr, tg, tb) = targetRgbForPassenger(color)
  val isWhite = color == VehicleColor.WHITE
  val out = IntArray(srcPixels.size)

  for (i in srcPixels.indices) {
    val px = srcPixels[i]
    val a = (px ushr 24) and 0xFF
    if (a == 0) {
      out[i] = 0
      continue
    }

    val r = ((px ushr 16) and 0xFF) / 255f
    val g = ((px ushr 8) and 0xFF) / 255f
    val b = (px and 0xFF) / 255f

    val maxC = maxOf(r, maxOf(g, b))
    val minC = minOf(r, minOf(g, b))
    val chroma = maxC - minC

    // Detect green paint (g dominates b and is stronger than r)
    val greenLead = (g - b).coerceAtLeast(0f)
    val greenVsRed = (g - r * 0.96f).coerceAtLeast(0f)
    val isGreenPaint = chroma > 0.08f && g == maxC && greenLead > 0.08f && greenVsRed > 0.02f

    if (!isGreenPaint) {
      out[i] = px
      continue
    }

    val weight = ((greenLead - 0.08f) / 0.22f).coerceIn(0f, 1f)
    val spec = (minC * 0.45f).coerceIn(0f, 0.35f)
    val lum =
      if (isWhite) {
        val t = ((maxC - 0.25f) / 0.72f).coerceIn(0f, 1f)
        0.34f + 0.64f * (1f - (1f - t) * (1f - t))
      } else {
        (0.14f + 0.86f * maxC).coerceIn(0f, 1f)
      }
    val invSpec = 1f - spec
    val targetR = ((lum * tr) * invSpec + spec).coerceIn(0f, 1f)
    val targetG = ((lum * tg) * invSpec + spec).coerceIn(0f, 1f)
    val targetB = ((lum * tb) * invSpec + spec).coerceIn(0f, 1f)

    val outR = (r + (targetR - r) * weight).coerceIn(0f, 1f)
    val outG = (g + (targetG - g) * weight).coerceIn(0f, 1f)
    val outB = (b + (targetB - b) * weight).coerceIn(0f, 1f)

    out[i] =
      (a shl 24) or
        ((outR * 255f).roundToInt() shl 16) or
        ((outG * 255f).roundToInt() shl 8) or
        (outB * 255f).roundToInt()
  }
  return out
}

@DrawableRes
fun playBackgroundDrawableForLevel(levelNumber: Int, trackShape: TrackLoopShape): Int =
  when {
    levelNumber >= 21 -> R.drawable.game_play_bg_level21
    trackShape == TrackLoopShape.LEVEL11_CREAM_OVAL ||
      trackShape == TrackLoopShape.LEVEL12_CREAM_EYE ||
      trackShape == TrackLoopShape.LEVEL13_CREAM_BOOT ||
      trackShape == TrackLoopShape.LEVEL14_CREAM_TRIANGLE ->
      R.drawable.game_play_bg_level11
    else -> R.drawable.game_play_bg_clean
  }

@DrawableRes
fun roadDrawableForTrackShape(trackShape: TrackLoopShape): Int =
  when (trackShape) {
    TrackLoopShape.LEVEL1_OVAL -> R.drawable.game_road_loop_level1_2_bluegrey
    TrackLoopShape.LEVEL2_BLUEGREY_OVAL -> R.drawable.game_road_loop_level1_2_bluegrey
    TrackLoopShape.LEVEL2_ROUNDED_OVAL -> R.drawable.game_rounded_road_loop_level2
    TrackLoopShape.LEVEL4_HEART_LOOP -> R.drawable.game_road_loop_level4
    TrackLoopShape.LEVEL5_BOOT_LOOP -> R.drawable.game_road_loop_level5
    TrackLoopShape.LEVEL6_7_HEART_LOOP -> R.drawable.game_road_loop_level6_7_heart
    TrackLoopShape.LEVEL8_TRIANGLE_LOOP -> R.drawable.game_road_loop_level8
    TrackLoopShape.LEVEL11_CREAM_OVAL -> R.drawable.game_road_loop_level11
    TrackLoopShape.LEVEL12_CREAM_EYE -> R.drawable.game_road_loop_level12
    TrackLoopShape.LEVEL13_CREAM_BOOT -> R.drawable.game_road_loop_level13
    TrackLoopShape.LEVEL14_CREAM_TRIANGLE -> R.drawable.game_road_loop_level14
    TrackLoopShape.LEVEL25_CREAM_SMILE -> R.drawable.game_road_loop_level25
  }

@Composable
fun rememberAssetManager(): AssetManager {
  val context = LocalContext.current.applicationContext
  return remember(context) { AssetManager.getInstance(context) }
}
