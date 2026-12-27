package io.github.veyronsakai.editormcptools.folding

import org.junit.Assert.assertEquals
import org.junit.Test

class FoldingPlanTest {
    // class { m0 { if {} }  m1 { if {} else {} }  oneLiner {} }
    private val type = block(1, 40)
    private val m0 = block(3, 10)
    private val m0If = block(5, 8)
    private val m1 = block(12, 30)
    private val m1If = block(14, 19)
    private val m1Else = block(20, 24)
    private val oneLiner = Block(LineRange(32, 32), 3210, 3220)
    private val blocks = listOf(type, m0, m0If, m1, m1If, m1Else, oneLiner)

    @Test
    fun `foldExcept collapses the outermost blocks that do not overlap`() {
        val plan = FoldingPlan.foldExcept(blocks.shuffled(), listOf(LineRange(22, 22)))
        assertEquals(listOf(m0, m1If), plan.collapse)
        assertEquals(setOf(type, m0If, m1, m1Else, oneLiner), plan.expand.toSet())
    }

    @Test
    fun `foldExcept keeps a whole method if all of its lines are given`() {
        assertEquals(listOf(m0), FoldingPlan.foldExcept(blocks, listOf(LineRange(12, 30))).collapse)
    }

    @Test
    fun `foldExcept keeps several ranges`() {
        assertEquals(listOf(m1Else), FoldingPlan.foldExcept(blocks, listOf(LineRange(6, 6), LineRange(15, 15))).collapse)
    }

    @Test
    fun `fold collapses only the outermost blocks entirely in the ranges`() {
        assertEquals(FoldingPlan(listOf(m1), emptyList()), FoldingPlan.fold(blocks, listOf(LineRange(9, 35))))
        assertEquals(FoldingPlan(listOf(m1If), emptyList()), FoldingPlan.fold(blocks, listOf(LineRange(13, 21))))
        assertEquals(FoldingPlan(emptyList(), emptyList()), FoldingPlan.fold(blocks, listOf(LineRange(32, 32))))
    }

    @Test
    fun `unfold expands overlapping blocks or all`() {
        assertEquals(FoldingPlan(emptyList(), listOf(type, m0, m0If)), FoldingPlan.unfold(blocks, listOf(LineRange(6, 6))))
        assertEquals(FoldingPlan(emptyList(), blocks), FoldingPlan.unfold(blocks, emptyList()))
    }

    @Test
    fun `nested blocks on the same lines are told apart`() {
        val outer = Block(LineRange(1, 5), 0, 50)
        val inner = Block(LineRange(1, 5), 10, 45)
        assertEquals(listOf(outer), FoldingPlan.fold(listOf(inner, outer), listOf(LineRange(1, 5))).collapse)
    }

    private fun block(start: Int, end: Int) = Block(LineRange(start, end), start * 100, end * 100)
}
