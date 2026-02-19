package com.iamconanpeter.bakeryblitz

class BakeryBlitzEngine(
    private val menus: List<MenuSpec> = defaultMenus(),
    private val queueFactory: (MenuSpec) -> List<OrderTicket> = { menu ->
        generateOrderQueue(durationSeconds = menu.durationSeconds, seed = menu.baseSeed)
    }
) {
    enum class Phase {
        RUNNING,
        MENU_COMPLETE,
        FAILED,
        DAY_COMPLETE
    }

    enum class TickResult {
        TICKED,
        BURN_SAVED,
        MENU_COMPLETE,
        FAILED,
        LOCKED,
        DAY_COMPLETE
    }

    enum class StationResult {
        PREPPED,
        SERVED,
        INVALID_NO_ORDER,
        INVALID_NOT_PREPPED,
        LOCKED
    }

    enum class BakeryItem {
        CROISSANT,
        MUFFIN,
        DONUT,
        BAGEL
    }

    data class MenuSpec(
        val id: String,
        val title: String,
        val baseSeed: Long,
        val durationSeconds: Int = DEFAULT_MENU_DURATION_SECONDS
    )

    data class OrderTicket(
        val ticketId: String,
        val item: BakeryItem,
        val spawnSecond: Int,
        val patienceSeconds: Int
    )

    data class OrderViewState(
        val ticketId: String,
        val item: BakeryItem,
        val secondsLeft: Int,
        val prepped: Boolean
    )

    data class Snapshot(
        val menuIndex: Int,
        val menuTitle: String,
        val phase: Phase,
        val timeRemainingSeconds: Int,
        val elapsedSeconds: Int,
        val score: Int,
        val combo: Int,
        val bestCombo: Int,
        val servedOrders: Int,
        val burnedOrders: Int,
        val invalidActions: Int,
        val saveTrayAvailable: Boolean,
        val saveTrayUsed: Boolean,
        val activeOrders: List<OrderViewState>,
        val upcomingOrders: Int,
        val starsEarned: Int,
        val totalStars: Int,
        val menuComplete: Boolean,
        val failed: Boolean,
        val dayComplete: Boolean,
        val canPrep: Boolean,
        val canServe: Boolean
    )

    private data class ActiveOrder(
        val ticketId: String,
        val item: BakeryItem,
        val spawnSecond: Int,
        val patienceSeconds: Int,
        var prepped: Boolean
    )

    private var menuIndex = 0
    private var phase = Phase.RUNNING

    private var orderQueue: List<OrderTicket> = emptyList()
    private var pendingCursor = 0
    private val activeOrders = mutableListOf<ActiveOrder>()

    private var timeRemainingSeconds = 0
    private var elapsedSeconds = 0

    private var score = 0
    private var combo = 0
    private var bestCombo = 0
    private var servedOrders = 0
    private var burnedOrders = 0
    private var invalidActions = 0

    private var saveTrayAvailable = true
    private var saveTrayUsed = false

    private var starsEarned = 0
    private var totalStars = 0
    private var dayComplete = false

    init {
        require(menus.isNotEmpty()) { "At least one menu is required" }
        loadMenu(index = 0)
    }

    fun currentMenu(): MenuSpec = menus[menuIndex]

    fun tapPrepStation(): StationResult {
        if (phase != Phase.RUNNING) return StationResult.LOCKED

        val target = activeOrders.firstOrNull { !it.prepped } ?: run {
            applyInvalidActionPenalty()
            return StationResult.INVALID_NO_ORDER
        }

        target.prepped = true
        return StationResult.PREPPED
    }

    fun tapServeStation(): StationResult {
        if (phase != Phase.RUNNING) return StationResult.LOCKED

        val target = activeOrders.firstOrNull() ?: run {
            applyInvalidActionPenalty()
            return StationResult.INVALID_NO_ORDER
        }

        if (!target.prepped) {
            applyInvalidActionPenalty()
            return StationResult.INVALID_NOT_PREPPED
        }

        activeOrders.removeAt(0)
        servedOrders += 1
        combo += 1
        bestCombo = maxOf(bestCombo, combo)

        val ageSeconds = elapsedSeconds - target.spawnSecond
        val quickServeBonus = if (ageSeconds <= QUICK_SERVE_WINDOW_SECONDS) QUICK_SERVE_BONUS else 0
        score += SERVE_BASE_SCORE + combo * COMBO_STEP_SCORE + quickServeBonus

        return StationResult.SERVED
    }

    fun tick(seconds: Int = 1): TickResult {
        require(seconds > 0) { "seconds must be > 0" }

        if (dayComplete) return TickResult.DAY_COMPLETE
        if (phase != Phase.RUNNING) return TickResult.LOCKED

        repeat(seconds) {
            elapsedSeconds += 1
            timeRemainingSeconds = maxOf(0, currentMenu().durationSeconds - elapsedSeconds)

            spawnDueOrders()

            val burnResult = resolveBurnState()
            if (burnResult != null) {
                return burnResult
            }

            if (timeRemainingSeconds == 0) {
                phase = Phase.MENU_COMPLETE
                starsEarned = calculateStars()
                totalStars += starsEarned
                return TickResult.MENU_COMPLETE
            }
        }

        return TickResult.TICKED
    }

    fun retryMenu() {
        loadMenu(index = menuIndex)
    }

    fun advanceMenu(): Boolean {
        if (dayComplete || phase != Phase.MENU_COMPLETE) return false
        if (menuIndex == menus.lastIndex) {
            phase = Phase.DAY_COMPLETE
            dayComplete = true
            return false
        }

        loadMenu(index = menuIndex + 1)
        return true
    }

    fun resetDay() {
        totalStars = 0
        loadMenu(index = 0)
    }

    fun snapshot(): Snapshot {
        val queueForUi = activeOrders
            .take(VISIBLE_ACTIVE_ORDERS)
            .map { order ->
                val age = elapsedSeconds - order.spawnSecond
                val secondsLeft = maxOf(0, order.patienceSeconds - age)
                OrderViewState(
                    ticketId = order.ticketId,
                    item = order.item,
                    secondsLeft = secondsLeft,
                    prepped = order.prepped
                )
            }

        val firstActiveOrder = activeOrders.firstOrNull()

        return Snapshot(
            menuIndex = menuIndex,
            menuTitle = currentMenu().title,
            phase = phase,
            timeRemainingSeconds = timeRemainingSeconds,
            elapsedSeconds = elapsedSeconds,
            score = score,
            combo = combo,
            bestCombo = bestCombo,
            servedOrders = servedOrders,
            burnedOrders = burnedOrders,
            invalidActions = invalidActions,
            saveTrayAvailable = saveTrayAvailable,
            saveTrayUsed = saveTrayUsed,
            activeOrders = queueForUi,
            upcomingOrders = orderQueue.size - pendingCursor,
            starsEarned = starsEarned,
            totalStars = totalStars,
            menuComplete = phase == Phase.MENU_COMPLETE,
            failed = phase == Phase.FAILED,
            dayComplete = dayComplete,
            canPrep = phase == Phase.RUNNING && activeOrders.any { !it.prepped },
            canServe = phase == Phase.RUNNING && firstActiveOrder?.prepped == true
        )
    }

    private fun applyInvalidActionPenalty() {
        invalidActions += 1
        combo = 0
        score = maxOf(0, score - INVALID_ACTION_PENALTY)
    }

    private fun resolveBurnState(): TickResult? {
        while (activeOrders.isNotEmpty()) {
            val first = activeOrders.first()
            val age = elapsedSeconds - first.spawnSecond
            if (age < first.patienceSeconds) {
                return null
            }

            activeOrders.removeAt(0)
            burnedOrders += 1
            combo = 0

            if (saveTrayAvailable) {
                saveTrayAvailable = false
                saveTrayUsed = true
                score = maxOf(0, score - SAVE_TRAY_PENALTY)
                return TickResult.BURN_SAVED
            }

            phase = Phase.FAILED
            return TickResult.FAILED
        }

        return null
    }

    private fun spawnDueOrders() {
        while (pendingCursor < orderQueue.size && orderQueue[pendingCursor].spawnSecond <= elapsedSeconds) {
            val ticket = orderQueue[pendingCursor]
            activeOrders += ActiveOrder(
                ticketId = ticket.ticketId,
                item = ticket.item,
                spawnSecond = ticket.spawnSecond,
                patienceSeconds = ticket.patienceSeconds,
                prepped = false
            )
            pendingCursor += 1
        }
    }

    private fun loadMenu(index: Int) {
        menuIndex = index
        phase = Phase.RUNNING
        dayComplete = false

        activeOrders.clear()
        pendingCursor = 0
        elapsedSeconds = 0
        timeRemainingSeconds = currentMenu().durationSeconds

        score = 0
        combo = 0
        bestCombo = 0
        servedOrders = 0
        burnedOrders = 0
        invalidActions = 0

        saveTrayAvailable = true
        saveTrayUsed = false

        starsEarned = 0

        orderQueue = validateQueue(queueFactory(currentMenu()), currentMenu().durationSeconds)
    }

    private fun validateQueue(rawQueue: List<OrderTicket>, durationSeconds: Int): List<OrderTicket> {
        require(rawQueue.isNotEmpty()) { "Queue must not be empty" }

        val sorted = rawQueue.sortedBy { it.spawnSecond }
        sorted.forEachIndexed { index, ticket ->
            require(ticket.spawnSecond in 1 until durationSeconds) {
                "spawnSecond out of range at index $index"
            }
            require(ticket.patienceSeconds >= MIN_PATIENCE_SECONDS) {
                "patienceSeconds too low at index $index"
            }
            if (index > 0) {
                require(ticket.spawnSecond >= sorted[index - 1].spawnSecond) {
                    "Queue must be sorted by spawnSecond"
                }
            }
        }

        return sorted
    }

    private fun calculateStars(): Int {
        val difficultyOffset = menuIndex * 120
        val twoStarScore = 480 + difficultyOffset
        val threeStarScore = 850 + difficultyOffset
        val twoStarServed = 7 + menuIndex
        val threeStarServed = 12 + menuIndex * 2

        return when {
            score >= threeStarScore && servedOrders >= threeStarServed && !saveTrayUsed && burnedOrders == 0 -> 3
            score >= twoStarScore && servedOrders >= twoStarServed -> 2
            else -> 1
        }
    }

    companion object {
        const val DEFAULT_MENU_DURATION_SECONDS = 90

        private const val SERVE_BASE_SCORE = 24
        private const val COMBO_STEP_SCORE = 5
        private const val QUICK_SERVE_BONUS = 8
        private const val QUICK_SERVE_WINDOW_SECONDS = 5
        private const val INVALID_ACTION_PENALTY = 6
        private const val SAVE_TRAY_PENALTY = 15
        private const val VISIBLE_ACTIVE_ORDERS = 6
        private const val MIN_PATIENCE_SECONDS = 3

        fun generateOrderQueue(durationSeconds: Int, seed: Long): List<OrderTicket> {
            require(durationSeconds > 10) { "durationSeconds must be > 10" }

            var state = seed xor -5340961133124282479L

            fun nextInt(bound: Int): Int {
                state = state * 6364136223846793005L + 1442695040888963407L
                val positive = state ushr 1
                return (positive % bound.toLong()).toInt()
            }

            val items = BakeryItem.values()
            val queue = mutableListOf<OrderTicket>()
            var ticketNumber = 1
            var spawnSecond = 1 + nextInt(2)

            while (spawnSecond < durationSeconds) {
                val item = items[nextInt(items.size)]
                val patience = 9 + nextInt(6)
                queue += OrderTicket(
                    ticketId = "ticket_$ticketNumber",
                    item = item,
                    spawnSecond = spawnSecond,
                    patienceSeconds = patience
                )
                ticketNumber += 1
                spawnSecond += 2 + nextInt(3)
            }

            if (queue.isEmpty()) {
                queue += OrderTicket(
                    ticketId = "ticket_1",
                    item = BakeryItem.CROISSANT,
                    spawnSecond = 1,
                    patienceSeconds = 10
                )
            }

            return queue
        }

        fun defaultMenus(): List<MenuSpec> = listOf(
            MenuSpec(
                id = "sunrise_prep",
                title = "Sunrise Prep",
                baseSeed = 2_131L
            ),
            MenuSpec(
                id = "lunch_crunch",
                title = "Lunch Crunch",
                baseSeed = 7_919L
            ),
            MenuSpec(
                id = "midnight_oven",
                title = "Midnight Oven",
                baseSeed = 13_337L
            )
        )
    }
}
