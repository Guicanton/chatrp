package br.com.sentinel.web

import br.com.sentinel.chat.ChatRequest
import br.com.sentinel.chat.ChatResponse
import br.com.sentinel.chat.SentinelChatService
import br.com.sentinel.lore.LoreIndexService
import br.com.sentinel.lore.LoreIndexSnapshot
import org.springframework.http.MediaType
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController

@RestController
class ChatController(
    private val chatService: SentinelChatService,
    private val loreIndexService: LoreIndexService,
) {
    @GetMapping("/", produces = [MediaType.TEXT_HTML_VALUE])
    fun home(): String = chat()

    @GetMapping("/chat", produces = [MediaType.TEXT_HTML_VALUE])
    fun chat(): String = ChatPage.render(chatService.history(), loreIndexService.snapshot())

    @PostMapping("/api/chat")
    fun ask(@RequestBody request: ChatRequest): ChatResponse = chatService.ask(request.message)

    @PostMapping("/api/lore/reindex")
    fun reindex(): LoreIndexSnapshot = loreIndexService.reindex()
}

