package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.R
import com.example.game.AssetManager
import com.example.game.BoosterType
import com.example.game.GameOutcome
import com.example.game.GameUiState
import com.example.game.GameViewModel
import com.example.game.TrackLoopShape
import com.example.game.playBackgroundDrawableForLevel
import com.example.game.rememberAssetManager
import com.example.game.roadDrawableForTrackShape
import com.example.game.trackShapeForLevel
import com.example.game.vehicleLengthForCapacity
import com.example.ui.components.BoardUnlockedDialog
import com.example.ui.components.BoosterPurchaseDialog
import com.example.ui.components.CoinPill
import com.example.ui.components.ConveyorTrackView
import com.example.ui.components.ConveyorUnlockedDialog
import com.example.ui.components.DesertSceneUnlockedDialog
import com.example.ui.components.HelpDialog
import com.example.ui.components.LevelWinConfettiOverlay
import com.example.ui.components.LoseLevelDialog
import com.example.ui.components.MysteryTruckUnlockedDialog
import com.example.ui.components.NewSceneUnlockedDialog
import com.example.ui.components.NotEnoughCoinsBannerOverlay
import com.example.ui.components.ParkingLotCanvas
import com.example.ui.components.PauseDialog
import com.example.ui.components.PlayfieldEffectsOverlay
import com.example.ui.components.RefreshUnlockedDialog
import com.example.ui.components.RemoveUnlockedDialog
import com.example.ui.components.ShopDialog
import com.example.ui.components.TunnelUnlockedDialog
import com.example.ui.components.UnlockSlotDialog
import com.example.ui.components.WaitingSlotsRow
import com.example.ui.components.WinLevelDialog
import com.example.ui.theme.FredokaFontFamily
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.LilitaOneFontFamily

@Composable
fun GameScreen(
  viewModel: GameViewModel,
  onNavigateHome: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val uiStateState = viewModel.uiState.collectAsStateWithLifecycle()

  val outcome by remember { derivedStateOf { uiStateState.value.outcome } }
  val levelNumber by remember { derivedStateOf { uiStateState.value.levelNumber } }
  val gridCols by remember { derivedStateOf { uiStateState.value.gridCols } }
  val gridRows by remember { derivedStateOf { uiStateState.value.gridRows } }
  val totalSlots by remember { derivedStateOf { uiStateState.value.slots.size } }
  val isOrthographicLot by remember { derivedStateOf { uiStateState.value.isOrthographicLot } }
  val uprightMysteryGlyph by remember { derivedStateOf { uiStateState.value.uprightMysteryGlyph } }
  val hasVehicles by remember { derivedStateOf { uiStateState.value.vehicles.isNotEmpty() } }
  val showLaneDebug by remember { derivedStateOf { uiStateState.value.showLaneDebug } }
  val passengerSizeScale by remember { derivedStateOf { uiStateState.value.passengerSizeScale } }
  val passengerHeadScale by remember { derivedStateOf { uiStateState.value.passengerHeadScale } }
  val passengerWidthScale by remember { derivedStateOf { uiStateState.value.passengerWidthScale } }
  val passengerHeightScale by remember { derivedStateOf { uiStateState.value.passengerHeightScale } }
  val isVipSelectionActive by remember { derivedStateOf { uiStateState.value.isVipSelectionActive } }
  val coins by remember { derivedStateOf { uiStateState.value.coins } }
  val boardBoosters by remember { derivedStateOf { uiStateState.value.boardBoosters } }
  val refreshBoosters by remember { derivedStateOf { uiStateState.value.refreshBoosters } }
  val vipBoosters by remember { derivedStateOf { uiStateState.value.vipBoosters } }
  val showBoardBoosterHand by remember { derivedStateOf { uiStateState.value.showBoardBoosterHand } }
  val showRefreshBoosterHand by remember { derivedStateOf { uiStateState.value.showRefreshBoosterHand } }
  val showVipBoosterHand by remember { derivedStateOf { uiStateState.value.showVipBoosterHand } }
  val statusBannerText by remember { derivedStateOf { uiStateState.value.statusBannerText } }
  val starsEarned by remember { derivedStateOf { uiStateState.value.starsEarned } }
  val soundEnabled by remember { derivedStateOf { uiStateState.value.soundEnabled } }
  val vibrationEnabled by remember { derivedStateOf { uiStateState.value.vibrationEnabled } }
  val cloudSaveEnabled by remember { derivedStateOf { uiStateState.value.cloudSaveEnabled } }
  val languageLabel by remember { derivedStateOf { uiStateState.value.languageLabel } }
  val shopNotice by remember { derivedStateOf { uiStateState.value.shopNotice } }
  val showHelpDialog by remember { derivedStateOf { uiStateState.value.showHelpDialog } }
  val showMainShopDialog by remember { derivedStateOf { uiStateState.value.showMainShopDialog } }
  val activeBoosterShop by remember { derivedStateOf { uiStateState.value.activeBoosterShop } }
  val activeSlotUnlockIndex by remember { derivedStateOf { uiStateState.value.activeSlotUnlockIndex } }
  val showBoardUnlockedPopup by remember { derivedStateOf { uiStateState.value.showBoardUnlockedPopup } }
  val showRefreshUnlockedPopup by remember { derivedStateOf { uiStateState.value.showRefreshUnlockedPopup } }
  val showMysteryTruckUnlockedPopup by remember { derivedStateOf { uiStateState.value.showMysteryTruckUnlockedPopup } }
  val showRemoveUnlockedPopup by remember { derivedStateOf { uiStateState.value.showRemoveUnlockedPopup } }
  val showTunnelUnlockedPopup by remember { derivedStateOf { uiStateState.value.showTunnelUnlockedPopup } }
  val showNewSceneUnlockedPopup by remember { derivedStateOf { uiStateState.value.showNewSceneUnlockedPopup } }
  val showDesertSceneUnlockedPopup by remember { derivedStateOf { uiStateState.value.showDesertSceneUnlockedPopup } }
  val showConveyorUnlockedPopup by remember { derivedStateOf { uiStateState.value.showConveyorUnlockedPopup } }
  val showHardIntroOverlay by remember { derivedStateOf { uiStateState.value.showHardIntroOverlay } }
  val hardIntroEventId by remember { derivedStateOf { uiStateState.value.hardIntroEventId } }
  val showNotEnoughCoinsBanner by remember { derivedStateOf { uiStateState.value.showNotEnoughCoinsBanner } }
  val notEnoughCoinsEventId by remember { derivedStateOf { uiStateState.value.notEnoughCoinsEventId } }

  BackHandler {
    when {
      showBoardUnlockedPopup && levelNumber == 1 ->
        viewModel.confirmBoardUnlockedAndStartNextLevel()
      showRefreshUnlockedPopup && levelNumber == 2 ->
        viewModel.confirmRefreshUnlockedAndStartNextLevel()
      showMysteryTruckUnlockedPopup && levelNumber == 3 ->
        viewModel.confirmMysteryTruckUnlockedAndStartNextLevel()
      showRemoveUnlockedPopup && levelNumber == 4 ->
        viewModel.confirmRemoveUnlockedAndStartNextLevel()
      showTunnelUnlockedPopup && levelNumber == 8 ->
        viewModel.confirmTunnelUnlockedAndStartNextLevel()
      showNewSceneUnlockedPopup && levelNumber == 10 ->
        viewModel.confirmNewSceneUnlockedAndStartNextLevel()
      showDesertSceneUnlockedPopup && levelNumber == 20 ->
        viewModel.confirmDesertSceneUnlockedAndStartNextLevel()
      showConveyorUnlockedPopup && levelNumber == 21 ->
        viewModel.confirmConveyorUnlockedAndStartNextLevel()
      showHelpDialog -> viewModel.toggleHelp(false)
      showMainShopDialog -> viewModel.toggleMainShop(false)
      activeBoosterShop != null -> viewModel.dismissBoosterShop()
      activeSlotUnlockIndex != null -> viewModel.dismissSlotUnlock()
      isVipSelectionActive -> viewModel.cancelVipSelection()
      outcome == GameOutcome.PAUSED -> viewModel.resumeGame()
      outcome == GameOutcome.PLAYING -> viewModel.pauseGame()
      else -> onNavigateHome()
    }
  }

  var isScreenHeld by remember { mutableStateOf(false) }
  val canBoostSpeed =
    outcome == GameOutcome.PLAYING &&
      !showHelpDialog &&
      !showMainShopDialog &&
      activeBoosterShop == null &&
      activeSlotUnlockIndex == null &&
      !isVipSelectionActive
  val isSpeedBoosted = isScreenHeld && canBoostSpeed

  LaunchedEffect(isSpeedBoosted) {
    viewModel.setSpeedBoosted(isSpeedBoosted)
  }

  LaunchedEffect(outcome) {
    if (outcome != GameOutcome.PLAYING) return@LaunchedEffect
    var lastFrameNanos = withFrameNanos { it }
    while (true) {
      val nowNanos = withFrameNanos { it }
      val dt = ((nowNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
      lastFrameNanos = nowNanos
      viewModel.onFrame(dt)
    }
  }

  val context = LocalContext.current.applicationContext
  LaunchedEffect(levelNumber, isOrthographicLot, uprightMysteryGlyph, hasVehicles) {
    if (!isOrthographicLot || !hasVehicles) return@LaunchedEffect
    val snapshot = uiStateState.value
    val assets = AssetManager.getInstance(context)
    val specs = buildList {
      for (v in snapshot.vehicles) {
        val normAng = (((v.effectiveAngleDeg % 360f) + 360f) % 360f)
        val q15 = ((kotlin.math.round(normAng / 15f).toInt()) * 15) % 360
        val phase = q15 % 30
        val ang = if (v.isRotate) null else v.effectiveAngleDeg
        add(AssetManager.OrthoSpriteSpec(v.color, v.lengthInCells, v.widthInCells, v.isMystery, uprightMysteryGlyph, ang, v.isRotate, phase))
        if (v.isMystery) {
          add(AssetManager.OrthoSpriteSpec(v.color, v.lengthInCells, v.widthInCells, false, uprightMysteryGlyph, ang, v.isRotate, phase))
        }
      }
      for (t in snapshot.tunnels) {
        for (q in t.queue) {
          add(
            AssetManager.OrthoSpriteSpec(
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
    withContext(Dispatchers.Default) {
      assets.prewarmOrthoBusSprites(specs)
    }
  }

  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner, viewModel) {
    val observer =
      LifecycleEventObserver { _, event ->
        when (event) {
          Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
            viewModel.pauseHelicopterAudio()
            viewModel.saveMidLevelProgressIfActive()
          }
          Lifecycle.Event.ON_RESUME -> viewModel.resumeHelicopterAudioIfActive()
          else -> {}
        }
      }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      viewModel.setSpeedBoosted(false)
      viewModel.pauseHelicopterAudio()
    }
  }

  BoxWithConstraints(
    modifier =
      modifier
        .fillMaxSize()
        .background(Color(0xFF00B8FF))
        .pointerInput(Unit) {
          awaitPointerEventScope {
            while (true) {
              val event = awaitPointerEvent(PointerEventPass.Initial)
              isScreenHeld = event.changes.any { it.pressed }
            }
          }
        }
  ) {
    val screenH = maxHeight

    val trackShape = trackShapeForLevel(levelNumber)
    val assets = rememberAssetManager()

    // 1. Clean full-bleed gameplay background (sky + clouds, green park strip, waiting bays, curbs & corner bushes)
    val bgDrawableId = playBackgroundDrawableForLevel(levelNumber, trackShape)
    val prewarmedBgBitmap = remember(assets, bgDrawableId) { assets.getCachedDrawableBitmap(bgDrawableId) }
    if (prewarmedBgBitmap != null) {
      Image(
        bitmap = prewarmedBgBitmap,
        contentDescription = null,
        contentScale = ContentScale.FillBounds,
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      Image(
        painter = painterResource(id = bgDrawableId),
        contentDescription = null,
        contentScale = ContentScale.FillBounds,
        modifier = Modifier.fillMaxSize(),
      )
    }

    // 2. Glossy navy road loop & entry arms (Level 1 = oval, Level 4 = heart loop, Level 5 = boot loop, Level 11 = cream oval, Level 12 = cream eye, Level 13 = cream boot, Level 14 = cream triangle, Level 2/3/6+ = rounded-oval)
    val roadBoxHeightFraction =
      when (trackShape) {
        TrackLoopShape.LEVEL1_OVAL -> 0.320f
        TrackLoopShape.LEVEL2_BLUEGREY_OVAL -> 0.320f
        TrackLoopShape.LEVEL2_ROUNDED_OVAL -> 0.320f
        TrackLoopShape.LEVEL4_HEART_LOOP -> 0.324f
        TrackLoopShape.LEVEL5_BOOT_LOOP -> 0.326f
        TrackLoopShape.LEVEL6_7_HEART_LOOP -> 0.320f
        TrackLoopShape.LEVEL8_TRIANGLE_LOOP -> 0.326f
        TrackLoopShape.LEVEL11_CREAM_OVAL -> 0.3607f
        TrackLoopShape.LEVEL12_CREAM_EYE -> 0.3607f
        TrackLoopShape.LEVEL13_CREAM_BOOT -> 0.358f
        TrackLoopShape.LEVEL14_CREAM_TRIANGLE -> 0.355f
        TrackLoopShape.LEVEL25_CREAM_SMILE -> 0.355f
      }
    val roadDrawableId = roadDrawableForTrackShape(trackShape)
    val prewarmedRoadBitmap = remember(assets, roadDrawableId) { assets.getCachedDrawableBitmap(roadDrawableId) }
    Box(
      modifier =
        Modifier
          .align(Alignment.TopCenter)
          .fillMaxWidth()
          .height(screenH * roadBoxHeightFraction)
          .clipToBounds(),
    ) {
      if (prewarmedRoadBitmap != null) {
        Image(
          bitmap = prewarmedRoadBitmap,
          contentDescription = null,
          contentScale = ContentScale.FillBounds,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        Image(
          painter = painterResource(id = roadDrawableId),
          contentDescription = null,
          contentScale = ContentScale.FillBounds,
          modifier = Modifier.fillMaxSize(),
        )
      }
      AnimatedRoadBeltDashes(
        isPlaying = outcome == GameOutcome.PLAYING,
        isSpeedBoosted = isSpeedBoosted,
        trackShape = trackShape,
        modifier = Modifier.fillMaxSize(),
      )
    }

    ConveyorTrackView(
      stateProvider = { uiStateState.value },
      onViewportSized = { wDp, hDp -> viewModel.updateLaneViewport(wDp, hDp) },
      trackShape = trackShape,
      passengerSizeScale = passengerSizeScale,
      passengerHeadScale = passengerHeadScale,
      passengerWidthScale = passengerWidthScale,
      passengerHeightScale = passengerHeightScale,
      showLaneDebug = showLaneDebug,
      drawRoadDashes = false,
      modifier = Modifier.fillMaxSize(),
    )

    // 3. Waiting bays + Middle Parking Lot (3D isometric buses + tutorial hand) + driving/particles overlay
    val isWinterLevel = levelNumber >= 11
    ScopedWaitingSlotsOverlay(
      uiStateState = uiStateState,
      useWinterSlotLayout = isWinterLevel,
      onSlotTap = { slotIdx -> viewModel.onSlotTapped(slotIdx) },
    )

    ScopedParkingLotOverlay(
      uiStateState = uiStateState,
      useWinterSlotLayout = isWinterLevel,
      useGlossyPurpleGarages = levelNumber >= 13,
      onLotTap = { gx, gy -> viewModel.onLotTap(gx, gy) },
      modifier =
        Modifier
          .align(Alignment.TopCenter)
          .padding(top = screenH * (if (isWinterLevel) 0.448f else 0.452f))
          .fillMaxWidth()
          .height(screenH * (if (isWinterLevel) 0.465f else 0.455f)),
    )

    PlayfieldEffectsOverlay(
      stateProvider = { uiStateState.value },
      gridCols = gridCols,
      gridRows = gridRows,
      totalSlots = totalSlots,
      isOrthographicLot = isOrthographicLot,
      uprightMysteryGlyph = uprightMysteryGlyph,
      useWinterSlotLayout = isWinterLevel,
      passengerSizeScale = passengerSizeScale,
      passengerHeadScale = passengerHeadScale,
      passengerWidthScale = passengerWidthScale,
      passengerHeightScale = passengerHeightScale,
      modifier = Modifier.fillMaxSize(),
    )

    val screenW = maxWidth
    val hudW = minOf(screenW, 560.dp)
    val safeTop =
      maxOf(
        WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
        WindowInsets.displayCutout.asPaddingValues().calculateTopPadding(),
      )
    val levelTop = maxOf(screenH * 0.049f, safeTop + 6.dp)
    val sideRowTop = levelTop + screenH * 0.030f
    val sideMargin = hudW * 0.018f
    val levelW = hudW * 0.292f
    val levelH = levelW / 3.00f
    val coinW = hudW * 0.314f
    val coinVisualH = coinW * (108f / 363f)
    val coinTouchH = maxOf(coinVisualH, 48.dp)
    val pauseVisualW = hudW * 0.092f
    val pauseVisualH = pauseVisualW / 1.116f

    // 5. TOP HUD: Level N Banner (top-center) + Coins (left, lower) + Cyan Pause (right, lower)
    AnimatedVisibility(
      visible = !isVipSelectionActive,
      enter = fadeIn(tween(220)),
      exit = fadeOut(tween(180)),
      modifier =
        Modifier
          .align(Alignment.TopCenter)
          .width(hudW)
          .padding(horizontal = sideMargin),
    ) {
      Box(modifier = Modifier.fillMaxWidth()) {
      CoinPill(
        coins = coins,
        onAddClick = { viewModel.toggleMainShop(true) },
        pillWidth = coinW,
        modifier =
          Modifier
            .align(Alignment.TopStart)
            .padding(top = (sideRowTop - (coinTouchH - coinVisualH) * 0.5f).coerceAtLeast(0.dp)),
      )

      if (levelNumber == 8 || levelNumber == 11) {
        val hardW = hudW * 0.368f
        val hardH = hardW * (435f / 1331f)
        val hardTop = (levelTop - hardH * 0.22f).coerceAtLeast(safeTop + 2.dp)
        val hardLevelLabel = "Level $levelNumber"
        val hardSizeFactor = if (levelNumber >= 10) 0.33f else 0.36f
        Box(
          modifier =
            Modifier
              .align(Alignment.TopCenter)
              .padding(top = hardTop)
              .width(hardW)
              .height(hardH)
              .testTag("level_banner"),
          contentAlignment = Alignment.Center,
        ) {
          Image(
            painter = painterResource(id = R.drawable.btn_hud_level_hard_blank),
            contentDescription = "Hard $hardLevelLabel",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
          )
          val hardTextStyle =
            MaterialTheme.typography.titleMedium.copy(
              fontFamily = LilitaOneFontFamily,
              fontSize = (hardH.value * hardSizeFactor).coerceIn(13f, 22f).sp,
              fontWeight = FontWeight.Normal,
              letterSpacing = 0.2.sp,
            )
          val textYOffset = hardH * 0.105f
          Text(
            text = hardLevelLabel,
            style = hardTextStyle.copy(drawStyle = Stroke(width = 7.2f, join = StrokeJoin.Round)),
            color = Color(0xFF1A0000),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.offset(y = textYOffset + 1.dp),
          )
          Text(
            text = hardLevelLabel,
            style = hardTextStyle.copy(drawStyle = Stroke(width = 5.5f, join = StrokeJoin.Round)),
            color = Color(0xFF4A0202),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.offset(y = textYOffset),
          )
          Text(
            text = hardLevelLabel,
            style = hardTextStyle,
            color = Color.White,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.offset(y = textYOffset),
          )
        }
      } else {
        Box(
          modifier =
            Modifier
              .align(Alignment.TopCenter)
              .padding(top = levelTop)
              .width(levelW)
              .height(levelH)
              .testTag("level_banner"),
          contentAlignment = Alignment.Center,
        ) {
          if (levelNumber == 1) {
            Image(
              painter = painterResource(id = R.drawable.btn_hud_level),
              contentDescription = "Level 1",
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxSize(),
            )
          } else {
            Image(
              painter = painterResource(id = R.drawable.btn_hud_level_blank),
              contentDescription = "Level $levelNumber",
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxSize(),
            )
            val levelText = "Level $levelNumber"
            val sizeFactor =
              when {
                levelNumber >= 100 -> 0.45f
                levelNumber >= 10 -> 0.51f
                else -> 0.56f
              }
            val levelTextStyle =
              MaterialTheme.typography.titleMedium.copy(
                fontFamily = LilitaOneFontFamily,
                fontSize = (levelH.value * sizeFactor).coerceIn(15f, 26f).sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = 0.2.sp,
              )
            Text(
              text = levelText,
              style = levelTextStyle.copy(drawStyle = Stroke(width = 7.5f, join = StrokeJoin.Round)),
              color = Color(0xFF020F47),
              maxLines = 1,
              softWrap = false,
              modifier = Modifier.offset(y = 1.dp),
            )
            Text(
              text = levelText,
              style = levelTextStyle.copy(drawStyle = Stroke(width = 6.5f, join = StrokeJoin.Round)),
              color = Color(0xFF051C70),
              maxLines = 1,
              softWrap = false,
              modifier = Modifier.offset(y = (-0.5).dp),
            )
            Text(
              text = levelText,
              style = levelTextStyle,
              color = Color.White,
              maxLines = 1,
              softWrap = false,
              modifier = Modifier.offset(y = (-0.5).dp),
            )
          }
        }
      }

      Box(
        modifier =
          Modifier
            .align(Alignment.TopEnd)
            .padding(top = (sideRowTop - (48.dp - pauseVisualH) * 0.5f).coerceAtLeast(0.dp))
            .size(48.dp)
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = { viewModel.pauseGame() },
            )
            .testTag("pause_button"),
        contentAlignment = Alignment.CenterEnd,
      ) {
        Image(
          painter = painterResource(id = R.drawable.btn_hud_pause),
          contentDescription = "Pause",
          contentScale = ContentScale.Fit,
          modifier = Modifier.size(width = pauseVisualW, height = pauseVisualH),
        )
      }
      }
    }

    // VIP Airlift instruction banner sliding in from the right edge when VIP is armed
    AnimatedVisibility(
      visible = isVipSelectionActive && outcome == GameOutcome.PLAYING,
      enter = slideInHorizontally(animationSpec = tween(320)) { it } + fadeIn(tween(240)),
      exit = slideOutHorizontally(animationSpec = tween(240)) { it } + fadeOut(tween(180)),
      modifier =
        Modifier
          .align(Alignment.TopCenter)
          .padding(top = maxOf(screenH * 0.068f, safeTop + 12.dp)),
    ) {
      val bannerW = hudW * 0.88f
      val bannerH = bannerW * (317f / 787f)
      val closeTouchSize = maxOf(48.dp, bannerW * 0.145f)
      Box(
        modifier =
          Modifier
            .size(width = bannerW, height = bannerH)
            .testTag("vip_selection_banner"),
      ) {
        Image(
          painter = painterResource(id = R.drawable.banner_vip_airlift_tutorial),
          contentDescription = "Tap a truck to airlift it into the VIP slot.",
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize(),
        )
        Box(
          modifier =
            Modifier
              .offset(
                x = bannerW * 0.922f - closeTouchSize * 0.5f,
                y = bannerH * 0.189f - closeTouchSize * 0.5f,
              )
              .size(closeTouchSize)
              .clip(CircleShape)
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { viewModel.cancelVipSelection() },
              )
              .semantics { contentDescription = "Close VIP banner" }
              .testTag("vip_selection_banner_close"),
        )
      }
    }

    // 6. ZONE 3: Bottom Booster Bar with the 3 locked level buttons (Lv.2, Lv.3, Lv.5)
    AnimatedVisibility(
      visible = !isVipSelectionActive,
      enter = slideInVertically(animationSpec = tween(260)) { it } + fadeIn(tween(220)),
      exit = slideOutVertically(animationSpec = tween(260)) { it } + fadeOut(tween(200)),
      modifier =
        Modifier
          .align(Alignment.BottomCenter)
          .windowInsetsPadding(WindowInsets.navigationBars)
          .widthIn(max = 460.dp)
          .fillMaxWidth()
          .padding(horizontal = 24.dp, vertical = 10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (levelNumber >= 2) {
          UnlockedBoardBoosterButton(
            ownedCount = boardBoosters,
            showTutorialHand = showBoardBoosterHand,
            onClick = { viewModel.onBoosterTapped(BoosterType.BOARD) },
          )
        } else {
          LockedBoosterButton(
            drawableRes = R.drawable.btn_booster_lock_lv2,
            contentDescription = "Locked until Level 2",
            testTag = "booster_board_locked",
          )
        }

        if (levelNumber >= 3) {
          UnlockedRefreshBoosterButton(
            ownedCount = refreshBoosters,
            showTutorialHand = showRefreshBoosterHand,
            onClick = { viewModel.onBoosterTapped(BoosterType.REFRESH) },
          )
        } else {
          LockedBoosterButton(
            drawableRes = R.drawable.btn_booster_lock_lv3,
            contentDescription = "Locked until Level 3",
            testTag = "booster_refresh_locked",
          )
        }

        if (levelNumber >= 5) {
          UnlockedVipBoosterButton(
            ownedCount = vipBoosters,
            showTutorialHand = showVipBoosterHand,
            isSelected = isVipSelectionActive,
            onClick = { viewModel.onBoosterTapped(BoosterType.VIP_SLOT) },
          )
        } else {
          LockedBoosterButton(
            drawableRes = R.drawable.btn_booster_lock_lv5,
            contentDescription = "Locked until Level 5",
            testTag = "booster_vip_locked",
          )
        }
      }
    }

    val bannerMessage = statusBannerText
    AnimatedVisibility(
      visible = bannerMessage != null && outcome == GameOutcome.PLAYING,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier =
        Modifier
          .align(Alignment.BottomCenter)
          .windowInsetsPadding(WindowInsets.navigationBars)
          .padding(bottom = 84.dp),
    ) {
      Box(
        modifier =
          Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xE614224A))
            .border(2.dp, GoldCoin, RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 7.dp)
            .testTag("game_status_banner"),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = bannerMessage.orEmpty(),
          style =
            MaterialTheme.typography.labelLarge.copy(
              fontFamily = FredokaFontFamily,
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
            ),
          color = Color.White,
        )
      }
    }

    // 8. Pause / Settings full-screen dark dim overlay + glossy Settings card
    AnimatedVisibility(
      visible = outcome == GameOutcome.PAUSED,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.fillMaxSize(),
    ) {
      PauseDialog(
        soundEnabled = soundEnabled,
        vibrationEnabled = vibrationEnabled,
        cloudSaveEnabled = cloudSaveEnabled,
        languageLabel = languageLabel,
        passengerSizeScale = passengerSizeScale,
        passengerHeadScale = passengerHeadScale,
        passengerWidthScale = passengerWidthScale,
        passengerHeightScale = passengerHeightScale,
        currentLevel = levelNumber,
        onToggleSound = { viewModel.toggleSound(it) },
        onToggleVibration = { viewModel.toggleVibration(it) },
        onToggleCloudSave = { viewModel.toggleCloudSave(it) },
        onCycleLanguage = { viewModel.cycleLanguage() },
        onChangePassengerSize = { viewModel.setPassengerSizeScale(it) },
        onChangePassengerHeadScale = { viewModel.setPassengerHeadScale(it) },
        onChangePassengerWidthScale = { viewModel.setPassengerWidthScale(it) },
        onChangePassengerHeightScale = { viewModel.setPassengerHeightScale(it) },
        onResetPassengerTuning = { viewModel.resetPassengerTuning() },
        onOpenSupport = { viewModel.toggleHelp(true) },
        onResume = { viewModel.resumeGame() },
        onRestart = { viewModel.restartLevel() },
        onSelectLevel = { level -> viewModel.jumpToLevel(level) },
        onHome = onNavigateHome,
      )
    }

    // 9. Win / Level Complete full-screen dark dim overlay + glossy reward panel
    AnimatedVisibility(
      visible =
        outcome == GameOutcome.WON &&
          !showBoardUnlockedPopup &&
          !showRefreshUnlockedPopup &&
          !showMysteryTruckUnlockedPopup &&
          !showRemoveUnlockedPopup &&
          !showTunnelUnlockedPopup &&
          !showNewSceneUnlockedPopup &&
          !showDesertSceneUnlockedPopup &&
          !showConveyorUnlockedPopup,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.fillMaxSize(),
    ) {
      WinLevelDialog(
        levelNumber = levelNumber,
        stars = starsEarned,
        onNextLevel = { viewModel.nextLevel() },
        onClaimBonusAndNext = { viewModel.claimWinBonusAndNext(400) },
        onHome = onNavigateHome,
      )
    }

    // 10. Level 1 -> Level 2 "Board UNLOCKED!" card with glossy green OK button
    AnimatedVisibility(
      visible = showBoardUnlockedPopup && levelNumber == 1,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.fillMaxSize(),
    ) {
      BoardUnlockedDialog(
        onConfirmOk = { viewModel.confirmBoardUnlockedAndStartNextLevel() },
      )
    }

    // 11. Level 2 -> Level 3 "Refresh UNLOCKED!" card with glossy green OK button
    AnimatedVisibility(
      visible = showRefreshUnlockedPopup && levelNumber == 2,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.fillMaxSize(),
    ) {
      RefreshUnlockedDialog(
        onConfirmOk = { viewModel.confirmRefreshUnlockedAndStartNextLevel() },
      )
    }

    // 11b. Level 3 -> Level 4 "Mystery Truck UNLOCKED!" card
    AnimatedVisibility(
      visible = showMysteryTruckUnlockedPopup && levelNumber == 3,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.fillMaxSize(),
    ) {
      MysteryTruckUnlockedDialog(
        onDismiss = { viewModel.confirmMysteryTruckUnlockedAndStartNextLevel() },
      )
    }

    // 11c. Level 4 -> Level 5 "Remove UNLOCKED!" card (bottom OK button space left open)
    AnimatedVisibility(
      visible = showRemoveUnlockedPopup && levelNumber == 4,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.fillMaxSize(),
    ) {
      RemoveUnlockedDialog(
        onDismiss = { viewModel.confirmRemoveUnlockedAndStartNextLevel() },
      )
    }

    // 11d. Level 8 -> Level 9 "Tunnel UNLOCKED!" card with glossy green CONTINUE button
    AnimatedVisibility(
      visible = showTunnelUnlockedPopup && levelNumber == 8,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.fillMaxSize(),
    ) {
      TunnelUnlockedDialog(
        onDismiss = { viewModel.confirmTunnelUnlockedAndStartNextLevel() },
      )
    }

    // 11e. Level 10 -> Level 11 "New Scene UNLOCKED!" card with glossy green CONTINUE button
    AnimatedVisibility(
      visible = showNewSceneUnlockedPopup && levelNumber == 10,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.fillMaxSize(),
    ) {
      NewSceneUnlockedDialog(
        onDismiss = { viewModel.confirmNewSceneUnlockedAndStartNextLevel() },
      )
    }

    // 11e2. Level 20 -> Level 21 Desert "New Scene UNLOCKED!" card with glossy green CONTINUE button
    AnimatedVisibility(
      visible = showDesertSceneUnlockedPopup && levelNumber == 20,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.fillMaxSize(),
    ) {
      DesertSceneUnlockedDialog(
        onDismiss = { viewModel.confirmDesertSceneUnlockedAndStartNextLevel() },
      )
    }

    // 11f. Level 21 -> Level 22 "Conveyor UNLOCKED!" card with glossy green CONTINUE button
    AnimatedVisibility(
      visible = showConveyorUnlockedPopup && levelNumber == 21,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.fillMaxSize(),
    ) {
      ConveyorUnlockedDialog(
        onDismiss = { viewModel.confirmConveyorUnlockedAndStartNextLevel() },
      )
    }

    // 12. Full-screen confetti burst above game & win popup (strictly touch-transparent)
    LevelWinConfettiOverlay(
      visible =
        outcome == GameOutcome.WON &&
          !showBoardUnlockedPopup &&
          !showRefreshUnlockedPopup &&
          !showMysteryTruckUnlockedPopup &&
          !showRemoveUnlockedPopup &&
          !showTunnelUnlockedPopup &&
          !showNewSceneUnlockedPopup &&
          !showDesertSceneUnlockedPopup &&
          !showConveyorUnlockedPopup,
      celebrationKey = levelNumber,
      modifier = Modifier.fillMaxSize(),
    )
    HardLevelIntroOverlay(
      visible =
        showHardIntroOverlay &&
          (levelNumber == 8 || levelNumber == 11) &&
          outcome == GameOutcome.PLAYING,
      eventId = hardIntroEventId,
      hudW = hudW,
      screenH = screenH,
      modifier = Modifier.fillMaxSize().zIndex(35f),
    )

    NotEnoughCoinsBannerOverlay(
      visible = showNotEnoughCoinsBanner,
      eventId = notEnoughCoinsEventId,
      modifier = Modifier.align(Alignment.Center).zIndex(50f),
    )
  }

  // Modal Dialogs
  if (outcome == GameOutcome.LOST) {
    LoseLevelDialog(
      levelNumber = levelNumber,
      coins = coins,
      notice = shopNotice,
      showNotEnoughCoins = showNotEnoughCoinsBanner,
      notEnoughCoinsEventId = notEnoughCoinsEventId,
      onRetry = { viewModel.restartLevel() },
      onRevive = { viewModel.reviveOnLose() },
      onReviveFree = { viewModel.reviveFreeOnLose() },
      onHome = onNavigateHome,
    )
  }

  if (showHelpDialog) {
    HelpDialog(onDismiss = { viewModel.toggleHelp(false) })
  }

  val activeBooster = activeBoosterShop
  if (activeBooster != null) {
    BoosterPurchaseDialog(
      booster = activeBooster,
      coins = coins,
      notice = shopNotice,
      showNotEnoughCoins = showNotEnoughCoinsBanner,
      notEnoughCoinsEventId = notEnoughCoinsEventId,
      onGetFree = { viewModel.claimFreeBooster(activeBooster) },
      onBuy = { viewModel.buyAndUseBooster(activeBooster) },
      onDismiss = { viewModel.dismissBoosterShop() },
    )
  }

  val unlockSlotIdx = activeSlotUnlockIndex
  if (unlockSlotIdx != null) {
    UnlockSlotDialog(
      onConfirm = { viewModel.confirmUnlockSlot(unlockSlotIdx) },
      onDismiss = { viewModel.dismissSlotUnlock() },
    )
  }

  if (showMainShopDialog) {
    ShopDialog(
      coins = coins,
      boardCount = boardBoosters,
      refreshCount = refreshBoosters,
      vipCount = vipBoosters,
      notice = shopNotice,
      showNotEnoughCoins = showNotEnoughCoinsBanner,
      notEnoughCoinsEventId = notEnoughCoinsEventId,
      onBuyBooster = { viewModel.buyBoosterFromShop(it) },
      onClaimFreeCoins = { viewModel.addBonusCoins(100) },
      onDismiss = { viewModel.toggleMainShop(false) },
    )
  }
}

@Composable
private fun ScopedWaitingSlotsOverlay(
  uiStateState: State<GameUiState>,
  useWinterSlotLayout: Boolean,
  onSlotTap: (Int) -> Unit,
) {
  WaitingSlotsRow(
    uiStateState = uiStateState,
    onSlotTap = onSlotTap,
    useWinterSlotLayout = useWinterSlotLayout,
    modifier = Modifier.fillMaxSize(),
  )
}

@Composable
private fun ScopedParkingLotOverlay(
  uiStateState: State<GameUiState>,
  useWinterSlotLayout: Boolean,
  useGlossyPurpleGarages: Boolean,
  onLotTap: (Float, Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val gridCols by remember { derivedStateOf { uiStateState.value.gridCols } }
  val gridRows by remember { derivedStateOf { uiStateState.value.gridRows } }
  val tutorialVehicleId by remember { derivedStateOf { uiStateState.value.tutorialVehicleId } }
  val isOrthographicLot by remember { derivedStateOf { uiStateState.value.isOrthographicLot } }
  val isVipSelectionActive by remember { derivedStateOf { uiStateState.value.isVipSelectionActive } }
  val uprightMysteryGlyph by remember { derivedStateOf { uiStateState.value.uprightMysteryGlyph } }
  val isExpandedWinterLot by remember { derivedStateOf { uiStateState.value.levelNumber >= 17 } }
  ParkingLotCanvas(
    stateProvider = { uiStateState.value },
    gridCols = gridCols,
    gridRows = gridRows,
    tutorialVehicleId = tutorialVehicleId,
    onLotTap = onLotTap,
    isOrthographicLot = isOrthographicLot,
    isVipSelectionActive = isVipSelectionActive,
    uprightMysteryGlyph = uprightMysteryGlyph,
    useWinterSlotLayout = useWinterSlotLayout,
    useGlossyPurpleGarages = useGlossyPurpleGarages,
    isExpandedWinterLot = isExpandedWinterLot,
    modifier = modifier,
  )
}

@Composable
private fun UnlockedBoardBoosterButton(
  ownedCount: Int,
  showTutorialHand: Boolean,
  onClick: () -> Unit,
) {
  val interaction = remember { MutableInteractionSource() }
  val pressed by interaction.collectIsPressedAsState()
  val pressScale by animateFloatAsState(if (pressed) 0.92f else 1f, spring(), label = "board_btn_scale")
  val assets = rememberAssetManager()
  val handBitmap =
    remember(assets) { assets.getOrLoadDrawableBitmap(R.drawable.ic_tutorial_hand) }
      ?: ImageBitmap.imageResource(id = R.drawable.ic_tutorial_hand)
  val handBob =
    if (showTutorialHand) {
      val handPulseTransition = rememberInfiniteTransition(label = "board_hand_pulse")
      val anim by
        handPulseTransition.animateFloat(
          initialValue = 0f,
          targetValue = 1f,
          animationSpec = infiniteRepeatable(tween(460), RepeatMode.Reverse),
          label = "board_hand_bob",
        )
      anim
    } else {
      0f
    }

  Box(
    modifier =
      Modifier
        .size(58.dp)
        .scale(pressScale)
        .clickable(interactionSource = interaction, indication = null, onClick = onClick)
        .testTag("booster_board_button"),
    contentAlignment = Alignment.Center,
  ) {
    // Glossy rounded square frame matching the Lv.3 / Lv.5 button footprint
    Box(
      modifier =
        Modifier
          .size(54.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(
            Brush.verticalGradient(
              colors = listOf(Color(0xFFFFB21A), Color(0xFFF36F00)),
            )
          )
          .border(2.dp, Color.White, RoundedCornerShape(14.dp)),
      contentAlignment = Alignment.Center,
    ) {
      Image(
        painter = painterResource(id = R.drawable.btn_booster_board_icon),
        contentDescription = "Board Passengers",
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize(0.95f),
      )
    }

    // Green count badge when owned, or glossy red '+' badge when count is 0
    Box(
      modifier = Modifier.align(Alignment.BottomEnd).size(21.dp),
      contentAlignment = Alignment.Center,
    ) {
      if (ownedCount == 1) {
        Image(
          painter = painterResource(id = R.drawable.badge_booster_green_1),
          contentDescription = "1 available",
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize(),
        )
      } else if (ownedCount > 1) {
        Image(
          painter = painterResource(id = R.drawable.badge_booster_green_empty),
          contentDescription = "$ownedCount available",
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize(),
        )
        val countStyle =
          MaterialTheme.typography.labelLarge.copy(
            fontFamily = FredokaFontFamily,
            fontSize = if (ownedCount >= 10) 9.sp else 12.sp,
            fontWeight = FontWeight.ExtraBold,
          )
        Text(
          text = ownedCount.toString(),
          style = countStyle.copy(drawStyle = Stroke(width = 4f, join = StrokeJoin.Round)),
          color = Color(0xFF0D3E00),
          maxLines = 1,
        )
        Text(
          text = ownedCount.toString(),
          style = countStyle,
          color = Color.White,
          maxLines = 1,
        )
      } else {
        Image(
          painter = painterResource(id = R.drawable.badge_booster_red_plus),
          contentDescription = "Get more Board boosters",
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize(),
        )
      }
    }

    // Pulsing tutorial hand pointer shown after clicking OK on "Board UNLOCKED!"
    if (showTutorialHand) {
      Canvas(
        modifier =
          Modifier
            .fillMaxSize()
            .testTag("booster_board_tutorial_hand"),
      ) {
        val center = Offset(size.width * 0.5f, size.height * 0.5f)
        drawCircle(
          color = GoldCoin.copy(alpha = 0.85f - 0.42f * handBob),
          radius = size.minDimension * (0.48f + 0.10f * handBob),
          center = center,
          style = Stroke(width = 3.5.dp.toPx()),
        )

        val handW = 44.dp.toPx()
        val handH = handW * (handBitmap.height.toFloat() / handBitmap.width.toFloat())
        val hoverOffsetX = (10f - 8f * handBob).dp.toPx()
        val hoverOffsetY = (-6f + 8f * handBob).dp.toPx()
        val tapScale = 1.06f - 0.14f * handBob
        val tapTilt = 4f - 7f * handBob
        val tipX = center.x + hoverOffsetX
        val tipY = center.y + hoverOffsetY

        withTransform({
          translate(left = tipX, top = tipY)
          rotate(degrees = tapTilt, pivot = Offset.Zero)
          scale(scaleX = tapScale, scaleY = tapScale, pivot = Offset.Zero)
        }) {
          drawImage(
            image = handBitmap,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(handBitmap.width, handBitmap.height),
            dstOffset = IntOffset(-(handW * 0.10f).roundToInt(), -(handH * 0.10f).roundToInt()),
            dstSize = IntSize(handW.roundToInt(), handH.roundToInt()),
            filterQuality = FilterQuality.High,
          )
        }
      }
    }
  }
}

@Composable
private fun UnlockedRefreshBoosterButton(
  ownedCount: Int,
  showTutorialHand: Boolean,
  onClick: () -> Unit,
) {
  val interaction = remember { MutableInteractionSource() }
  val pressed by interaction.collectIsPressedAsState()
  val pressScale by animateFloatAsState(if (pressed) 0.92f else 1f, spring(), label = "refresh_btn_scale")
  val assets = rememberAssetManager()
  val handBitmap =
    remember(assets) { assets.getOrLoadDrawableBitmap(R.drawable.ic_tutorial_hand) }
      ?: ImageBitmap.imageResource(id = R.drawable.ic_tutorial_hand)
  val handBob =
    if (showTutorialHand) {
      val handPulseTransition = rememberInfiniteTransition(label = "refresh_hand_pulse")
      val anim by
        handPulseTransition.animateFloat(
          initialValue = 0f,
          targetValue = 1f,
          animationSpec = infiniteRepeatable(tween(460), RepeatMode.Reverse),
          label = "refresh_hand_bob",
        )
      anim
    } else {
      0f
    }

  Box(
    modifier =
      Modifier
        .size(60.dp)
        .scale(pressScale)
        .clickable(interactionSource = interaction, indication = null, onClick = onClick)
        .testTag("booster_refresh_button"),
    contentAlignment = Alignment.Center,
  ) {
    Image(
      painter = painterResource(id = R.drawable.btn_booster_refresh_icon),
      contentDescription = "Refresh Positions",
      contentScale = ContentScale.Fit,
      modifier = Modifier.size(55.dp),
    )

    // Green count badge (2nd button from pair) with chunky outlined count text (1st button style)
    // when owned >= 1, or the glossy red '+' badge when count is 0.
    Box(
      modifier = Modifier.align(Alignment.BottomEnd).size(22.dp),
      contentAlignment = Alignment.Center,
    ) {
      if (ownedCount >= 1) {
        Image(
          painter = painterResource(id = R.drawable.badge_booster_green_empty_custom),
          contentDescription = "$ownedCount available",
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize(),
        )
        val countStyle =
          MaterialTheme.typography.labelLarge.copy(
            fontFamily = LilitaOneFontFamily,
            fontSize = if (ownedCount >= 10) 11.sp else 14.sp,
            fontWeight = FontWeight.Normal,
          )
        Text(
          text = ownedCount.toString(),
          style = countStyle.copy(drawStyle = Stroke(width = 5.0f, join = StrokeJoin.Round)),
          color = Color(0xFF0A3B00),
          maxLines = 1,
          softWrap = false,
          modifier = Modifier.offset(y = (-0.5).dp),
        )
        Text(
          text = ownedCount.toString(),
          style = countStyle,
          color = Color.White,
          maxLines = 1,
          softWrap = false,
          modifier = Modifier.offset(y = (-0.5).dp),
        )
      } else {
        Image(
          painter = painterResource(id = R.drawable.badge_booster_red_plus_custom),
          contentDescription = "Get more Refresh boosters",
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize(),
        )
      }
    }

    // Pulsing tutorial hand pointer shown after clicking OK on "Refresh UNLOCKED!"
    if (showTutorialHand) {
      Canvas(
        modifier =
          Modifier
            .fillMaxSize()
            .testTag("booster_refresh_tutorial_hand"),
      ) {
        val center = Offset(size.width * 0.5f, size.height * 0.5f)
        drawCircle(
          color = GoldCoin.copy(alpha = 0.85f - 0.42f * handBob),
          radius = size.minDimension * (0.48f + 0.10f * handBob),
          center = center,
          style = Stroke(width = 3.5.dp.toPx()),
        )

        val handW = 44.dp.toPx()
        val handH = handW * (handBitmap.height.toFloat() / handBitmap.width.toFloat())
        val hoverOffsetX = (10f - 8f * handBob).dp.toPx()
        val hoverOffsetY = (-6f + 8f * handBob).dp.toPx()
        val tapScale = 1.06f - 0.14f * handBob
        val tapTilt = 4f - 7f * handBob
        val tipX = center.x + hoverOffsetX
        val tipY = center.y + hoverOffsetY

        withTransform({
          translate(left = tipX, top = tipY)
          rotate(degrees = tapTilt, pivot = Offset.Zero)
          scale(scaleX = tapScale, scaleY = tapScale, pivot = Offset.Zero)
        }) {
          drawImage(
            image = handBitmap,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(handBitmap.width, handBitmap.height),
            dstOffset = IntOffset(-(handW * 0.10f).roundToInt(), -(handH * 0.10f).roundToInt()),
            dstSize = IntSize(handW.roundToInt(), handH.roundToInt()),
            filterQuality = FilterQuality.High,
          )
        }
      }
    }
  }
}

@Composable
private fun UnlockedVipBoosterButton(
  ownedCount: Int,
  showTutorialHand: Boolean,
  isSelected: Boolean = false,
  onClick: () -> Unit,
) {
  val interaction = remember { MutableInteractionSource() }
  val pressed by interaction.collectIsPressedAsState()
  val pressScale by animateFloatAsState(if (pressed) 0.92f else 1f, spring(), label = "vip_btn_scale")
  val assets = rememberAssetManager()
  val handBitmap =
    remember(assets) { assets.getOrLoadDrawableBitmap(R.drawable.ic_tutorial_hand) }
      ?: ImageBitmap.imageResource(id = R.drawable.ic_tutorial_hand)
  val handBob =
    if (showTutorialHand) {
      val handPulseTransition = rememberInfiniteTransition(label = "vip_hand_pulse")
      val anim by
        handPulseTransition.animateFloat(
          initialValue = 0f,
          targetValue = 1f,
          animationSpec = infiniteRepeatable(tween(460), RepeatMode.Reverse),
          label = "vip_hand_bob",
        )
      anim
    } else {
      0f
    }

  Box(
    modifier =
      Modifier
        .size(60.dp)
        .scale(pressScale)
        .clickable(interactionSource = interaction, indication = null, onClick = onClick)
        .testTag("booster_vip_button"),
    contentAlignment = Alignment.Center,
  ) {
    Image(
      painter = painterResource(id = R.drawable.btn_booster_vip_icon),
      contentDescription = "VIP Helicopter",
      contentScale = ContentScale.FillBounds,
      modifier = Modifier.size(width = 55.dp, height = 53.35.dp),
    )

    Box(
      modifier = Modifier.align(Alignment.BottomEnd).size(22.dp),
      contentAlignment = Alignment.Center,
    ) {
      if (ownedCount >= 1) {
        Image(
          painter = painterResource(id = R.drawable.badge_booster_green_empty_custom),
          contentDescription = "$ownedCount available",
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize(),
        )
        val strokePx = with(LocalDensity.current) { 2.5.dp.toPx() }
        val countStyle =
          MaterialTheme.typography.labelLarge.copy(
            fontFamily = LilitaOneFontFamily,
            fontSize = if (ownedCount >= 10) 11.5.sp else 15.5.sp,
            fontWeight = FontWeight.Normal,
          )
        Text(
          text = ownedCount.toString(),
          style =
            countStyle.copy(
              drawStyle = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
            ),
          color = Color(0xFF014A01),
          maxLines = 1,
          softWrap = false,
          modifier = Modifier.offset(y = (-0.5).dp),
        )
        Text(
          text = ownedCount.toString(),
          style = countStyle,
          color = Color.White,
          maxLines = 1,
          softWrap = false,
          modifier = Modifier.offset(y = (-0.5).dp),
        )
      } else {
        Image(
          painter = painterResource(id = R.drawable.badge_booster_red_plus_custom),
          contentDescription = "Get more VIP boosters",
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize(),
        )
      }
    }

    // Pulsing tutorial hand pointer shown after clicking OK on "Remove UNLOCKED!"
    if (showTutorialHand) {
      Canvas(
        modifier =
          Modifier
            .fillMaxSize()
            .testTag("booster_vip_tutorial_hand"),
      ) {
        val center = Offset(size.width * 0.5f, size.height * 0.5f)
        drawCircle(
          color = GoldCoin.copy(alpha = 0.85f - 0.42f * handBob),
          radius = size.minDimension * (0.48f + 0.10f * handBob),
          center = center,
          style = Stroke(width = 3.5.dp.toPx()),
        )

        val handW = 44.dp.toPx()
        val handH = handW * (handBitmap.height.toFloat() / handBitmap.width.toFloat())
        val hoverOffsetX = (10f - 8f * handBob).dp.toPx()
        val hoverOffsetY = (-6f + 8f * handBob).dp.toPx()
        val tapScale = 1.06f - 0.14f * handBob
        val tapTilt = 4f - 7f * handBob
        val tipX = center.x + hoverOffsetX
        val tipY = center.y + hoverOffsetY

        withTransform({
          translate(left = tipX, top = tipY)
          rotate(degrees = tapTilt, pivot = Offset.Zero)
          scale(scaleX = tapScale, scaleY = tapScale, pivot = Offset.Zero)
        }) {
          drawImage(
            image = handBitmap,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(handBitmap.width, handBitmap.height),
            dstOffset = IntOffset(-(handW * 0.10f).roundToInt(), -(handH * 0.10f).roundToInt()),
            dstSize = IntSize(handW.roundToInt(), handH.roundToInt()),
            filterQuality = FilterQuality.High,
          )
        }
      }
    }
  }
}

@Composable
private fun LockedBoosterButton(
  drawableRes: Int,
  contentDescription: String,
  testTag: String,
) {
  Box(
    modifier =
      Modifier
        .size(56.dp)
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Image(
      painter = painterResource(id = drawableRes),
      contentDescription = contentDescription,
      contentScale = ContentScale.Fit,
      modifier = Modifier.fillMaxSize(),
    )
  }
}

@Suppress("unused")
@Composable
private fun ImageBoosterButton(
  drawableRes: Int,
  contentDescription: String,
  ownedCount: Int,
  badgeCenterXFrac: Float,
  badgeCenterYFrac: Float,
  badgeDiamFrac: Float,
  drawableAspectRatio: Float,
  testTag: String,
  onClick: () -> Unit,
) {
  BoxWithConstraints(
    modifier =
      Modifier
        .size(76.dp)
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onClick,
        )
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Image(
      painter = painterResource(id = drawableRes),
      contentDescription = contentDescription,
      contentScale = ContentScale.Fit,
      modifier = Modifier.fillMaxSize(),
    )

    // When the player owns >= 1 of this booster, replace the red '+' badge seamlessly with the glossy 3D green '1'/count badge
    if (ownedCount > 0) {
      val drawW = maxWidth
      val drawH = drawW / drawableAspectRatio
      val topOffset = (maxHeight - drawH) * 0.5f
      val badgeSize = drawW * badgeDiamFrac
      val badgeX = drawW * badgeCenterXFrac - badgeSize * 0.5f
      val badgeY = topOffset + drawH * badgeCenterYFrac - badgeSize * 0.5f

      Box(
        modifier = Modifier.align(Alignment.TopStart).offset(x = badgeX, y = badgeY).size(badgeSize),
        contentAlignment = Alignment.Center,
      ) {
        if (ownedCount == 1) {
          Image(
            painter = painterResource(id = R.drawable.badge_booster_green_1),
            contentDescription = "1 available",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          Image(
            painter = painterResource(id = R.drawable.badge_booster_green_empty),
            contentDescription = "$ownedCount available",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
          )
          val countStyle =
            MaterialTheme.typography.labelLarge.copy(
              fontFamily = FredokaFontFamily,
              fontSize = if (ownedCount >= 10) 13.sp else 16.sp,
              fontWeight = FontWeight.ExtraBold,
            )
          Text(
            text = ownedCount.toString(),
            style = countStyle.copy(drawStyle = Stroke(width = 6f, join = StrokeJoin.Round)),
            color = Color(0xFF0D3E00),
            maxLines = 1,
          )
          Text(
            text = ownedCount.toString(),
            style = countStyle,
            color = Color.White,
            maxLines = 1,
          )
        }
      }
    }
  }
}

@Composable
private fun AnimatedRoadBeltDashes(
  isPlaying: Boolean,
  isSpeedBoosted: Boolean,
  trackShape: TrackLoopShape,
  modifier: Modifier = Modifier,
) {
  var beltOffsetDp by remember { mutableFloatStateOf(0f) }
  var currentSpeedDp by remember { mutableFloatStateOf(40f) }
  val latestSpeedBoosted by rememberUpdatedState(isSpeedBoosted)

  LaunchedEffect(isPlaying) {
    if (!isPlaying) return@LaunchedEffect
    var lastFrameNanos = withFrameNanos { it }
    while (true) {
      val nowNanos = withFrameNanos { it }
      val dt = ((nowNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
      lastFrameNanos = nowNanos
      val targetSpeed = if (latestSpeedBoosted) 120f else 40f
      currentSpeedDp += (targetSpeed - currentSpeedDp) * (dt * 14f).coerceAtMost(1f)
      beltOffsetDp = (beltOffsetDp + dt * currentSpeedDp) % 10_000f
    }
  }

  // Level 1 & Level 2 blue-grey bordered oval center ring normalized to the 0.320f top road box (CLOCKWISE)
  val level12BlueGreyRingCtrlNorm = remember {
    listOf(
      0.2815f to 0.6615f,
      0.2882f to 0.5855f,
      0.3107f to 0.5214f,
      0.3504f to 0.4700f,
      0.3980f to 0.4357f,
      0.4483f to 0.4164f,
      0.4994f to 0.4105f,
      0.5505f to 0.4161f,
      0.6010f to 0.4353f,
      0.6488f to 0.4695f,
      0.6886f to 0.5211f,
      0.7110f to 0.5855f,
      0.7195f to 0.6615f,
      0.7110f to 0.7344f,
      0.6831f to 0.7978f,
      0.6418f to 0.8446f,
      0.5942f to 0.8725f,
      0.5464f to 0.8872f,
      0.4994f to 0.8918f,
      0.4524f to 0.8872f,
      0.4046f to 0.8725f,
      0.3570f to 0.8446f,
      0.3152f to 0.7982f,
      0.2878f to 0.7344f,
    )
  }
  // Level 2 center oval centerline normalized to the 0.320f top road box (CLOCKWISE)
  val level2RingCtrlNorm = remember {
    listOf(
      0.2165f to (0.2350f / 0.320f),
      0.2470f to (0.2042f / 0.320f),
      0.3100f to (0.1930f / 0.320f),
      0.4100f to (0.1876f / 0.320f),
      0.5000f to (0.1868f / 0.320f),
      0.5900f to (0.1876f / 0.320f),
      0.6900f to (0.1930f / 0.320f),
      0.7530f to (0.2042f / 0.320f),
      0.7835f to (0.2350f / 0.320f),
      0.7530f to (0.2645f / 0.320f),
      0.6900f to (0.2762f / 0.320f),
      0.5900f to (0.2816f / 0.320f),
      0.5000f to (0.2822f / 0.320f),
      0.4100f to (0.2816f / 0.320f),
      0.3100f to (0.2762f / 0.320f),
      0.2470f to (0.2645f / 0.320f),
    )
  }
  // Level 4 heart/M-shaped center ring normalized to the 0.324f top road box (CLOCKWISE)
  val level4RingCtrlNorm = remember {
    listOf(
      0.2785f to 0.7000f,
      0.2980f to 0.5950f,
      0.3600f to 0.5270f,
      0.4250f to 0.5650f,
      0.5000f to 0.6034f,
      0.5750f to 0.5650f,
      0.6400f to 0.5270f,
      0.7020f to 0.5950f,
      0.7215f to 0.7000f,
      0.7050f to 0.8050f,
      0.6450f to 0.8760f,
      0.5750f to 0.9000f,
      0.5000f to 0.9025f,
      0.4250f to 0.9000f,
      0.3550f to 0.8760f,
      0.2950f to 0.8050f,
    )
  }

  // Level 5 rounded-rectangle center ring normalized to the 0.326f top road box (CLOCKWISE)
  val level5RingCtrlNorm = remember {
    listOf(
      0.2855f to 0.7200f,
      0.2862f to 0.6540f,
      0.2940f to 0.5980f,
      0.3420f to 0.5780f,
      0.4200f to 0.5772f,
      0.5000f to 0.5774f,
      0.5800f to 0.5772f,
      0.6580f to 0.5780f,
      0.7060f to 0.5980f,
      0.7140f to 0.6540f,
      0.7145f to 0.7200f,
      0.7100f to 0.7880f,
      0.6840f to 0.8460f,
      0.6300f to 0.8730f,
      0.5650f to 0.8790f,
      0.5000f to 0.8795f,
      0.4350f to 0.8790f,
      0.3700f to 0.8730f,
      0.3160f to 0.8460f,
      0.2905f to 0.7880f,
    )
  }

  // Level 6 & Level 7 blue-grey bordered heart-center ring normalized to the 0.320f top road box (CLOCKWISE)
  val level67HeartRingCtrlNorm = remember {
    listOf(
      0.2810f to 0.6615f,
      0.2916f to 0.5780f,
      0.3120f to 0.5210f,
      0.3452f to 0.4765f,
      0.3820f to 0.4525f,
      0.4250f to 0.4405f,
      0.4650f to 0.4480f,
      0.5000f to 0.4700f,
      0.5350f to 0.4480f,
      0.5750f to 0.4405f,
      0.6180f to 0.4525f,
      0.6548f to 0.4765f,
      0.6880f to 0.5210f,
      0.7084f to 0.5780f,
      0.7190f to 0.6615f,
      0.7110f to 0.7344f,
      0.6831f to 0.7978f,
      0.6418f to 0.8446f,
      0.5942f to 0.8725f,
      0.5464f to 0.8872f,
      0.4994f to 0.8918f,
      0.4524f to 0.8872f,
      0.4046f to 0.8725f,
      0.3570f to 0.8446f,
      0.3152f to 0.7982f,
      0.2878f to 0.7344f,
    )
  }

  // Level 8 rounded-triangle center ring normalized to the 0.326f top road box (CLOCKWISE)
  val level8RingCtrlNorm = remember {
    listOf(
      0.2506f to 0.7300f,
      0.2768f to 0.6569f,
      0.3125f to 0.5881f,
      0.3573f to 0.5230f,
      0.4094f to 0.4678f,
      0.4560f to 0.4360f,
      0.5000f to 0.4240f,
      0.5475f to 0.4384f,
      0.6072f to 0.4833f,
      0.6557f to 0.5408f,
      0.6978f to 0.6071f,
      0.7316f to 0.6778f,
      0.7510f to 0.7360f,
      0.7450f to 0.7940f,
      0.7120f to 0.8480f,
      0.6520f to 0.8800f,
      0.5760f to 0.8950f,
      0.5000f to 0.8970f,
      0.4240f to 0.8950f,
      0.3480f to 0.8780f,
      0.2850f to 0.8440f,
      0.2540f to 0.7940f,
    )
  }

  // Level 11 rounded-rectangle center ring normalized to the 0.3607f top road box (CLOCKWISE)
  val level11RingCtrlNorm = remember {
    listOf(
      0.2855f to 0.7200f,
      0.2862f to 0.6540f,
      0.2940f to 0.5980f,
      0.3420f to 0.5780f,
      0.4200f to 0.5772f,
      0.5000f to 0.5774f,
      0.5800f to 0.5772f,
      0.6580f to 0.5780f,
      0.7060f to 0.5980f,
      0.7140f to 0.6540f,
      0.7145f to 0.7200f,
      0.7100f to 0.7880f,
      0.6840f to 0.8460f,
      0.6300f to 0.8730f,
      0.5650f to 0.8790f,
      0.5000f to 0.8795f,
      0.4350f to 0.8790f,
      0.3700f to 0.8730f,
      0.3160f to 0.8460f,
      0.2905f to 0.7880f,
    )
  }

  // Level 12 cream-rimmed pointed-eye center ring normalized to the 0.3607f top road box (CLOCKWISE)
  val level12RingCtrlNorm = remember {
    listOf(
      0.2535f to 0.6780f,
      0.2685f to 0.6100f,
      0.3120f to 0.5580f,
      0.3735f to 0.5218f,
      0.4350f to 0.4840f,
      0.5000f to 0.4641f,
      0.5650f to 0.4840f,
      0.6262f to 0.5223f,
      0.6880f to 0.5580f,
      0.7315f to 0.6100f,
      0.7455f to 0.6780f,
      0.7190f to 0.7520f,
      0.6500f to 0.8220f,
      0.5720f to 0.8730f,
      0.5000f to 0.8953f,
      0.4280f to 0.8730f,
      0.3500f to 0.8220f,
      0.2810f to 0.7520f,
    )
  }

  // Level 13 cream-bordered winding boot center ring normalized to the 0.358f top road box (CLOCKWISE)
  val level13RingCtrlNorm = remember {
    listOf(
      0.2542f to 0.5135f,
      0.2612f to 0.4389f,
      0.3076f to 0.3869f,
      0.3714f to 0.3685f,
      0.4380f to 0.3663f,
      0.5048f to 0.3786f,
      0.5569f to 0.4260f,
      0.5658f to 0.4948f,
      0.5742f to 0.5681f,
      0.6169f to 0.6248f,
      0.6802f to 0.6560f,
      0.7371f to 0.6990f,
      0.7561f to 0.7704f,
      0.7344f to 0.8374f,
      0.6779f to 0.8723f,
      0.6123f to 0.8819f,
      0.5444f to 0.8853f,
      0.4761f to 0.8863f,
      0.4080f to 0.8862f,
      0.3406f to 0.8782f,
      0.2767f to 0.8256f,
      0.2575f to 0.7388f,
      0.2553f to 0.6650f,
      0.2546f to 0.5891f,
    )
  }

  // Level 14 cream-bordered triangular-dome center ring normalized to the 0.355f top road box (CLOCKWISE)
  val level14RingCtrlNorm = remember {
    listOf(
      0.2505f to 0.7302f,
      0.2769f to 0.6566f,
      0.3124f to 0.5880f,
      0.3574f to 0.5230f,
      0.4098f to 0.4676f,
      0.4560f to 0.4360f,
      0.5000f to 0.4220f,
      0.5478f to 0.4385f,
      0.6071f to 0.4833f,
      0.6556f to 0.5406f,
      0.6977f to 0.6068f,
      0.7316f to 0.6781f,
      0.7533f to 0.7547f,
      0.7336f to 0.8299f,
      0.6716f to 0.8724f,
      0.6015f to 0.8917f,
      0.5000f to 0.8985f,
      0.3805f to 0.8880f,
      0.3102f to 0.8641f,
      0.2551f to 0.8128f,
    )
  }

  // Level 25..30 cream-bordered U/smile center ring normalized to the 0.355f top road box (CLOCKWISE)
  val level25RingCtrlNorm = remember {
    listOf(
      0.2075f to 0.5250f,
      0.2160f to 0.4800f,
      0.2360f to 0.4485f,
      0.2700f to 0.4360f,
      0.3045f to 0.4480f,
      0.3365f to 0.5120f,
      0.3875f to 0.5554f,
      0.4440f to 0.5562f,
      0.5000f to 0.5563f,
      0.5560f to 0.5562f,
      0.6125f to 0.5554f,
      0.6635f to 0.5280f,
      0.6985f to 0.4500f,
      0.7330f to 0.4360f,
      0.7660f to 0.4480f,
      0.7935f to 0.4850f,
      0.7985f to 0.5200f,
      0.7970f to 0.5960f,
      0.7880f to 0.6780f,
      0.7735f to 0.7580f,
      0.7460f to 0.8340f,
      0.6885f to 0.8800f,
      0.6185f to 0.8928f,
      0.5590f to 0.8952f,
      0.5000f to 0.8955f,
      0.4410f to 0.8952f,
      0.3815f to 0.8928f,
      0.3285f to 0.8810f,
      0.2635f to 0.8380f,
      0.2345f to 0.7685f,
      0.2205f to 0.6890f,
      0.2105f to 0.6080f,
    )
  }

  val pathCache = remember { RoadDashPathCache() }

  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    if (w <= 1f || h <= 1f) return@Canvas

    if (pathCache.width != w || pathCache.height != h || pathCache.trackShape != trackShape) {
      val ring =
        when (trackShape) {
          TrackLoopShape.LEVEL25_CREAM_SMILE -> buildClosedRoadRingDashPath(level25RingCtrlNorm, w, h)
          TrackLoopShape.LEVEL14_CREAM_TRIANGLE -> buildClosedRoadRingDashPath(level14RingCtrlNorm, w, h)
          TrackLoopShape.LEVEL13_CREAM_BOOT -> buildClosedRoadRingDashPath(level13RingCtrlNorm, w, h)
          TrackLoopShape.LEVEL12_CREAM_EYE -> buildClosedRoadRingDashPath(level12RingCtrlNorm, w, h)
          TrackLoopShape.LEVEL11_CREAM_OVAL -> buildClosedRoadRingDashPath(level11RingCtrlNorm, w, h)
          TrackLoopShape.LEVEL8_TRIANGLE_LOOP -> buildClosedRoadRingDashPath(level8RingCtrlNorm, w, h)
          TrackLoopShape.LEVEL6_7_HEART_LOOP -> buildClosedRoadRingDashPath(level67HeartRingCtrlNorm, w, h)
          TrackLoopShape.LEVEL5_BOOT_LOOP -> buildClosedRoadRingDashPath(level5RingCtrlNorm, w, h)
          TrackLoopShape.LEVEL4_HEART_LOOP -> buildClosedRoadRingDashPath(level4RingCtrlNorm, w, h)
          TrackLoopShape.LEVEL2_BLUEGREY_OVAL, TrackLoopShape.LEVEL1_OVAL ->
            buildClosedRoadRingDashPath(level12BlueGreyRingCtrlNorm, w, h)
          TrackLoopShape.LEVEL2_ROUNDED_OVAL -> buildClosedRoadRingDashPath(level2RingCtrlNorm, w, h)
        }
      val ringMeasure = PathMeasure().apply { setPath(ring, true) }
      pathCache.width = w
      pathCache.height = h
      pathCache.trackShape = trackShape
      pathCache.ringPath = ring
      pathCache.ringLenPx = ringMeasure.length
    }

    val ringLenPx = pathCache.ringLenPx
    if (ringLenPx <= 1f) return@Canvas

    val targetPeriodPx = 22.dp.toPx()
    val periodCount = (ringLenPx / targetPeriodPx).roundToInt().coerceAtLeast(16)
    val exactPeriodPx = ringLenPx / periodCount
    val dashPx = exactPeriodPx * 0.44f
    val gapPx = (exactPeriodPx - dashPx).coerceAtLeast(1f)
    val phasePx = -(beltOffsetDp.dp.toPx() % exactPeriodPx)

    val strokeWidthPx = 3.0f.dp.toPx()
    val maskStrokeWidthPx = 7.0.dp.toPx()
    val dashIntervals = pathCache.dashIntervals
    val intervalsChanged = dashIntervals[0] != dashPx || dashIntervals[1] != gapPx
    if (intervalsChanged) {
      dashIntervals[0] = dashPx
      dashIntervals[1] = gapPx
    }
    if (pathCache.maskStrokeWidthPx != maskStrokeWidthPx) {
      pathCache.maskStrokeWidthPx = maskStrokeWidthPx
      pathCache.maskStroke = Stroke(width = maskStrokeWidthPx, cap = StrokeCap.Round, join = StrokeJoin.Round)
    }
    if (pathCache.brushHeight != h || pathCache.asphaltCoverBrush == null) {
      pathCache.brushHeight = h
      pathCache.asphaltCoverBrush =
        Brush.verticalGradient(
          colors = listOf(Color(0xFF374768), Color(0xFF334263), Color(0xFF2F3D5E)),
          startY = h * 0.56f,
          endY = h * 0.90f,
        )
    }
    val ringDashStroke =
      Stroke(
        width = strokeWidthPx,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round,
        pathEffect = PathEffect.dashPathEffect(dashIntervals, phasePx),
      )

    when (trackShape) {
      TrackLoopShape.LEVEL25_CREAM_SMILE -> {
        drawPath(
          path = pathCache.ringPath,
          color = Color(0xFF4E5768),
          style = pathCache.maskStroke!!,
        )
        drawPath(
          path = pathCache.ringPath,
          color = Color(0xFFD8E0F2).copy(alpha = 0.88f),
          style = ringDashStroke,
        )
      }
      TrackLoopShape.LEVEL14_CREAM_TRIANGLE -> {
        drawPath(
          path = pathCache.ringPath,
          color = Color(0xFF414E67),
          style = pathCache.maskStroke!!,
        )
        drawPath(
          path = pathCache.ringPath,
          color = Color(0xFFD8E0F2).copy(alpha = 0.88f),
          style = ringDashStroke,
        )
      }
      TrackLoopShape.LEVEL13_CREAM_BOOT -> {
        drawPath(
          path = pathCache.ringPath,
          color = Color(0xFF41516B),
          style = pathCache.maskStroke!!,
        )
        drawPath(
          path = pathCache.ringPath,
          color = Color(0xFFD8E0F2).copy(alpha = 0.88f),
          style = ringDashStroke,
        )
      }
      TrackLoopShape.LEVEL12_CREAM_EYE -> {
        drawPath(
          path = pathCache.ringPath,
          color = Color(0xFF495062),
          style = pathCache.maskStroke!!,
        )
        drawPath(
          path = pathCache.ringPath,
          color = Color(0xFFD8E0F2).copy(alpha = 0.88f),
          style = ringDashStroke,
        )
      }
      TrackLoopShape.LEVEL11_CREAM_OVAL -> {
        drawPath(
          path = pathCache.ringPath,
          color = Color(0xFF40526C),
          style = pathCache.maskStroke!!,
        )
        drawPath(
          path = pathCache.ringPath,
          color = Color(0xFFF4F6FA).copy(alpha = 0.92f),
          style = ringDashStroke,
        )
      }
      TrackLoopShape.LEVEL8_TRIANGLE_LOOP -> {
        // Mask out static dashes baked into game_road_loop_level8 center loop so only clockwise animated dashes show
        drawPath(
          path = pathCache.ringPath,
          color = Color(0xFF464D65),
          style = pathCache.maskStroke!!,
        )
        drawPath(
          path = pathCache.ringPath,
          color = Color(0xFFD8E0F2).copy(alpha = 0.88f),
          style = ringDashStroke,
        )
      }
      TrackLoopShape.LEVEL6_7_HEART_LOOP -> {
        // Mask out static dashes baked into game_road_loop_level6_7_heart center loop so only clockwise animated dashes show
        drawPath(
          path = pathCache.ringPath,
          color = Color(0xFF4B5667),
          style = pathCache.maskStroke!!,
        )
        drawPath(
          path = pathCache.ringPath,
          color = Color(0xFFDDE3E8).copy(alpha = 0.94f),
          style = ringDashStroke,
        )
      }
      TrackLoopShape.LEVEL5_BOOT_LOOP -> {
        // Mask out static dashes baked into game_road_loop_level5 center loop so only clockwise animated dashes show
        drawPath(
          path = pathCache.ringPath,
          color = Color(0xFF40526C),
          style = pathCache.maskStroke!!,
        )
        drawPath(
          path = pathCache.ringPath,
          color = Color(0xFFF4F6FA).copy(alpha = 0.92f),
          style = ringDashStroke,
        )
      }
      TrackLoopShape.LEVEL4_HEART_LOOP -> {
        // Mask out static dashes baked into game_road_loop_level4 center loop so only clockwise animated dashes show
        drawPath(
          path = pathCache.ringPath,
          color = Color(0xFF474F63),
          style = pathCache.maskStroke!!,
        )
        drawPath(
          path = pathCache.ringPath,
          color = Color(0xFFD8E0F2).copy(alpha = 0.88f),
          style = ringDashStroke,
        )
      }
      TrackLoopShape.LEVEL2_BLUEGREY_OVAL, TrackLoopShape.LEVEL1_OVAL -> {
        // Mask out static dashes baked into game_road_loop_level1_2_bluegrey center loop so only clockwise animated dashes show
        drawPath(
          path = pathCache.ringPath,
          color = Color(0xFF4B5667),
          style = pathCache.maskStroke!!,
        )
        drawPath(
          path = pathCache.ringPath,
          color = Color(0xFFDDE3E8).copy(alpha = 0.94f),
          style = ringDashStroke,
        )
      }
      TrackLoopShape.LEVEL2_ROUNDED_OVAL -> {
        // Mask out the static dashes baked into the Level 2 center oval so only the rotating dashes show
        drawPath(
          path = pathCache.ringPath,
          brush = pathCache.asphaltCoverBrush!!,
          style = pathCache.maskStroke!!,
        )
        drawPath(
          path = pathCache.ringPath,
          color = Color(0xFF7E8BB3).copy(alpha = 0.94f),
          style = ringDashStroke,
        )
      }
    }
  }
}

private class RoadDashPathCache {
  var width: Float = -1f
  var height: Float = -1f
  var trackShape: TrackLoopShape? = null
  var ringLenPx: Float = 0f
  var ringPath: Path = Path()
  val dashIntervals: FloatArray = FloatArray(2)
  var maskStrokeWidthPx: Float = -1f
  var maskStroke: Stroke? = null
  var brushHeight: Float = -1f
  var asphaltCoverBrush: Brush? = null
}

private fun buildClosedRoadRingDashPath(
  ctrlNorm: List<Pair<Float, Float>>,
  widthPx: Float,
  heightPx: Float,
): Path {
  val n = ctrlNorm.size
  val stepsPerSeg = 14
  return Path().apply {
    var first = true
    for (i in 0 until n) {
      val p0 = ctrlNorm[(i - 1 + n) % n]
      val p1 = ctrlNorm[i]
      val p2 = ctrlNorm[(i + 1) % n]
      val p3 = ctrlNorm[(i + 2) % n]
      for (s in 0 until stepsPerSeg) {
        val t = s.toFloat() / stepsPerSeg
        val t2 = t * t
        val t3 = t2 * t
        val nx =
          0.5f *
            (
              (2f * p1.first) +
                (-p0.first + p2.first) * t +
                (2f * p0.first - 5f * p1.first + 4f * p2.first - p3.first) * t2 +
                (-p0.first + 3f * p1.first - 3f * p2.first + p3.first) * t3
            )
        val ny =
          0.5f *
            (
              (2f * p1.second) +
                (-p0.second + p2.second) * t +
                (2f * p0.second - 5f * p1.second + 4f * p2.second - p3.second) * t2 +
                (-p0.second + 3f * p1.second - 3f * p2.second + p3.second) * t3
            )
        val px = nx * widthPx
        val py = ny * heightPx
        if (first) {
          moveTo(px, py)
          first = false
        } else {
          lineTo(px, py)
        }
      }
    }
    close()
  }
}

@Composable
private fun HardLevelIntroOverlay(
  visible: Boolean,
  eventId: Long,
  hudW: Dp,
  screenH: Dp,
  modifier: Modifier = Modifier,
) {
  val popScale = remember { Animatable(0.76f) }
  LaunchedEffect(visible, eventId) {
    if (visible && eventId > 0L) {
      popScale.snapTo(0.76f)
      popScale.animateTo(
        targetValue = 1f,
        animationSpec =
          spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
          ),
      )
    }
  }

  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(animationSpec = tween(durationMillis = 260)),
    exit = fadeOut(animationSpec = tween(durationMillis = 420)),
    modifier = modifier,
  ) {
    val infiniteTransition = rememberInfiniteTransition(label = "hard_intro_glow")
    val glowPulse by
      infiniteTransition.animateFloat(
        initialValue = 0.82f,
        targetValue = 1.12f,
        animationSpec =
          infiniteRepeatable(
            animation = tween(durationMillis = 540),
            repeatMode = RepeatMode.Reverse,
          ),
        label = "hard_intro_glow_pulse",
      )
    val badgeW = hudW * 0.78f
    val badgeH = badgeW / (1662f / 719f)
    val badgeTop = screenH * 0.340f

    Box(modifier = Modifier.fillMaxSize().testTag("hard_level_intro_overlay")) {
      // Soft warm reddish-amber ambient lighting + radial crimson glow matching the Level 8 HARD intro reference
      Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val glowCenter = Offset(w * 0.5f, (badgeTop + badgeH * 0.55f).toPx())
        val outerRadius = maxOf(w, h) * 0.72f

        // Base warm reddish atmospheric tint across the screen
        drawRect(color = Color(0xFF9C1606).copy(alpha = 0.28f))

        // Subtle outer warm crimson edge vignette
        drawRect(
          brush =
            Brush.radialGradient(
              0.00f to Color.Transparent,
              0.52f to Color(0xFF8C0D02).copy(alpha = 0.16f),
              1.00f to Color(0xFF4F0501).copy(alpha = 0.42f),
              center = glowCenter,
              radius = outerRadius,
            )
        )

        // Pulsing soft reddish-orange ambient lighting behind the devil icon & HARD ribbon
        drawCircle(
          brush =
            Brush.radialGradient(
              0.00f to Color(0xFFFF4D1C).copy(alpha = 0.42f * glowPulse.coerceAtMost(1.0f)),
              0.38f to Color(0xFFE0220A).copy(alpha = 0.28f * glowPulse.coerceAtMost(1.0f)),
              0.72f to Color(0xFFAD1404).copy(alpha = 0.12f),
              1.00f to Color.Transparent,
              center = glowCenter,
              radius = w * 0.62f * glowPulse,
            ),
          radius = w * 0.62f * glowPulse,
          center = glowCenter,
        )
      }

      Image(
        painter = painterResource(id = R.drawable.banner_level_hard_intro),
        contentDescription = "Hard Level",
        contentScale = ContentScale.Fit,
        modifier =
          Modifier
            .align(Alignment.TopCenter)
            .padding(top = badgeTop)
            .size(width = badgeW, height = badgeH)
            .graphicsLayer {
              scaleX = popScale.value
              scaleY = popScale.value
            }
            .testTag("hard_level_intro_badge"),
      )
    }
  }
}

