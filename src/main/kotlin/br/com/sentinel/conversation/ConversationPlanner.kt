package br.com.sentinel.conversation

import org.springframework.stereotype.Component

@Component
class ConversationPlanner {
    fun plan(action: ConversationAction): ConversationPlan =
        when (action) {
            is ConversationAction.Talk -> ConversationPlan(PlayerIntent.TALK, action.message.trim())
            is ConversationAction.Attack -> ConversationPlan(PlayerIntent.ATTACK, action.flavor.trim())
            is ConversationAction.Steal -> ConversationPlan(PlayerIntent.STEAL, action.slot.name)
        }
}
