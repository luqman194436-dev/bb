package com.example

import com.example.game.CollisionEngine
import com.example.game.LevelRepository
import com.example.game.VehicleEntity
import org.junit.Assert.*
import org.junit.Test

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun classicLevels_haveNoOverlapsAndAreSolvable() {
    for (lvl in listOf(1, 3, 4)) {
      val def = LevelRepository.getLevel(lvl)
      val entities =
        def.vehicles.mapIndexed { idx, spec ->
          VehicleEntity(
            id = idx + 1,
            color = spec.color,
            direction = spec.direction,
            capacity = spec.capacity,
            x = spec.x,
            y = spec.y,
            customAngleDeg = spec.customAngleDeg,
            isMystery = spec.isMystery,
          )
        }
      for (i in entities.indices) {
        val boxA = CollisionEngine.boxForVehicle(entities[i])
        for (j in i + 1 until entities.size) {
          val boxB = CollisionEngine.boxForVehicle(entities[j])
          assertFalse(
            "Level $lvl buses ${i + 1} (${entities[i].color}, x=${entities[i].x}, y=${entities[i].y}) and ${j + 1} (${entities[j].color}, x=${entities[j].x}, y=${entities[j].y}) overlap",
            CollisionEngine.overlaps(boxA, boxB),
          )
        }
      }
      val remaining = entities.toMutableList()
      var progress = true
      while (remaining.isNotEmpty() && progress) {
        progress = false
        val iter = remaining.iterator()
        while (iter.hasNext()) {
          val v = iter.next()
          if (CollisionEngine.checkPath(v, remaining, def.gridCols, def.gridRows).isClear) {
            iter.remove()
            progress = true
          }
        }
      }
      assertTrue(
        "Level $lvl stuck (${remaining.size}): " +
          remaining.joinToString { "#${it.id}(${it.color},ang=${it.effectiveAngleDeg},m=${it.isMystery},x=${it.x},y=${it.y})" },
        remaining.isEmpty(),
      )
      assertEquals(
        "Level $lvl passenger parity mismatch",
        def.vehicles.sumOf { it.capacity },
        def.passengerSequence.size,
      )
    }
  }

  @Test
  fun level4_mysteryBusesAreBlockedInitiallyAndRevealSequentially() {
    val def = LevelRepository.getLevel(4)
    assertEquals(52, def.vehicles.size)
    assertEquals(15, def.vehicles.count { it.isMystery })

    val entities =
      def.vehicles.mapIndexed { idx, spec ->
        VehicleEntity(
          id = idx + 1,
          color = spec.color,
          direction = spec.direction,
          capacity = spec.capacity,
          x = spec.x,
          y = spec.y,
          customAngleDeg = spec.customAngleDeg,
          isMystery = spec.isMystery,
        )
      }

    // Check every bus stays inside grid bounds
    for (v in entities) {
      val corners = CollisionEngine.boxForVehicle(v).corners()
      for ((px, py) in corners) {
        assertTrue("Bus #${v.id} x=$px out of bounds", px >= -0.05f && px <= def.gridCols + 0.05f)
        assertTrue("Bus #${v.id} y=$py out of bounds", py >= -0.05f && py <= def.gridRows + 0.05f)
      }
    }

    // Verify zero visual body overlap (tight margins) between all 52 buses
    for (i in entities.indices) {
      val a = entities[i]
      val visA =
        CollisionEngine.boxFor(
          cx = a.x,
          cy = a.y,
          lengthInCells = a.lengthInCells,
          widthInCells = a.widthInCells,
          angleDeg = a.effectiveAngleDeg,
          shrinkMargin = 0.03f,
          shrinkWidthMargin = 0.04f,
        )
      for (j in i + 1 until entities.size) {
        val b = entities[j]
        val visB =
          CollisionEngine.boxFor(
            cx = b.x,
            cy = b.y,
            lengthInCells = b.lengthInCells,
            widthInCells = b.widthInCells,
            angleDeg = b.effectiveAngleDeg,
            shrinkMargin = 0.03f,
            shrinkWidthMargin = 0.04f,
          )
        assertFalse(
          "Level 4 visual overlap between #${a.id}(x=${a.x},y=${a.y},ang=${a.effectiveAngleDeg}) and #${b.id}(x=${b.x},y=${b.y},ang=${b.effectiveAngleDeg})",
          CollisionEngine.overlaps(visA, visB),
        )
      }
    }

    // All 15 mystery buses must be blocked at start
    val initiallyClearMystery =
      entities.filter {
        it.isMystery && CollisionEngine.checkPath(it, entities, def.gridCols, def.gridRows).isClear
      }
    assertTrue(
      "Mystery buses should be blocked at start, but these were clear: " +
        initiallyClearMystery.joinToString { "#${it.id}(x=${it.x},y=${it.y},ang=${it.effectiveAngleDeg})" },
      initiallyClearMystery.isEmpty(),
    )

    // Simulate clearing clear buses one-by-one and verify every mystery bus opens before it can exit
    val sim = entities.toMutableList()
    var revealedCount = 0
    while (sim.isNotEmpty()) {
      // Reveal step matching revealClearMysteryVehicles
      for (k in sim.indices) {
        val v = sim[k]
        if (v.isMystery && CollisionEngine.checkPath(v, sim, def.gridCols, def.gridRows).isClear) {
          sim[k] = v.copy(isMystery = false)
          revealedCount++
        }
      }
      val nextClear =
        sim.firstOrNull { !it.isMystery && CollisionEngine.checkPath(it, sim, def.gridCols, def.gridRows).isClear }
      assertNotNull("Expected an unblocked revealed bus to exit (${sim.size} remaining)", nextClear)
      sim.remove(nextClear!!)
    }
    assertEquals(15, revealedCount)

    assertTrue("Level 4 must be DFS solvable", CollisionEngine.canClearAll(entities, emptyList(), def.gridCols, def.gridRows))
  }

  @Test
  fun laneGeometry_packsFourColumnsCurbToCurb() {
    for (shape in com.example.game.TrackLoopShape.entries) {
      val geom = com.example.game.LaneGeometry(widthDp = 411f, heightDp = 915f, trackShape = shape)
      val ringRows = (geom.ringLenDp / geom.rowSpacingDp).toInt()
      assertTrue("$shape should pack 36..56 rows in ring (was $ringRows)", ringRows in 36..56)
      for (frac in listOf(0f, 0.25f, 0.5f, 0.75f)) {
        val d = geom.ringLenDp * frac
        val (_, c0) = geom.passengerCoords(com.example.game.ConveyorSegment.RING, d, 0)
        val (_, c3) = geom.passengerCoords(com.example.game.ConveyorSegment.RING, d, 3)
        val span = kotlin.math.hypot(c3.first - c0.first, c3.second - c0.second)
        val localHalf = geom.localSafeHalfRoadWidthDp(com.example.game.ConveyorSegment.RING, d)
        assertTrue(
          "$shape at frac=$frac span=$span should stay inside curbs (localHalf=$localHalf)",
          span >= localHalf * 0.80f && span <= localHalf * 2.00f,
        )
      }
    }
  }

  @Test
  fun levels25To30_useNewSmilePassengerRoad() {
    assertEquals(com.example.game.TrackLoopShape.LEVEL14_CREAM_TRIANGLE, com.example.game.trackShapeForLevel(24))
    for (lvl in 25..30) {
      assertEquals(
        "Level $lvl should use LEVEL25_CREAM_SMILE",
        com.example.game.TrackLoopShape.LEVEL25_CREAM_SMILE,
        com.example.game.trackShapeForLevel(lvl),
      )
    }
    assertEquals(com.example.game.TrackLoopShape.LEVEL14_CREAM_TRIANGLE, com.example.game.trackShapeForLevel(31))
    assertEquals(
      R.drawable.game_road_loop_level25,
      com.example.game.roadDrawableForTrackShape(com.example.game.TrackLoopShape.LEVEL25_CREAM_SMILE),
    )
  }

  @Test
  fun homeBackground_levels11To20_useWinterHouseImage() {
    for (lvl in 1..10) {
      assertEquals(
        "Level $lvl should use default home background",
        R.drawable.home_play_fg,
        com.example.ui.screens.homeBackgroundDrawableForLevel(lvl),
      )
    }
    for (lvl in 11..20) {
      assertEquals(
        "Level $lvl should use winter house home background",
        R.drawable.home_play_fg_level11_winter,
        com.example.ui.screens.homeBackgroundDrawableForLevel(lvl),
      )
    }
    for (lvl in 21..30) {
      assertEquals(
        "Level $lvl should use desert house home background",
        R.drawable.home_play_fg_level21,
        com.example.ui.screens.homeBackgroundDrawableForLevel(lvl),
      )
    }
  }

  @Test
  fun level13_hasNoOverlapsAndIsFullySolvable() {
    val def = LevelRepository.getLevel(13)
    assertEquals(68, def.vehicles.size)
    assertEquals(16, def.vehicles.count { it.isMystery })
    assertEquals(6, def.tunnels.size)
    assertEquals(3, def.tunnels.count { it.spawnDirection == com.example.game.Direction.LEFT && it.queue.size == 2 })
    assertEquals(3, def.tunnels.count { it.spawnDirection == com.example.game.Direction.RIGHT && it.queue.size == 2 })

    val entities =
      def.vehicles.mapIndexed { idx, spec ->
        VehicleEntity(
          id = idx + 1,
          color = spec.color,
          direction = spec.direction,
          capacity = spec.capacity,
          x = spec.x,
          y = spec.y,
          customAngleDeg = spec.customAngleDeg,
          isMystery = spec.isMystery,
          lengthOverrideCells = spec.lengthOverrideCells,
          widthOverrideCells = spec.widthOverrideCells,
        )
      }

    // Verify zero visual body overlap across all 68 visible buses
    for (i in entities.indices) {
      val a = entities[i]
      val visA =
        CollisionEngine.boxFor(
          cx = a.x,
          cy = a.y,
          lengthInCells = a.lengthInCells,
          widthInCells = a.widthInCells,
          angleDeg = a.effectiveAngleDeg,
          shrinkMargin = 0.02f,
          shrinkWidthMargin = 0.03f,
        )
      for (j in i + 1 until entities.size) {
        val b = entities[j]
        val visB =
          CollisionEngine.boxFor(
            cx = b.x,
            cy = b.y,
            lengthInCells = b.lengthInCells,
            widthInCells = b.widthInCells,
            angleDeg = b.effectiveAngleDeg,
            shrinkMargin = 0.02f,
            shrinkWidthMargin = 0.03f,
          )
        assertFalse(
          "Level 13 overlap between #${a.id}(${a.color},x=${a.x},y=${a.y}) and #${b.id}(${b.color},x=${b.x},y=${b.y})",
          CollisionEngine.overlaps(visA, visB),
        )
      }
    }

    // Verify exact passenger parity across visible + tunnel-queued buses (including per-color counts)
    val totalSeats = def.vehicles.sumOf { it.capacity } + def.tunnels.sumOf { t -> t.queue.sumOf { it.capacity } }
    assertEquals(totalSeats, def.passengerSequence.size)
    val expectedByColor =
      (def.vehicles.map { it.color to it.capacity } +
        def.tunnels.flatMap { t -> t.queue.map { it.color to it.capacity } })
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, caps) -> caps.sum() }
    val actualByColor = def.passengerSequence.groupingBy { it }.eachCount()
    assertEquals(expectedByColor, actualByColor)

    // Simulate clearing all visible + tunnel-queued buses
    val active = entities.toMutableList()
    val tunnelStates =
      def.tunnels.mapIndexed { idx, t ->
        com.example.game.TunnelState(
          id = 1000 + idx,
          side = t.side,
          row = t.row,
          queue = t.queue,
          portalX = t.portalX,
          portalY = t.portalY,
          spawnX = t.spawnX,
          spawnY = t.spawnY,
          spawnDirection = t.spawnDirection,
        )
      }.toMutableList()
    var nextId = 500
    var safety = 0
    while ((active.isNotEmpty() || tunnelStates.any { it.queue.isNotEmpty() }) && safety < 300) {
      safety++
      var spawned: Boolean
      do {
        spawned = false
        for (tIdx in tunnelStates.indices) {
          val t = tunnelStates[tIdx]
          if (t.queue.isEmpty()) continue
          val spec = t.queue.first()
          val cand =
            VehicleEntity(
              id = nextId,
              color = spec.color,
              direction = spec.direction,
              capacity = spec.capacity,
              x = t.spawnX!!,
              y = t.spawnY!!,
              lengthOverrideCells = spec.lengthOverrideCells,
              widthOverrideCells = spec.widthOverrideCells,
            )
          val cb = CollisionEngine.boxForVehicle(cand)
          if (active.none { CollisionEngine.overlaps(cb, CollisionEngine.boxForVehicle(it)) }) {
            nextId++
            active.add(cand)
            tunnelStates[tIdx] = t.copy(queue = t.queue.drop(1))
            spawned = true
          }
        }
      } while (spawned)
      val clear = active.firstOrNull { CollisionEngine.checkPath(it, active, def.gridCols, def.gridRows, tunnelStates).isClear }
      assertNotNull("Expected a clear bus (${active.size} remaining, ${tunnelStates.sumOf { it.queue.size }} in tunnels)", clear)
      active.remove(clear!!)
    }
    assertTrue(active.isEmpty() && tunnelStates.all { it.queue.isEmpty() })
  }

  @Test
  fun level14_hasNoOverlapsAndIsFullySolvable() {
    val def = LevelRepository.getLevel(14)
    assertEquals(72, def.vehicles.size)
    assertEquals(19, def.vehicles.count { it.isMystery })
    assertFalse(def.uprightMysteryGlyph)
    assertEquals(2, def.tunnels.size)
    assertEquals(1, def.tunnels.count { it.spawnDirection == com.example.game.Direction.DOWN && it.queue.size == 4 })
    assertEquals(1, def.tunnels.count { it.spawnDirection == com.example.game.Direction.UP && it.queue.size == 4 })

    val entities =
      def.vehicles.mapIndexed { idx, spec ->
        VehicleEntity(
          id = idx + 1,
          color = spec.color,
          direction = spec.direction,
          capacity = spec.capacity,
          x = spec.x,
          y = spec.y,
          customAngleDeg = spec.customAngleDeg,
          isMystery = spec.isMystery,
          lengthOverrideCells = spec.lengthOverrideCells,
          widthOverrideCells = spec.widthOverrideCells,
        )
      }

    // Verify zero visual body overlap across all 72 visible buses
    for (i in entities.indices) {
      val a = entities[i]
      val visA =
        CollisionEngine.boxFor(
          cx = a.x,
          cy = a.y,
          lengthInCells = a.lengthInCells,
          widthInCells = a.widthInCells,
          angleDeg = a.effectiveAngleDeg,
          shrinkMargin = 0.02f,
          shrinkWidthMargin = 0.03f,
        )
      for (j in i + 1 until entities.size) {
        val b = entities[j]
        val visB =
          CollisionEngine.boxFor(
            cx = b.x,
            cy = b.y,
            lengthInCells = b.lengthInCells,
            widthInCells = b.widthInCells,
            angleDeg = b.effectiveAngleDeg,
            shrinkMargin = 0.02f,
            shrinkWidthMargin = 0.03f,
          )
        assertFalse(
          "Level 14 overlap between #${a.id}(${a.color},x=${a.x},y=${a.y}) and #${b.id}(${b.color},x=${b.x},y=${b.y})",
          CollisionEngine.overlaps(visA, visB),
        )
      }
    }

    // Verify exact passenger parity across visible + tunnel-queued buses (including per-color counts)
    val totalSeats = def.vehicles.sumOf { it.capacity } + def.tunnels.sumOf { t -> t.queue.sumOf { it.capacity } }
    assertEquals(totalSeats, def.passengerSequence.size)
    val expectedByColor =
      (def.vehicles.map { it.color to it.capacity } +
        def.tunnels.flatMap { t -> t.queue.map { it.color to it.capacity } })
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, caps) -> caps.sum() }
    val actualByColor = def.passengerSequence.groupingBy { it }.eachCount()
    assertEquals(expectedByColor, actualByColor)

    val tunnelStates =
      def.tunnels.mapIndexed { idx, t ->
        com.example.game.TunnelState(
          id = 1000 + idx,
          side = t.side,
          row = t.row,
          queue = t.queue,
          portalX = t.portalX,
          portalY = t.portalY,
          spawnX = t.spawnX,
          spawnY = t.spawnY,
          spawnDirection = t.spawnDirection,
        )
      }.toMutableList()

    // All 19 mystery buses must be blocked initially
    val initiallyClearMystery =
      entities.filter {
        it.isMystery && CollisionEngine.checkPath(it, entities, def.gridCols, def.gridRows, tunnelStates).isClear
      }
    assertTrue(
      "Level 14 mystery buses should be blocked initially: " +
        initiallyClearMystery.joinToString { "#${it.id}(${it.color},${it.direction})" },
      initiallyClearMystery.isEmpty(),
    )

    // Simulate clearing all 72 visible + 8 tunnel-queued buses
    val active = entities.toMutableList()
    var nextId = 500
    var safety = 0
    while ((active.isNotEmpty() || tunnelStates.any { it.queue.isNotEmpty() }) && safety < 300) {
      safety++
      var spawned: Boolean
      do {
        spawned = false
        for (tIdx in tunnelStates.indices) {
          val t = tunnelStates[tIdx]
          if (t.queue.isEmpty()) continue
          val spec = t.queue.first()
          val cand =
            VehicleEntity(
              id = nextId,
              color = spec.color,
              direction = spec.direction,
              capacity = spec.capacity,
              x = t.spawnX!!,
              y = t.spawnY!!,
              lengthOverrideCells = spec.lengthOverrideCells,
              widthOverrideCells = spec.widthOverrideCells,
            )
          val cb = CollisionEngine.boxForVehicle(cand)
          if (active.none { CollisionEngine.overlaps(cb, CollisionEngine.boxForVehicle(it)) }) {
            nextId++
            active.add(cand)
            tunnelStates[tIdx] = t.copy(queue = t.queue.drop(1))
            spawned = true
          }
        }
      } while (spawned)
      val clear = active.firstOrNull { CollisionEngine.checkPath(it, active, def.gridCols, def.gridRows, tunnelStates).isClear }
      assertNotNull("Expected a clear bus (${active.size} remaining, ${tunnelStates.sumOf { it.queue.size }} in tunnels)", clear)
      active.remove(clear!!)
    }
    assertTrue(active.isEmpty() && tunnelStates.all { it.queue.isEmpty() })
  }

  @Test
  fun level15_hasNoOverlapsAndIsFullySolvable() {
    val def = LevelRepository.getLevel(15)
    assertTrue("Level 15 should have at least 45 large 40-seat buses", def.vehicles.count { it.capacity == 40 } >= 45)
    assertEquals(20, def.vehicles.count { it.isMystery })
    assertFalse(def.uprightMysteryGlyph)
    assertEquals(2, def.tunnels.size)

    val entities =
      def.vehicles.mapIndexed { idx, spec ->
        VehicleEntity(
          id = idx + 1,
          color = spec.color,
          direction = spec.direction,
          capacity = spec.capacity,
          x = spec.x,
          y = spec.y,
          customAngleDeg = spec.customAngleDeg,
          isMystery = spec.isMystery,
          lengthOverrideCells = spec.lengthOverrideCells,
          widthOverrideCells = spec.widthOverrideCells,
        )
      }

    // Verify zero visual body overlap across all visible buses
    for (i in entities.indices) {
      val a = entities[i]
      val visA =
        CollisionEngine.boxFor(
          cx = a.x,
          cy = a.y,
          lengthInCells = a.lengthInCells,
          widthInCells = a.widthInCells,
          angleDeg = a.effectiveAngleDeg,
          shrinkMargin = 0.02f,
          shrinkWidthMargin = 0.03f,
        )
      for (j in i + 1 until entities.size) {
        val b = entities[j]
        val visB =
          CollisionEngine.boxFor(
            cx = b.x,
            cy = b.y,
            lengthInCells = b.lengthInCells,
            widthInCells = b.widthInCells,
            angleDeg = b.effectiveAngleDeg,
            shrinkMargin = 0.02f,
            shrinkWidthMargin = 0.03f,
          )
        assertFalse(
          "Level 15 overlap between #${a.id}(${a.color},x=${a.x},y=${a.y}) and #${b.id}(${b.color},x=${b.x},y=${b.y})",
          CollisionEngine.overlaps(visA, visB),
        )
      }
    }

    // Verify exact passenger parity across visible + tunnel-queued buses (including per-color counts)
    val totalSeats = def.vehicles.sumOf { it.capacity } + def.tunnels.sumOf { t -> t.queue.sumOf { it.capacity } }
    assertEquals(totalSeats, def.passengerSequence.size)
    val expectedByColor =
      (def.vehicles.map { it.color to it.capacity } +
        def.tunnels.flatMap { t -> t.queue.map { it.color to it.capacity } })
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, caps) -> caps.sum() }
    val actualByColor = def.passengerSequence.groupingBy { it }.eachCount()
    assertEquals(expectedByColor, actualByColor)

    val tunnelStates =
      def.tunnels.mapIndexed { idx, t ->
        com.example.game.TunnelState(
          id = 1000 + idx,
          side = t.side,
          row = t.row,
          queue = t.queue,
          portalX = t.portalX,
          portalY = t.portalY,
          spawnX = t.spawnX,
          spawnY = t.spawnY,
          spawnDirection = t.spawnDirection,
        )
      }.toMutableList()

    // All mystery buses must be blocked initially
    val initiallyClearMystery =
      entities.filter {
        it.isMystery && CollisionEngine.checkPath(it, entities, def.gridCols, def.gridRows, tunnelStates).isClear
      }
    assertTrue(
      "Level 15 mystery buses should be blocked initially: " +
        initiallyClearMystery.joinToString { "#${it.id}(${it.color},${it.direction},x=${it.x},y=${it.y})" },
      initiallyClearMystery.isEmpty(),
    )

    // Simulate clearing all visible + tunnel-queued buses
    val active = entities.toMutableList()
    var nextId = 500
    var safety = 0
    while ((active.isNotEmpty() || tunnelStates.any { it.queue.isNotEmpty() }) && safety < 300) {
      safety++
      var spawned: Boolean
      do {
        spawned = false
        for (tIdx in tunnelStates.indices) {
          val t = tunnelStates[tIdx]
          if (t.queue.isEmpty()) continue
          val spec = t.queue.first()
          val cand =
            VehicleEntity(
              id = nextId,
              color = spec.color,
              direction = spec.direction,
              capacity = spec.capacity,
              x = t.spawnX!!,
              y = t.spawnY!!,
              lengthOverrideCells = spec.lengthOverrideCells,
              widthOverrideCells = spec.widthOverrideCells,
            )
          val cb = CollisionEngine.boxForVehicle(cand)
          if (active.none { CollisionEngine.overlaps(cb, CollisionEngine.boxForVehicle(it)) }) {
            nextId++
            active.add(cand)
            tunnelStates[tIdx] = t.copy(queue = t.queue.drop(1))
            spawned = true
          }
        }
      } while (spawned)
      val clear = active.firstOrNull { CollisionEngine.checkPath(it, active, def.gridCols, def.gridRows, tunnelStates).isClear }
      assertNotNull(
        "Expected a clear bus (${active.size} remaining, ${tunnelStates.sumOf { it.queue.size }} in tunnels): " +
          active.joinToString { "#${it.id}(${it.direction},x=${it.x},y=${it.y})" },
        clear,
      )
      active.remove(clear!!)
    }
    assertTrue(active.isEmpty() && tunnelStates.all { it.queue.isEmpty() })
  }

  @Test
  fun level16_hasNoOverlapsAndIsFullySolvableWithRotateMechanic() {
    val def = LevelRepository.getLevel(16)
    assertEquals(37, def.vehicles.size)
    assertEquals(12, def.vehicles.count { it.isRotate })
    assertEquals(25, def.vehicles.count { !it.isRotate })
    assertTrue(def.tunnels.isEmpty())

    val entities =
      def.vehicles.mapIndexed { idx, spec ->
        VehicleEntity(
          id = idx + 1,
          color = spec.color,
          direction = spec.direction,
          capacity = spec.capacity,
          x = spec.x,
          y = spec.y,
          customAngleDeg = spec.customAngleDeg,
          isMystery = spec.isMystery,
          isRotate = spec.isRotate,
          lengthOverrideCells = spec.lengthOverrideCells,
          widthOverrideCells = spec.widthOverrideCells,
        )
      }

    // Verify zero visual body overlap across all 37 buses
    for (i in entities.indices) {
      val a = entities[i]
      val visA =
        CollisionEngine.boxFor(
          cx = a.x,
          cy = a.y,
          lengthInCells = a.lengthInCells,
          widthInCells = a.widthInCells,
          angleDeg = a.effectiveAngleDeg,
          shrinkMargin = 0.02f,
          shrinkWidthMargin = 0.03f,
        )
      for (j in i + 1 until entities.size) {
        val b = entities[j]
        val visB =
          CollisionEngine.boxFor(
            cx = b.x,
            cy = b.y,
            lengthInCells = b.lengthInCells,
            widthInCells = b.widthInCells,
            angleDeg = b.effectiveAngleDeg,
            shrinkMargin = 0.02f,
            shrinkWidthMargin = 0.03f,
          )
        assertFalse(
          "Level 16 overlap between #${a.id}(${a.color},x=${a.x},y=${a.y}) and #${b.id}(${b.color},x=${b.x},y=${b.y})",
          CollisionEngine.overlaps(visA, visB),
        )
      }
    }

    // Verify exact passenger parity (total + per color)
    val totalSeats = def.vehicles.sumOf { it.capacity }
    assertEquals(totalSeats, def.passengerSequence.size)
    val expectedByColor =
      def.vehicles
        .groupBy({ it.color }, { it.capacity })
        .mapValues { (_, caps) -> caps.sum() }
    val actualByColor = def.passengerSequence.groupingBy { it }.eachCount()
    assertEquals(expectedByColor, actualByColor)

    // Simulate clearing all 37 buses with the exact rotate rule (arrow bus exits -> all rotate buses flip 180°)
    val active = entities.toMutableList()
    var safety = 0
    while (active.isNotEmpty() && safety < 200) {
      safety++
      val clear = active.firstOrNull { CollisionEngine.checkPath(it, active, def.gridCols, def.gridRows).isClear }
      assertNotNull(
        "Expected a clear bus (${active.size} remaining): " +
          active.joinToString { "#${it.id}(${it.direction},rot=${it.isRotate},x=${it.x},y=${it.y})" },
        clear,
      )
      active.remove(clear!!)
      if (!clear.isRotate) {
        for (i in active.indices) {
          val v = active[i]
          if (v.isRotate) {
            active[i] =
              v.copy(
                direction = v.direction.opposite(),
                customAngleDeg = v.customAngleDeg?.let { ((it + 180f) % 360f + 360f) % 360f },
              )
          }
        }
      }
    }
    assertTrue(active.isEmpty())
  }

  @Test
  fun level17_hasNoOverlapsAndIsFullySolvableWithRotateMechanic() {
    val def = LevelRepository.getLevel(17)
    assertEquals(48, def.vehicles.size)
    assertEquals(19, def.vehicles.count { it.isRotate })
    assertEquals(29, def.vehicles.count { !it.isRotate })
    assertEquals(0, def.vehicles.count { it.isMystery })
    assertTrue(def.tunnels.isEmpty())

    val entities =
      def.vehicles.mapIndexed { idx, spec ->
        VehicleEntity(
          id = idx + 1,
          color = spec.color,
          direction = spec.direction,
          capacity = spec.capacity,
          x = spec.x,
          y = spec.y,
          customAngleDeg = spec.customAngleDeg,
          isMystery = spec.isMystery,
          isRotate = spec.isRotate,
          lengthOverrideCells = spec.lengthOverrideCells,
          widthOverrideCells = spec.widthOverrideCells,
        )
      }

    for (i in entities.indices) {
      val a = entities[i]
      val visA =
        CollisionEngine.boxFor(
          cx = a.x,
          cy = a.y,
          lengthInCells = a.lengthInCells,
          widthInCells = a.widthInCells,
          angleDeg = a.effectiveAngleDeg,
          shrinkMargin = 0.02f,
          shrinkWidthMargin = 0.03f,
        )
      for (j in i + 1 until entities.size) {
        val b = entities[j]
        val visB =
          CollisionEngine.boxFor(
            cx = b.x,
            cy = b.y,
            lengthInCells = b.lengthInCells,
            widthInCells = b.widthInCells,
            angleDeg = b.effectiveAngleDeg,
            shrinkMargin = 0.02f,
            shrinkWidthMargin = 0.03f,
          )
        assertFalse(
          "Level 17 overlap between #${a.id}(${a.color},a=${a.effectiveAngleDeg},x=${a.x},y=${a.y}) and #${b.id}(${b.color},a=${b.effectiveAngleDeg},x=${b.x},y=${b.y})",
          CollisionEngine.overlaps(visA, visB),
        )
      }
    }

    val totalSeats = def.vehicles.sumOf { it.capacity }
    assertEquals(totalSeats, def.passengerSequence.size)
    val expectedByColor =
      def.vehicles
        .groupBy({ it.color }, { it.capacity })
        .mapValues { (_, caps) -> caps.sum() }
    val actualByColor = def.passengerSequence.groupingBy { it }.eachCount()
    assertEquals(expectedByColor, actualByColor)

    assertTrue(
      "Level 17 must be fully solvable with the arrow-triggers-rotate mechanic",
      canSolveWithRotateDfs(entities, def.gridCols, def.gridRows),
    )
  }

  @Test
  fun level18_hasNoOverlapsAndIsFullySolvableWithRotateAndMystery() {
    val def = LevelRepository.getLevel(18)
    assertEquals(63, def.vehicles.size)
    assertEquals(4, def.vehicles.count { it.isMystery })
    assertEquals(1, def.vehicles.count { it.isMystery && it.isRotate })
    assertTrue(def.tunnels.isEmpty())

    val entities =
      def.vehicles.mapIndexed { idx, spec ->
        VehicleEntity(
          id = idx + 1,
          color = spec.color,
          direction = spec.direction,
          capacity = spec.capacity,
          x = spec.x,
          y = spec.y,
          customAngleDeg = spec.customAngleDeg,
          isMystery = spec.isMystery,
          isRotate = spec.isRotate,
          lengthOverrideCells = spec.lengthOverrideCells,
          widthOverrideCells = spec.widthOverrideCells,
        )
      }

    // Verify all 4 mystery buses start blocked
    for (m in entities.filter { it.isMystery }) {
      val path = CollisionEngine.checkPath(m, entities, def.gridCols, def.gridRows)
      assertFalse(
        "Mystery bus #${m.id}(x=${m.x},y=${m.y},a=${m.effectiveAngleDeg}) should start blocked!",
        path.isClear,
      )
    }

    for (i in entities.indices) {
      val a = entities[i]
      val visA =
        CollisionEngine.boxFor(
          cx = a.x,
          cy = a.y,
          lengthInCells = a.lengthInCells,
          widthInCells = a.widthInCells,
          angleDeg = a.effectiveAngleDeg,
          shrinkMargin = 0.02f,
          shrinkWidthMargin = 0.03f,
        )
      for (j in i + 1 until entities.size) {
        val b = entities[j]
        val visB =
          CollisionEngine.boxFor(
            cx = b.x,
            cy = b.y,
            lengthInCells = b.lengthInCells,
            widthInCells = b.widthInCells,
            angleDeg = b.effectiveAngleDeg,
            shrinkMargin = 0.02f,
            shrinkWidthMargin = 0.03f,
          )
        assertFalse(
          "Level 18 overlap between #${a.id}(${a.color},a=${a.effectiveAngleDeg},x=${a.x},y=${a.y}) and #${b.id}(${b.color},a=${b.effectiveAngleDeg},x=${b.x},y=${b.y})",
          CollisionEngine.overlaps(visA, visB),
        )
      }
    }

    val totalSeats = def.vehicles.sumOf { it.capacity }
    assertEquals(totalSeats, def.passengerSequence.size)
    val expectedByColor =
      def.vehicles
        .groupBy({ it.color }, { it.capacity })
        .mapValues { (_, caps) -> caps.sum() }
    val actualByColor = def.passengerSequence.groupingBy { it }.eachCount()
    assertEquals(expectedByColor, actualByColor)

    val stuckDiag = StringBuilder()
    val solved = canSolveWithRotateDfs(entities, def.gridCols, def.gridRows, stuckDiag)
    assertTrue(
      "Level 18 must be fully solvable with the rotate + mystery mechanics ($stuckDiag)",
      solved,
    )
  }

  @Test
  fun level19_hasNoOverlapsAndIsFullySolvable() {
    val def = LevelRepository.getLevel(19)
    assertEquals(60, def.vehicles.size)
    assertEquals(0, def.vehicles.count { it.isRotate })
    assertEquals(0, def.vehicles.count { it.isMystery })
    assertTrue(def.tunnels.isEmpty())

    val entities =
      def.vehicles.mapIndexed { idx, spec ->
        VehicleEntity(
          id = idx + 1,
          color = spec.color,
          direction = spec.direction,
          capacity = spec.capacity,
          x = spec.x,
          y = spec.y,
          customAngleDeg = spec.customAngleDeg,
          isMystery = spec.isMystery,
          isRotate = spec.isRotate,
          lengthOverrideCells = spec.lengthOverrideCells,
          widthOverrideCells = spec.widthOverrideCells,
        )
      }

    val overlaps19 = mutableListOf<String>()
    for (i in entities.indices) {
      val a = entities[i]
      val visA =
        CollisionEngine.boxFor(
          cx = a.x,
          cy = a.y,
          lengthInCells = a.lengthInCells,
          widthInCells = a.widthInCells,
          angleDeg = a.effectiveAngleDeg,
          shrinkMargin = 0.02f,
          shrinkWidthMargin = 0.03f,
        )
      for (j in i + 1 until entities.size) {
        val b = entities[j]
        val visB =
          CollisionEngine.boxFor(
            cx = b.x,
            cy = b.y,
            lengthInCells = b.lengthInCells,
            widthInCells = b.widthInCells,
            angleDeg = b.effectiveAngleDeg,
            shrinkMargin = 0.02f,
            shrinkWidthMargin = 0.03f,
          )
        if (CollisionEngine.overlaps(visA, visB)) {
          overlaps19.add("#${a.id}(${a.color},a=${a.effectiveAngleDeg},x=${a.x},y=${a.y}) vs #${b.id}(${b.color},a=${b.effectiveAngleDeg},x=${b.x},y=${b.y})")
        }
      }
    }
    assertTrue("Level 19 overlaps (${overlaps19.size}):\n${overlaps19.joinToString("\n")}", overlaps19.isEmpty())

    val totalSeats = def.vehicles.sumOf { it.capacity }
    assertEquals(totalSeats, def.passengerSequence.size)
    val expectedByColor =
      def.vehicles
        .groupBy({ it.color }, { it.capacity })
        .mapValues { (_, caps) -> caps.sum() }
    val actualByColor = def.passengerSequence.groupingBy { it }.eachCount()
    assertEquals(expectedByColor, actualByColor)

    val stuckDiag = StringBuilder()
    val solved = canSolveWithRotateDfs(entities, def.gridCols, def.gridRows, stuckDiag)
    assertTrue(
      "Level 19 must be fully solvable ($stuckDiag)",
      solved,
    )
  }

  @Test
  fun level20_hasNoOverlapsAndIsFullySolvableWithRotateMysteryAndTunnel() {
    val def = LevelRepository.getLevel(20)
    assertEquals(70, def.vehicles.size)
    assertEquals(14, def.vehicles.count { it.isMystery })
    assertEquals(1, def.vehicles.count { it.isMystery && it.isRotate })
    assertEquals(1, def.tunnels.size)
    assertEquals(4, def.tunnels.first().queue.size)

    val entities =
      def.vehicles.mapIndexed { idx, spec ->
        VehicleEntity(
          id = idx + 1,
          color = spec.color,
          direction = spec.direction,
          capacity = spec.capacity,
          x = spec.x,
          y = spec.y,
          customAngleDeg = spec.customAngleDeg,
          isMystery = spec.isMystery,
          isRotate = spec.isRotate,
          lengthOverrideCells = spec.lengthOverrideCells,
          widthOverrideCells = spec.widthOverrideCells,
        )
      }

    val overlaps20 = mutableListOf<String>()
    for (i in entities.indices) {
      val a = entities[i]
      val visA =
        CollisionEngine.boxFor(
          cx = a.x,
          cy = a.y,
          lengthInCells = a.lengthInCells,
          widthInCells = a.widthInCells,
          angleDeg = a.effectiveAngleDeg,
          shrinkMargin = 0.02f,
          shrinkWidthMargin = 0.03f,
        )
      for (j in i + 1 until entities.size) {
        val b = entities[j]
        val visB =
          CollisionEngine.boxFor(
            cx = b.x,
            cy = b.y,
            lengthInCells = b.lengthInCells,
            widthInCells = b.widthInCells,
            angleDeg = b.effectiveAngleDeg,
            shrinkMargin = 0.02f,
            shrinkWidthMargin = 0.03f,
          )
        if (CollisionEngine.overlaps(visA, visB)) {
          overlaps20.add("#${a.id}(${a.color},a=${a.effectiveAngleDeg},x=${a.x},y=${a.y}) vs #${b.id}(${b.color},a=${b.effectiveAngleDeg},x=${b.x},y=${b.y})")
        }
      }
    }
    assertTrue("Level 20 overlaps (${overlaps20.size}):\n${overlaps20.joinToString("\n")}", overlaps20.isEmpty())

    val tunnelStates =
      def.tunnels.mapIndexed { idx, t ->
        com.example.game.TunnelState(
          id = 1000 + idx,
          side = t.side,
          row = t.row,
          queue = t.queue,
          portalX = t.portalX,
          portalY = t.portalY,
          spawnX = t.spawnX,
          spawnY = t.spawnY,
          spawnDirection = t.spawnDirection,
        )
      }

    // Verify all 12 mystery buses start blocked
    for (m in entities.filter { it.isMystery }) {
      val path = CollisionEngine.checkPath(m, entities, def.gridCols, def.gridRows, tunnelStates)
      assertFalse(
        "Level 20 mystery bus #${m.id}(${m.color},x=${m.x},y=${m.y},a=${m.effectiveAngleDeg}) should start blocked!",
        path.isClear,
      )
    }

    // Verify exact passenger parity across 70 visible + 4 tunnel-queued buses
    val totalSeats = def.vehicles.sumOf { it.capacity } + def.tunnels.sumOf { t -> t.queue.sumOf { it.capacity } }
    assertEquals(totalSeats, def.passengerSequence.size)
    val expectedByColor =
      (def.vehicles.map { it.color to it.capacity } +
        def.tunnels.flatMap { t -> t.queue.map { it.color to it.capacity } })
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, caps) -> caps.sum() }
    val actualByColor = def.passengerSequence.groupingBy { it }.eachCount()
    assertEquals(expectedByColor, actualByColor)

    val stuckDiag = StringBuilder()
    val solved = canSolveWithRotateAndTunnelsDfs(entities, tunnelStates, def.gridCols, def.gridRows, stuckDiag)
    assertTrue(
      "Level 20 must be fully solvable with rotate + mystery + tunnel mechanics ($stuckDiag)",
      solved,
    )
  }

  @Test
  fun level21_hasNoOverlapsAndIsFullySolvable() {
    val def = LevelRepository.getLevel(21)
    assertEquals(69, def.vehicles.size)
    assertEquals(0, def.vehicles.count { it.isRotate })
    assertEquals(0, def.vehicles.count { it.isMystery })
    assertTrue(def.tunnels.isEmpty())

    val entities =
      def.vehicles.mapIndexed { idx, spec ->
        VehicleEntity(
          id = idx + 1,
          color = spec.color,
          direction = spec.direction,
          capacity = spec.capacity,
          x = spec.x,
          y = spec.y,
          customAngleDeg = spec.customAngleDeg,
          isMystery = spec.isMystery,
          isRotate = spec.isRotate,
          lengthOverrideCells = spec.lengthOverrideCells,
          widthOverrideCells = spec.widthOverrideCells,
        )
      }

    val overlaps21 = mutableListOf<String>()
    for (i in entities.indices) {
      val a = entities[i]
      val visA =
        CollisionEngine.boxFor(
          cx = a.x,
          cy = a.y,
          lengthInCells = a.lengthInCells,
          widthInCells = a.widthInCells,
          angleDeg = a.effectiveAngleDeg,
          shrinkMargin = 0.02f,
          shrinkWidthMargin = 0.03f,
        )
      for (j in i + 1 until entities.size) {
        val b = entities[j]
        val visB =
          CollisionEngine.boxFor(
            cx = b.x,
            cy = b.y,
            lengthInCells = b.lengthInCells,
            widthInCells = b.widthInCells,
            angleDeg = b.effectiveAngleDeg,
            shrinkMargin = 0.02f,
            shrinkWidthMargin = 0.03f,
          )
        if (CollisionEngine.overlaps(visA, visB)) {
          overlaps21.add("#${a.id}(${a.color},a=${a.effectiveAngleDeg},x=${a.x},y=${a.y}) vs #${b.id}(${b.color},a=${b.effectiveAngleDeg},x=${b.x},y=${b.y})")
        }
      }
    }
    assertTrue("Level 21 overlaps (${overlaps21.size}):\n${overlaps21.joinToString("\n")}", overlaps21.isEmpty())

    val totalSeats = def.vehicles.sumOf { it.capacity }
    assertEquals(totalSeats, def.passengerSequence.size)
    val expectedByColor =
      def.vehicles
        .groupBy({ it.color }, { it.capacity })
        .mapValues { (_, caps) -> caps.sum() }
    val actualByColor = def.passengerSequence.groupingBy { it }.eachCount()
    assertEquals(expectedByColor, actualByColor)

    val stuckDiag = StringBuilder()
    val solved = canSolveWithRotateDfs(entities, def.gridCols, def.gridRows, stuckDiag)
    assertTrue(
      "Level 21 must be fully solvable ($stuckDiag)",
      solved,
    )
  }

  @Test
  fun level22_hasNoOverlapsAndIsFullySolvable() {
    val def = LevelRepository.getLevel(22)
    assertEquals(34, def.vehicles.size)
    val belt = def.busBelt
    assertNotNull("Level 22 must define busBelt", belt)
    assertEquals(7, belt!!.buses.size)
    assertEquals(0, def.vehicles.count { it.isRotate })
    assertEquals(0, def.vehicles.count { it.isMystery })
    assertTrue(def.tunnels.isEmpty())

    val entities =
      def.vehicles.mapIndexed { idx, spec ->
        VehicleEntity(
          id = idx + 1,
          color = spec.color,
          direction = spec.direction,
          capacity = spec.capacity,
          x = spec.x,
          y = spec.y,
          customAngleDeg = spec.customAngleDeg,
          isMystery = spec.isMystery,
          isRotate = spec.isRotate,
          lengthOverrideCells = spec.lengthOverrideCells,
          widthOverrideCells = spec.widthOverrideCells,
        )
      }

    val overlaps22 = mutableListOf<String>()
    for (i in entities.indices) {
      val a = entities[i]
      val visA =
        CollisionEngine.boxFor(
          cx = a.x,
          cy = a.y,
          lengthInCells = a.lengthInCells,
          widthInCells = a.widthInCells,
          angleDeg = a.effectiveAngleDeg,
          shrinkMargin = 0.02f,
          shrinkWidthMargin = 0.03f,
        )
      for (j in i + 1 until entities.size) {
        val b = entities[j]
        val visB =
          CollisionEngine.boxFor(
            cx = b.x,
            cy = b.y,
            lengthInCells = b.lengthInCells,
            widthInCells = b.widthInCells,
            angleDeg = b.effectiveAngleDeg,
            shrinkMargin = 0.02f,
            shrinkWidthMargin = 0.03f,
          )
        if (CollisionEngine.overlaps(visA, visB)) {
          overlaps22.add("#${a.id}(${a.color},a=${a.effectiveAngleDeg},x=${a.x},y=${a.y}) vs #${b.id}(${b.color},a=${b.effectiveAngleDeg},x=${b.x},y=${b.y})")
        }
      }
    }
    assertTrue("Level 22 upper-lot overlaps (${overlaps22.size}):\n${overlaps22.joinToString("\n")}", overlaps22.isEmpty())

    // Check belt bus spacing around cyclic wrap loop has zero overlap
    val beltEntities =
      belt.buses.mapIndexed { idx, spec ->
        val loopPos = (0.50f + idx * belt.slotPitchCells) % belt.loopLenCells
        VehicleEntity(
          id = 100 + idx,
          color = spec.color,
          direction = spec.direction,
          capacity = spec.capacity,
          x = belt.trackLeftX - 0.56f + loopPos,
          y = belt.y,
          lengthOverrideCells = spec.lengthOverrideCells,
          widthOverrideCells = spec.widthOverrideCells,
          isOnBelt = true,
          beltLoopPos = loopPos,
        )
      }
    for (i in beltEntities.indices) {
      val a = beltEntities[i]
      for (j in i + 1 until beltEntities.size) {
        val b = beltEntities[j]
        val dxRaw = kotlin.math.abs(a.beltLoopPos - b.beltLoopPos)
        val cyclicDx = minOf(dxRaw, belt.loopLenCells - dxRaw)
        assertTrue(
          "Level 22 belt bus #${a.id} and #${b.id} wrap spacing too tight: cyclicDx=$cyclicDx",
          cyclicDx >= 0.80f,
        )
      }
    }

    // Verify exact passenger parity across 34 upper-lot + 7 belt buses
    val totalSeats = def.vehicles.sumOf { it.capacity } + belt.buses.sumOf { it.capacity }
    assertEquals(totalSeats, def.passengerSequence.size)
    val expectedByColor =
      (def.vehicles.map { it.color to it.capacity } + belt.buses.map { it.color to it.capacity })
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, caps) -> caps.sum() }
    val actualByColor = def.passengerSequence.groupingBy { it }.eachCount()
    assertEquals(expectedByColor, actualByColor)

    val stuckDiag = StringBuilder()
    val solved = canSolveWithRotateDfs(entities, def.gridCols, def.gridRows, stuckDiag)
    assertTrue(
      "Level 22 upper lot must be fully solvable ($stuckDiag)",
      solved,
    )
  }

  @Test
  fun level23_hasNoOverlapsAndIsFullySolvable() {
    val def = LevelRepository.getLevel(23)
    assertEquals(43, def.vehicles.size)
    val belt = def.busBelt
    assertNotNull("Level 23 must define busBelt", belt)
    assertEquals(8, belt!!.buses.size)
    assertTrue(def.tunnels.isEmpty())
    assertTrue(def.vehicles.any { it.capacity == 40 })
    assertTrue(belt.buses.any { it.capacity == 40 })
    for (v in def.vehicles) {
      val len = v.lengthOverrideCells ?: 0f
      when (v.capacity) {
        16 -> assertTrue("L23 small bus must have <1.40f len (got $len)", len < 1.40f)
        24 -> assertTrue("L23 med bus must have 1.40..1.64f len (got $len)", len in 1.40f..1.64f)
        40 -> assertTrue("L23 big bus must have >=1.65f len (got $len)", len >= 1.65f)
      }
    }

    val entities =
      def.vehicles.mapIndexed { idx, spec ->
        VehicleEntity(
          id = idx + 1,
          color = spec.color,
          direction = spec.direction,
          capacity = spec.capacity,
          x = spec.x,
          y = spec.y,
          customAngleDeg = spec.customAngleDeg,
          isMystery = spec.isMystery,
          isRotate = spec.isRotate,
          lengthOverrideCells = spec.lengthOverrideCells,
          widthOverrideCells = spec.widthOverrideCells,
        )
      }

    val overlaps23 = mutableListOf<String>()
    for (i in entities.indices) {
      val a = entities[i]
      val visA =
        CollisionEngine.boxFor(
          cx = a.x,
          cy = a.y,
          lengthInCells = a.lengthInCells,
          widthInCells = a.widthInCells,
          angleDeg = a.effectiveAngleDeg,
          shrinkMargin = 0.02f,
          shrinkWidthMargin = 0.03f,
        )
      for (j in i + 1 until entities.size) {
        val b = entities[j]
        val visB =
          CollisionEngine.boxFor(
            cx = b.x,
            cy = b.y,
            lengthInCells = b.lengthInCells,
            widthInCells = b.widthInCells,
            angleDeg = b.effectiveAngleDeg,
            shrinkMargin = 0.02f,
            shrinkWidthMargin = 0.03f,
          )
        if (CollisionEngine.overlaps(visA, visB)) {
          overlaps23.add("#${a.id}(${a.color},a=${a.effectiveAngleDeg},x=${a.x},y=${a.y}) vs #${b.id}(${b.color},a=${b.effectiveAngleDeg},x=${b.x},y=${b.y})")
        }
      }
    }
    assertTrue("Level 23 upper-lot overlaps (${overlaps23.size}):\n${overlaps23.joinToString("\n")}", overlaps23.isEmpty())

    val totalSeats = def.vehicles.sumOf { it.capacity } + belt.buses.sumOf { it.capacity }
    assertEquals(totalSeats, def.passengerSequence.size)
    val expectedByColor =
      (def.vehicles.map { it.color to it.capacity } + belt.buses.map { it.color to it.capacity })
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, caps) -> caps.sum() }
    val actualByColor = def.passengerSequence.groupingBy { it }.eachCount()
    assertEquals(expectedByColor, actualByColor)

    val stuckDiag = StringBuilder()
    val solved = canSolveWithRotateDfs(entities, def.gridCols, def.gridRows, stuckDiag)
    assertTrue("Level 23 upper lot must be fully solvable ($stuckDiag)", solved)
  }

  @Test
  fun level24_hasNoOverlapsAndIsFullySolvable() {
    val def = LevelRepository.getLevel(24)
    assertEquals(45, def.vehicles.size)
    val belt = def.busBelt
    assertNotNull("Level 24 must define busBelt", belt)
    assertEquals(8, belt!!.buses.size)
    assertTrue(def.tunnels.isEmpty())
    assertTrue(def.vehicles.any { it.capacity == 40 })
    assertTrue(belt.buses.any { it.capacity == 40 })
    for (v in def.vehicles) {
      val len = v.lengthOverrideCells ?: 0f
      when (v.capacity) {
        16 -> assertTrue("L24 small bus must have <1.40f len (got $len)", len < 1.40f)
        24 -> assertTrue("L24 med bus must have 1.40..1.64f len (got $len)", len in 1.40f..1.64f)
        40 -> assertTrue("L24 big bus must have >=1.65f len (got $len)", len >= 1.65f)
      }
    }

    val entities =
      def.vehicles.mapIndexed { idx, spec ->
        VehicleEntity(
          id = idx + 1,
          color = spec.color,
          direction = spec.direction,
          capacity = spec.capacity,
          x = spec.x,
          y = spec.y,
          customAngleDeg = spec.customAngleDeg,
          isMystery = spec.isMystery,
          isRotate = spec.isRotate,
          lengthOverrideCells = spec.lengthOverrideCells,
          widthOverrideCells = spec.widthOverrideCells,
        )
      }

    val overlaps24 = mutableListOf<String>()
    for (i in entities.indices) {
      val a = entities[i]
      val visA =
        CollisionEngine.boxFor(
          cx = a.x,
          cy = a.y,
          lengthInCells = a.lengthInCells,
          widthInCells = a.widthInCells,
          angleDeg = a.effectiveAngleDeg,
          shrinkMargin = 0.02f,
          shrinkWidthMargin = 0.03f,
        )
      for (j in i + 1 until entities.size) {
        val b = entities[j]
        val visB =
          CollisionEngine.boxFor(
            cx = b.x,
            cy = b.y,
            lengthInCells = b.lengthInCells,
            widthInCells = b.widthInCells,
            angleDeg = b.effectiveAngleDeg,
            shrinkMargin = 0.02f,
            shrinkWidthMargin = 0.03f,
          )
        if (CollisionEngine.overlaps(visA, visB)) {
          overlaps24.add("#${a.id}(${a.color},a=${a.effectiveAngleDeg},x=${a.x},y=${a.y}) vs #${b.id}(${b.color},a=${b.effectiveAngleDeg},x=${b.x},y=${b.y})")
        }
      }
    }
    assertTrue("Level 24 upper-lot overlaps (${overlaps24.size}):\n${overlaps24.joinToString("\n")}", overlaps24.isEmpty())

    val totalSeats = def.vehicles.sumOf { it.capacity } + belt.buses.sumOf { it.capacity }
    assertEquals(totalSeats, def.passengerSequence.size)
    val expectedByColor =
      (def.vehicles.map { it.color to it.capacity } + belt.buses.map { it.color to it.capacity })
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, caps) -> caps.sum() }
    val actualByColor = def.passengerSequence.groupingBy { it }.eachCount()
    assertEquals(expectedByColor, actualByColor)

    val stuckDiag = StringBuilder()
    val solved = canSolveWithRotateDfs(entities, def.gridCols, def.gridRows, stuckDiag)
    assertTrue("Level 24 upper lot must be fully solvable ($stuckDiag)", solved)
  }

  @Test
  fun level25_hasNoOverlapsAndIsFullySolvableWithTunnels() {
    val def = LevelRepository.getLevel(25)
    assertEquals(43, def.vehicles.size)
    assertEquals(2, def.tunnels.size)
    assertNull(def.busBelt)
    assertEquals(10, def.vehicles.count { it.capacity == 40 })
    for (v in def.vehicles) {
      val len = v.lengthOverrideCells ?: 0f
      when (v.capacity) {
        16 -> assertTrue("L25 small bus must have <1.40f len (got $len)", len < 1.40f)
        24 -> assertTrue("L25 med bus must have 1.40..1.64f len (got $len)", len in 1.40f..1.64f)
        40 -> assertTrue("L25 big bus must have >=1.65f len (got $len)", len >= 1.65f)
      }
    }

    val entities =
      def.vehicles.mapIndexed { idx, spec ->
        VehicleEntity(
          id = idx + 1,
          color = spec.color,
          direction = spec.direction,
          capacity = spec.capacity,
          x = spec.x,
          y = spec.y,
          customAngleDeg = spec.customAngleDeg,
          isMystery = spec.isMystery,
          isRotate = spec.isRotate,
          lengthOverrideCells = spec.lengthOverrideCells,
          widthOverrideCells = spec.widthOverrideCells,
        )
      }

    val overlaps25 = mutableListOf<String>()
    for (i in entities.indices) {
      val a = entities[i]
      val visA =
        CollisionEngine.boxFor(
          cx = a.x,
          cy = a.y,
          lengthInCells = a.lengthInCells,
          widthInCells = a.widthInCells,
          angleDeg = a.effectiveAngleDeg,
          shrinkMargin = 0.02f,
          shrinkWidthMargin = 0.03f,
        )
      for (j in i + 1 until entities.size) {
        val b = entities[j]
        val visB =
          CollisionEngine.boxFor(
            cx = b.x,
            cy = b.y,
            lengthInCells = b.lengthInCells,
            widthInCells = b.widthInCells,
            angleDeg = b.effectiveAngleDeg,
            shrinkMargin = 0.02f,
            shrinkWidthMargin = 0.03f,
          )
        if (CollisionEngine.overlaps(visA, visB)) {
          overlaps25.add("#${a.id}(${a.color},a=${a.effectiveAngleDeg},x=${a.x},y=${a.y}) vs #${b.id}(${b.color},a=${b.effectiveAngleDeg},x=${b.x},y=${b.y})")
        }
      }
    }
    assertTrue("Level 25 overlaps (${overlaps25.size}):\n${overlaps25.joinToString("\n")}", overlaps25.isEmpty())

    val tunnelStates =
      def.tunnels.mapIndexed { idx, t ->
        com.example.game.TunnelState(
          id = 1000 + idx,
          side = t.side,
          row = t.row,
          queue = t.queue,
          portalX = t.portalX,
          portalY = t.portalY,
          spawnX = t.spawnX,
          spawnY = t.spawnY,
          spawnDirection = t.spawnDirection,
          spawnAngleDeg = t.spawnAngleDeg,
        )
      }

    // Verify no lot vehicle overlaps either tunnel portal footprint
    for (t in tunnelStates) {
      val tBox =
        CollisionEngine.boxFor(
          cx = t.portalX!!,
          cy = t.portalY!!,
          lengthInCells = 1.10f,
          widthInCells = 1.24f,
          angleDeg = t.effectiveSpawnAngleDeg,
        )
      for (v in entities) {
        assertFalse(
          "Level 25 overlap between tunnel #${t.id} and #${v.id}(${v.color},x=${v.x},y=${v.y})",
          CollisionEngine.overlaps(tBox, CollisionEngine.boxForVehicle(v)),
        )
      }
    }

    val totalSeats = def.vehicles.sumOf { it.capacity } + def.tunnels.sumOf { it.queue.sumOf { q -> q.capacity } }
    assertEquals(totalSeats, def.passengerSequence.size)
    val expectedByColor =
      (def.vehicles.map { it.color to it.capacity } + def.tunnels.flatMap { t -> t.queue.map { it.color to it.capacity } })
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, caps) -> caps.sum() }
    val actualByColor = def.passengerSequence.groupingBy { it }.eachCount()
    assertEquals(expectedByColor, actualByColor)

    val stuckDiag = StringBuilder()
    val solved = canSolveWithRotateAndTunnelsDfs(entities, tunnelStates, def.gridCols, def.gridRows, stuckDiag)
    assertTrue("Level 25 must be fully solvable ($stuckDiag)", solved)
  }

  @Test
  fun level25_exitPathsClearAllNonBlockingBusesWithoutJump() {
    val def = LevelRepository.getLevel(25)
    val entities =
      def.vehicles.mapIndexed { idx, spec ->
        VehicleEntity(
          id = idx + 1,
          color = spec.color,
          direction = spec.direction,
          capacity = spec.capacity,
          x = spec.x,
          y = spec.y,
          startX = spec.x,
          startY = spec.y,
          customAngleDeg = spec.customAngleDeg,
          isMystery = spec.isMystery,
          isRotate = spec.isRotate,
          lengthOverrideCells = spec.lengthOverrideCells,
          widthOverrideCells = spec.widthOverrideCells,
        )
      }

    val screens = listOf(411f to 915f, 360f to 800f)
    for ((w, h) in screens) {
      val lotTop = h * 0.448f
      val lotH = h * 0.465f
      val expectedCellPx = kotlin.math.min((w * 0.94f) / 12f, (lotH * 0.92f) / 12f).coerceIn(14f, 44f)
      val expectedCx = w * 0.500f
      val expectedCy = lotTop + lotH * 0.515f

      for (mover in entities) {
        val path =
          com.example.game.buildBusExitPath(
            canvasW = w,
            canvasH = h,
            density = 1f,
            gridCols = def.gridCols,
            gridRows = def.gridRows,
            isOrthographicLot = def.isOrthographicLot,
            vehicle = mover,
            useWinterSlotLayout = true,
            isExpandedWinterLot = true,
          )
        val expectedStartX = expectedCx + (mover.x - 6f) * expectedCellPx
        val expectedStartY = expectedCy + (mover.y - 6f) * expectedCellPx
        val jump = kotlin.math.hypot(path.points.first().x - expectedStartX, path.points.first().y - expectedStartY)
        assertTrue("Level 25 bus #${mover.id} start point jumped by $jump dp on ${w}x${h}", jump < 0.5f)
        assertEquals(expectedCellPx, path.cellPx, 0.01f)

        val nonBlockers =
          entities.filter { other ->
            other.id != mover.id && CollisionEngine.checkPath(mover, listOf(other), def.gridCols, def.gridRows).isClear
          }

        var d = 4f
        while (d <= path.totalLenPx) {
          val sample = path.sampleAtDist(d)
          val gx = 6f + (sample.pos.x - expectedCx) / expectedCellPx
          val gy = 6f + (sample.pos.y - expectedCy) / expectedCellPx
          val moverBox =
            CollisionEngine.boxFor(
              cx = gx,
              cy = gy,
              lengthInCells = mover.lengthInCells,
              widthInCells = mover.widthInCells,
              angleDeg = sample.angleDeg,
              shrinkMargin = 0.03f,
              shrinkWidthMargin = 0.03f,
            )
          for (other in nonBlockers) {
            val otherBox =
              CollisionEngine.boxFor(
                cx = other.x,
                cy = other.y,
                lengthInCells = other.lengthInCells,
                widthInCells = other.widthInCells,
                angleDeg = other.effectiveAngleDeg,
                shrinkMargin = 0.03f,
                shrinkWidthMargin = 0.03f,
              )
            assertFalse(
              "Level 25 (${w}x${h}) bus #${mover.id}(${mover.color},a=${mover.effectiveAngleDeg}) exit curve overlapped non-blocker #${other.id}(${other.color},a=${other.effectiveAngleDeg}) at dist=$d (${sample.pos.x},${sample.pos.y})",
              CollisionEngine.overlaps(moverBox, otherBox),
            )
          }
          d += 4f
        }
      }
    }
  }

  private fun canSolveWithRotateAndTunnelsDfs(
    initial: List<VehicleEntity>,
    tunnels: List<com.example.game.TunnelState>,
    cols: Int,
    rows: Int,
    diagOut: StringBuilder = StringBuilder(),
  ): Boolean {
    val failedStates = HashSet<String>()
    var bestRem = initial.size + tunnels.sumOf { it.queue.size } + 1
    var bestActive = emptyList<VehicleEntity>()
    var bestTunnelRem = 0

    fun spawnFromTunnels(
      active: MutableList<VehicleEntity>,
      tunnelStates: MutableList<com.example.game.TunnelState>,
      nextIdRef: IntArray,
    ) {
      var spawned: Boolean
      do {
        spawned = false
        for (tIdx in tunnelStates.indices) {
          val t = tunnelStates[tIdx]
          if (t.queue.isEmpty()) continue
          val spec = t.queue.first()
          val sx = t.spawnX ?: 0f
          val sy = t.spawnY ?: 0f
          val cand =
            VehicleEntity(
              id = nextIdRef[0],
              color = spec.color,
              direction = spec.direction,
              capacity = spec.capacity,
              x = sx,
              y = sy,
              customAngleDeg = spec.customAngleDeg ?: t.spawnAngleDeg ?: spec.direction.angleDeg,
              lengthOverrideCells = spec.lengthOverrideCells,
              widthOverrideCells = spec.widthOverrideCells,
            )
          val cb = CollisionEngine.boxForVehicle(cand)
          if (active.none { CollisionEngine.overlaps(cb, CollisionEngine.boxForVehicle(it)) }) {
            nextIdRef[0]++
            active.add(cand)
            tunnelStates[tIdx] = t.copy(queue = t.queue.drop(1))
            spawned = true
          }
        }
      } while (spawned)
    }

    fun dfs(
      activeIn: List<VehicleEntity>,
      tunnelsIn: List<com.example.game.TunnelState>,
      phase: Boolean,
      nextId: Int,
    ): Boolean {
      val active = activeIn.toMutableList()
      val tStates = tunnelsIn.toMutableList()
      val idRef = intArrayOf(nextId)
      spawnFromTunnels(active, tStates, idRef)

      val remTotal = active.size + tStates.sumOf { it.queue.size }
      if (remTotal == 0) return true
      if (remTotal < bestRem) {
        bestRem = remTotal
        bestActive = active.toList()
        bestTunnelRem = tStates.sumOf { it.queue.size }
      }

      val key =
        active.map { it.id }.sorted().joinToString(",") + "|" +
          tStates.joinToString(",") { it.queue.size.toString() } + "|" + phase
      if (failedStates.contains(key) || failedStates.size > 15000) return false

      val clearCandidates =
        active.filter { CollisionEngine.checkPath(it, active, cols, rows, tStates).isClear }
          .sortedBy { if (it.isRotate) 0 else 1 }

      for (v in clearCandidates) {
        val nextActive =
          active.filter { it.id != v.id }.map { other ->
            if (!v.isRotate && other.isRotate) {
              other.copy(
                direction = other.direction.opposite(),
                customAngleDeg = other.customAngleDeg?.let { ((it + 180f) % 360f + 360f) % 360f },
              )
            } else {
              other
            }
          }
        val nextPhase = if (!v.isRotate) !phase else phase
        if (dfs(nextActive, tStates, nextPhase, idRef[0])) return true
      }

      failedStates.add(key)
      return false
    }

    if (dfs(initial, tunnels, false, 500)) return true
    diagOut.append("failed=${failedStates.size}, bestRem=$bestRem (tunnel=$bestTunnelRem): ")
    diagOut.append(
      bestActive.joinToString {
        val res = CollisionEngine.checkPath(it, bestActive, cols, rows, tunnels)
        "#${it.id}(${it.color},a=${it.effectiveAngleDeg},rot=${it.isRotate},m=${it.isMystery},x=${"%.2f".format(it.x)},y=${"%.2f".format(it.y)},blk=${res.blockerId})"
      }
    )
    return false
  }

  private fun canSolveWithRotateDfs(
    initial: List<VehicleEntity>,
    cols: Int,
    rows: Int,
    diagOut: StringBuilder = StringBuilder(),
  ): Boolean {
    val n = initial.size
    val flipped =
      initial.map { v ->
        v.copy(
          direction = v.direction.opposite(),
          customAngleDeg = v.customAngleDeg?.let { ((it + 180f) % 360f + 360f) % 360f },
        )
      }
    val failedStates = HashSet<String>()
    var bestRem = n + 1
    var bestActive = emptyList<VehicleEntity>()

    fun dfs(depth: Int, maskLo: Long, maskHi: Long, phase: Boolean): Boolean {
      if (depth == n) return true
      val key = "$maskLo:$maskHi:$phase"
      if (failedStates.contains(key) || failedStates.size > 12000) return false

      val active = ArrayList<VehicleEntity>(n - depth)
      val origIndices = IntArray(n - depth)
      var count = 0
      for (i in 0 until n) {
        val present = if (i < 60) (maskLo and (1L shl i)) != 0L else (maskHi and (1L shl (i - 60))) != 0L
        if (present) {
          active.add(if (phase && initial[i].isRotate) flipped[i] else initial[i])
          origIndices[count++] = i
        }
      }

      if (active.size < bestRem) {
        bestRem = active.size
        bestActive = active.toList()
      }

      val clearIndices = ArrayList<Int>()
      for (aIdx in 0 until count) {
        if (CollisionEngine.checkPath(active[aIdx], active, cols, rows).isClear) {
          clearIndices.add(aIdx)
        }
      }
      clearIndices.sortBy { aIdx -> if (active[aIdx].isRotate) 0 else 1 }

      for (aIdx in clearIndices) {
        val orig = origIndices[aIdx]
        val v = active[aIdx]
        val nextLo = if (orig < 60) maskLo and (1L shl orig).inv() else maskLo
        val nextHi = if (orig >= 60) maskHi and (1L shl (orig - 60)).inv() else maskHi
        val nextPhase = if (!v.isRotate) !phase else phase
        if (dfs(depth + 1, nextLo, nextHi, nextPhase)) return true
      }

      failedStates.add(key)
      return false
    }

    var initLo = 0L
    var initHi = 0L
    for (i in 0 until n) {
      if (i < 60) initLo = initLo or (1L shl i) else initHi = initHi or (1L shl (i - 60))
    }
    if (dfs(0, initLo, initHi, false)) return true
    diagOut.append("failed=${failedStates.size}, bestRem=$bestRem: ")
    diagOut.append(
      bestActive.joinToString {
        val res = CollisionEngine.checkPath(it, bestActive, cols, rows)
        "#${it.id}(${it.color},a=${it.effectiveAngleDeg},rot=${it.isRotate},x=${"%.2f".format(it.x)},y=${"%.2f".format(it.y)},blk=${res.blockerId})"
      }
    )
    return false
  }
}
