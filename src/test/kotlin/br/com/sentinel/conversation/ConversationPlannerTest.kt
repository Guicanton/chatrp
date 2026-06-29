package br.com.sentinel.conversation

import kotlin.test.Test
import kotlin.test.assertEquals

class ConversationPlannerTest {
    private val planner = ConversationPlanner()

    @Test
    fun `normal talk command maps to talk intent`() {
        assertEquals(PlayerIntent.TALK, planner.plan(ConversationAction.Talk("Hello")).intent)
    }

    @Test
    fun `attack command maps to attack intent`() {
        assertEquals(PlayerIntent.ATTACK, planner.plan(ConversationAction.Attack("Fireball")).intent)
    }
}
