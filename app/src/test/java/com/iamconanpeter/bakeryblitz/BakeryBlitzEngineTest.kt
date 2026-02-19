package com.iamconanpeter.bakeryblitz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BakeryBlitzEngineTest {

    @Test
    fun `queue generation is deterministic and bounded`() {
        val first = BakeryBlitzEngine.generateOrderQueue(durationSeconds = 90, seed = 42L)
        val second = BakeryBlitzEngine.generateOrderQueue(durationSeconds = 90, seed = 42L)
        val different = BakeryBlitzEngine.generateOrderQueue(durationSeconds = 90, seed = 84L)

        assertEquals(first, second)
        assertNotEquals(first, different)
        assertTrue(first.all { it.spawnSecond in 1 until 90 })
        assertTrue(first.all { it.patienceSeconds >= 3 })
        assertTrue(first.zipWithNext().all { (a, b) -> a.spawnSecond <= b.spawnSecond })
    }

    @Test
    fun `prep then serve is required for fulfillment`() {
        val queue = listOf(
            BakeryBlitzEngine.OrderTicket(
                ticketId = "t1",
                item = BakeryBlitzEngine.BakeryItem.CROISSANT,
                spawnSecond = 1,
                patienceSeconds = 10
            )
        )
        val engine = singleMenuEngine(queue = queue, durationSeconds = 20)

        assertEquals(BakeryBlitzEngine.StationResult.INVALID_NO_ORDER, engine.tapPrepStation())
        assertEquals(BakeryBlitzEngine.TickResult.TICKED, engine.tick())
        assertEquals(BakeryBlitzEngine.StationResult.INVALID_NOT_PREPPED, engine.tapServeStation())
        assertEquals(BakeryBlitzEngine.StationResult.PREPPED, engine.tapPrepStation())
        assertEquals(BakeryBlitzEngine.StationResult.SERVED, engine.tapServeStation())

        val snapshot = engine.snapshot()
        assertEquals(1, snapshot.servedOrders)
        assertEquals(1, snapshot.combo)
        assertTrue(snapshot.score > 0)
    }

    @Test
    fun `serving streak increases combo and score`() {
        val queue = listOf(
            BakeryBlitzEngine.OrderTicket("t1", BakeryBlitzEngine.BakeryItem.MUFFIN, 1, 10),
            BakeryBlitzEngine.OrderTicket("t2", BakeryBlitzEngine.BakeryItem.DONUT, 2, 10)
        )
        val engine = singleMenuEngine(queue = queue, durationSeconds = 20)

        engine.tick()
        engine.tapPrepStation()
        engine.tapServeStation()
        val firstServeScore = engine.snapshot().score

        engine.tick()
        engine.tapPrepStation()
        engine.tapServeStation()
        val secondServe = engine.snapshot()

        assertEquals(2, secondServe.combo)
        assertTrue(secondServe.score > firstServeScore)
        assertEquals(2, secondServe.servedOrders)
    }

    @Test
    fun `save tray recovers one burn then next burn fails`() {
        val queue = listOf(
            BakeryBlitzEngine.OrderTicket("t1", BakeryBlitzEngine.BakeryItem.BAGEL, 1, 3),
            BakeryBlitzEngine.OrderTicket("t2", BakeryBlitzEngine.BakeryItem.CROISSANT, 2, 3)
        )
        val engine = singleMenuEngine(queue = queue, durationSeconds = 20)

        assertEquals(BakeryBlitzEngine.TickResult.TICKED, engine.tick())
        assertEquals(BakeryBlitzEngine.TickResult.TICKED, engine.tick())
        assertEquals(BakeryBlitzEngine.TickResult.TICKED, engine.tick())
        assertEquals(BakeryBlitzEngine.TickResult.BURN_SAVED, engine.tick())

        val saved = engine.snapshot()
        assertFalse(saved.saveTrayAvailable)
        assertTrue(saved.saveTrayUsed)
        assertEquals(1, saved.burnedOrders)
        assertFalse(saved.failed)

        assertEquals(BakeryBlitzEngine.TickResult.FAILED, engine.tick())
        assertTrue(engine.snapshot().failed)
    }

    @Test
    fun `burn failure locks station actions`() {
        val queue = listOf(
            BakeryBlitzEngine.OrderTicket("t1", BakeryBlitzEngine.BakeryItem.MUFFIN, 1, 3),
            BakeryBlitzEngine.OrderTicket("t2", BakeryBlitzEngine.BakeryItem.DONUT, 2, 3)
        )
        val engine = singleMenuEngine(queue = queue, durationSeconds = 20)

        engine.tick()
        engine.tick()
        engine.tick()
        engine.tick()
        engine.tick()

        assertEquals(BakeryBlitzEngine.Phase.FAILED, engine.snapshot().phase)
        assertEquals(BakeryBlitzEngine.StationResult.LOCKED, engine.tapPrepStation())
        assertEquals(BakeryBlitzEngine.StationResult.LOCKED, engine.tapServeStation())
    }

    @Test
    fun `progression across three menus and reset works`() {
        val menus = listOf(
            BakeryBlitzEngine.MenuSpec("m1", "Menu 1", baseSeed = 1L, durationSeconds = 3),
            BakeryBlitzEngine.MenuSpec("m2", "Menu 2", baseSeed = 2L, durationSeconds = 3),
            BakeryBlitzEngine.MenuSpec("m3", "Menu 3", baseSeed = 3L, durationSeconds = 3)
        )

        val queues = mapOf(
            "m1" to listOf(BakeryBlitzEngine.OrderTicket("a", BakeryBlitzEngine.BakeryItem.CROISSANT, 1, 5)),
            "m2" to listOf(BakeryBlitzEngine.OrderTicket("b", BakeryBlitzEngine.BakeryItem.MUFFIN, 1, 5)),
            "m3" to listOf(BakeryBlitzEngine.OrderTicket("c", BakeryBlitzEngine.BakeryItem.DONUT, 1, 5))
        )

        val engine = BakeryBlitzEngine(
            menus = menus,
            queueFactory = { menu -> queues.getValue(menu.id) }
        )

        completeCurrentMenu(engine)
        assertEquals(BakeryBlitzEngine.Phase.MENU_COMPLETE, engine.snapshot().phase)
        assertTrue(engine.advanceMenu())
        assertEquals(1, engine.snapshot().menuIndex)

        completeCurrentMenu(engine)
        assertTrue(engine.advanceMenu())
        assertEquals(2, engine.snapshot().menuIndex)

        completeCurrentMenu(engine)
        assertFalse(engine.advanceMenu())
        val dayComplete = engine.snapshot()
        assertTrue(dayComplete.dayComplete)
        assertEquals(BakeryBlitzEngine.Phase.DAY_COMPLETE, dayComplete.phase)

        engine.resetDay()
        val reset = engine.snapshot()
        assertEquals(0, reset.menuIndex)
        assertEquals(BakeryBlitzEngine.Phase.RUNNING, reset.phase)
        assertEquals(0, reset.totalStars)
        assertEquals(3, reset.timeRemainingSeconds)
    }

    @Test
    fun `retry resets current menu state`() {
        val queue = listOf(
            BakeryBlitzEngine.OrderTicket("t1", BakeryBlitzEngine.BakeryItem.CROISSANT, 1, 10)
        )
        val engine = singleMenuEngine(queue = queue, durationSeconds = 20)

        engine.tick()
        engine.tapPrepStation()
        engine.tapServeStation()
        assertTrue(engine.snapshot().score > 0)

        engine.retryMenu()
        val reset = engine.snapshot()
        assertEquals(0, reset.elapsedSeconds)
        assertEquals(20, reset.timeRemainingSeconds)
        assertEquals(0, reset.score)
        assertTrue(reset.saveTrayAvailable)
        assertEquals(BakeryBlitzEngine.Phase.RUNNING, reset.phase)
    }

    private fun completeCurrentMenu(engine: BakeryBlitzEngine) {
        var safety = 16
        while (engine.snapshot().phase == BakeryBlitzEngine.Phase.RUNNING && safety > 0) {
            engine.tick()
            if (engine.snapshot().canPrep) {
                engine.tapPrepStation()
            }
            if (engine.snapshot().canServe) {
                engine.tapServeStation()
            }
            safety -= 1
        }
    }

    private fun singleMenuEngine(
        queue: List<BakeryBlitzEngine.OrderTicket>,
        durationSeconds: Int
    ): BakeryBlitzEngine {
        val menu = BakeryBlitzEngine.MenuSpec(
            id = "menu_test",
            title = "Test Menu",
            baseSeed = 7L,
            durationSeconds = durationSeconds
        )
        return BakeryBlitzEngine(
            menus = listOf(menu),
            queueFactory = { queue }
        )
    }
}
