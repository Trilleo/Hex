package net.trilleo.blockhighlight.model

/**
 * How matching blocks that sit close together are drawn.
 *
 * Persisted by name, so constants may be appended but not renamed. A name this build does not know loads as null and is
 * repaired by the config's normalizer.
 */
enum class BlockLook {
    /** Every block has a box of its own. */
    BLOCKS,

    /** One hull around the whole cluster, with no lines between blocks that touch. */
    OUTLINE,

    /** One dot for the whole cluster. */
    DOT,
}

/** What a rule says about its [BlockLook]: one of its own, or the tab's. */
enum class RuleLook {
    DEFAULT,
    BLOCKS,
    OUTLINE,
    DOT,
    ;

    /** The look this comes down to, where [tab] is what the tab says. */
    fun or(tab: BlockLook): BlockLook = when (this) {
        DEFAULT -> tab
        BLOCKS -> BlockLook.BLOCKS
        OUTLINE -> BlockLook.OUTLINE
        DOT -> BlockLook.DOT
    }
}
