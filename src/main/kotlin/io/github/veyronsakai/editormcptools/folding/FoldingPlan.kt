package io.github.veyronsakai.editormcptools.folding

/** A foldable block. The offsets tell apart nested blocks that are on the same lines. */
data class Block(val lines: LineRange, val startOffset: Int, val endOffset: Int) {
    /** Folding a block within one line hides no line, so such blocks are never collapsed. */
    val isMultiLine: Boolean get() = lines.start < lines.end

    fun encloses(other: Block): Boolean =
        this != other && startOffset <= other.startOffset && other.endOffset <= endOffset
}

/** The blocks to collapse and to expand. All other blocks are left as they are. */
data class FoldingPlan(val collapse: List<Block>, val expand: List<Block>) {
    companion object {
        /**
         * Shows only [keep]: expands the blocks that overlap it and collapses the outermost of the others.
         * Blocks inside a collapsed one are expanded, so that the user sees all of it after expanding it by hand.
         */
        fun foldExcept(blocks: List<Block>, keep: List<LineRange>): FoldingPlan {
            val collapse = outermost(blocks.filter { block -> block.isMultiLine && keep.none(block.lines::overlaps) })
            return FoldingPlan(collapse, blocks - collapse.toSet())
        }

        /** Collapses the outermost blocks that are entirely in [ranges]. */
        fun fold(blocks: List<Block>, ranges: List<LineRange>): FoldingPlan =
            FoldingPlan(outermost(blocks.filter { block -> block.isMultiLine && ranges.any { block.lines in it } }), emptyList())

        /** Expands the blocks that overlap [ranges], or all blocks if it is empty. */
        fun unfold(blocks: List<Block>, ranges: List<LineRange>): FoldingPlan =
            FoldingPlan(emptyList(), blocks.filter { block -> ranges.isEmpty() || ranges.any(block.lines::overlaps) })

        private fun outermost(blocks: List<Block>): List<Block> {
            val result = mutableListOf<Block>()
            // An enclosing block comes before the blocks in it, and blocks do not partially overlap
            for (block in blocks.sortedWith(compareBy({ it.startOffset }, { -it.endOffset }))) {
                if (result.lastOrNull()?.encloses(block) != true) result += block
            }
            return result
        }
    }
}
