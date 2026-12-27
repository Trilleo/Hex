package net.trilleo.finder.craft

import net.trilleo.finder.model.Found
import net.trilleo.repo.Ingredient
import net.trilleo.repo.LiveRecipe
import net.trilleo.repo.RecipeBook

/**
 * One item a craft needs, and how it is come by.
 *
 * What is needed is met in this order: from [shares] of what the player owns, from [spare] pieces another part of the
 * craft leaves over, and by crafting more with [recipe]. What none of them can do is [missing].
 *
 * @property type the item, as [net.trilleo.repo.LiveItem.id] spells it.
 * @property parent what it goes into, or null for the item the plan is about.
 */
class CraftNode(val type: String, val need: Long, val parent: CraftNode?) {
    var shares: List<Share> = emptyList()
        internal set
    var spare: Long = 0
        internal set
    var recipe: LiveRecipe? = null
        internal set

    /** How many times [recipe] has to be done. */
    var crafts: Long = 0
        internal set
    var missing: Long = 0
        internal set
    var children: List<CraftNode> = emptyList()
        internal set

    /** Whether using up a copy of this deserves a second look. */
    var caution: Caution = Caution.NONE
        internal set

    val depth: Int = if (parent == null) 0 else parent.depth + 1
    val isCurrency: Boolean get() = Ingredient.isCurrency(type)
    val have: Long get() = shares.sumOf { it.count }

    /** How many still have to come from somewhere, or all of them when none do: what to look up the recipe for. */
    val wanted: Long get() = (need - have).takeIf { it > 0 } ?: need

    /** The part that has to be crafted. */
    val toCraft: Long get() = need - have - spare - missing

    val state: State by lazy {
        when {
            isCurrency -> State.COST
            missing > 0 || children.any { it.state == State.MISSING } -> State.MISSING
            crafts > 0 -> State.CRAFTABLE
            else -> State.HELD
        }
    }

    /** Which node of the plan this is, the same after the plan has been made again. */
    val path: String get() = if (parent == null) type else "${parent.path}>$type"

    enum class State {
        /** It is all there. */
        HELD,

        /** What is not there can be crafted from what is. */
        CRAFTABLE,

        /** Something is missing, in it or in what it is made of. */
        MISSING,

        /** Paid rather than held. Hex doesn't know whether the player can. */
        COST,
    }

    enum class Caution {
        NONE,

        /** The craft uses a copy that has been upgraded, and not all of that is sure to carry over. */
        UPGRADED,

        /** There is a plain copy, but Supercraft might take an upgraded one, as it picks at random. */
        RANDOM,
    }
}

/** Something still missing, or to be paid, counted over the whole plan. */
class Lack(val type: String, val amount: Long)

/** Something the plan uses that is there already, counted over the whole plan. */
class Gathered(val type: String, val shares: List<Share>, val caution: CraftNode.Caution) {
    val count: Long = shares.sumOf { it.count }
}

/**
 * How to craft [amount] of an item with what the player owns, down to the raw materials.
 *
 * Copies of the item itself are left out of it: whoever looks up how to make another one wants another one.
 *
 * @param choices which recipe to use for an item that has several, as an index into [RecipeBook.of]. Where it says
 *   nothing, the first one the player has everything for is used, or else simply the first.
 */
class CraftPlan(
    private val book: RecipeBook,
    private val stock: Stock,
    val type: String,
    val amount: Long,
    private val choices: Map<String, Int> = emptyMap(),
) {
    val root = CraftNode(type, amount, null)

    init {
        val draft = stock.Draft()
        val spare = HashMap<String, Long>()
        val recipe = book.of(type).let { it.getOrNull(choices[type] ?: 0) ?: it.firstOrNull() }
        if (recipe == null) root.missing = amount else craft(root, recipe, ceilDiv(amount, recipe.count), spare)

        // Level by level, so that what the item itself needs is set aside before anything further down gets to it.
        var level = root.children
        var nodes = 1
        while (level.isNotEmpty() && nodes < MOST_NODES) {
            level.forEach { meet(it, draft, spare) }
            nodes += level.size
            level = level.flatMap { it.children }
        }
        // Whatever was cut off is not worked out, and must not look as if it were there.
        level.forEach { it.missing = it.need }
    }

    private fun craft(node: CraftNode, recipe: LiveRecipe, crafts: Long, spare: HashMap<String, Long>) {
        node.recipe = recipe
        node.crafts = crafts
        node.children = recipe.inputs.map { CraftNode(it.id, it.amount * crafts, node) }
        val made = crafts * recipe.count
        val open = node.need - node.have - node.spare
        if (made > open) spare.merge(node.type, made - open, Long::plus) else node.missing = open - made
    }

    private fun meet(node: CraftNode, draft: Stock.Draft, spare: HashMap<String, Long>) {
        if (node.isCurrency) return
        node.shares = draft.take(node.type, node.need)
        node.spare = minOf(spare[node.type] ?: 0, node.need - node.have)
        if (node.spare > 0) spare.merge(node.type, -node.spare, Long::plus)
        node.caution = caution(node)

        val open = node.need - node.have - node.spare
        if (open <= 0) return
        val recipe = choose(node, open, draft)
        if (recipe == null) {
            node.missing = open
            return
        }
        val wanted = ceilDiv(open, recipe.count)
        // A storage block is only taken apart if there is one. Nobody without coal goes looking for blocks of it.
        craft(node, recipe, if (book.unpacks(recipe)) minOf(wanted, possible(recipe, draft)) else wanted, spare)
    }

    private fun choose(node: CraftNode, open: Long, draft: Stock.Draft): LiveRecipe? {
        val above = generateSequence(node) { it.parent }.mapTo(HashSet()) { it.type }
        val all = book.of(node.type)
        // Coal makes a block and a block makes coal, so no recipe may need what it is part of making.
        val usable = all.filter { recipe -> recipe.kind.makes && recipe.inputs.none { it.id in above } }
            .filter { !book.unpacks(it) || possible(it, draft) > 0 }
        choices[node.type]?.let { all.getOrNull(it) }?.takeIf { it in usable }?.let { return it }
        return usable.firstOrNull { possible(it, draft) >= ceilDiv(open, it.count) }
            ?: usable.firstOrNull { !book.unpacks(it) } ?: usable.firstOrNull()
    }

    /** How many times [recipe] can be done with what is left of the stock. */
    private fun possible(recipe: LiveRecipe, draft: Stock.Draft): Long =
        recipe.inputs.filter { !it.isCurrency }.minOfOrNull { draft.left(it.id) / it.amount } ?: 0

    private fun caution(node: CraftNode): CraftNode.Caution = when {
        // Kat hands back the very pet she was given, with all it has learned.
        node.parent?.recipe?.kind == LiveRecipe.Kind.KAT -> CraftNode.Caution.NONE
        node.shares.any { !it.found.face.upgrades.isEmpty } -> CraftNode.Caution.UPGRADED
        // Supercraft is for what is made at a crafting table.
        node.have == 0L || node.parent?.recipe?.kind != LiveRecipe.Kind.CRAFT -> CraftNode.Caution.NONE
        stock.of(node.type).any { !it.face.upgrades.isEmpty && Stock.inReach(it) } -> CraftNode.Caution.RANDOM
        else -> CraftNode.Caution.NONE
    }

    // ---- summed up ---------------------------------------------------------------------------------------

    /** Every node but the root, each followed by what it is made of. */
    val nodes: List<CraftNode> by lazy {
        val all = ArrayList<CraftNode>()
        fun add(node: CraftNode) {
            all += node
            node.children.forEach(::add)
        }
        root.children.forEach(::add)
        all
    }

    /** What has to be found somewhere else, at the level where nothing the player has helps any more. */
    val missing: List<Lack> by lazy { lacks(nodes.filter { !it.isCurrency }) { it.missing } }

    /** What has to be paid. */
    val costs: List<Lack> by lazy { lacks(nodes.filter { it.isCurrency }) { it.need } }

    /** What is there already and goes into it. */
    val gathered: List<Gathered> by lazy {
        nodes.filter { it.have > 0 }.groupBy { it.type }.map { (type, same) ->
            val shares = same.flatMap { it.shares }.groupBy { it.found }.map { (found, parts) -> Share(found, parts.sumOf { it.count }) }
            Gathered(type, shares, same.maxOf { it.caution })
        }
    }

    /** Whether everything the recipe itself asks for is there, so that it can be crafted right away. */
    val ready: Boolean get() = root.crafts > 0 && root.children.all { it.state == CraftNode.State.HELD || it.state == CraftNode.State.COST }

    /** [ready], and all of it is where Supercraft finds it. */
    val inReach: Boolean get() = ready && root.children.all { node -> node.shares.all { Stock.inReach(it.found) } }

    private fun lacks(nodes: List<CraftNode>, amount: (CraftNode) -> Long): List<Lack> =
        nodes.groupBy { it.type }.map { (type, same) -> Lack(type, same.sumOf(amount)) }.filter { it.amount > 0 }

    companion object {
        /** Twice the largest recipe there is. */
        private const val MOST_NODES = 1000

        private fun ceilDiv(a: Long, b: Long): Long = if (a <= 0) 0 else (a - 1) / b + 1
    }
}
