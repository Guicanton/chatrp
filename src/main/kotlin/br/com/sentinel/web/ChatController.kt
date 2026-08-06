package br.com.sentinel.web

import br.com.sentinel.conversation.ConversationAction
import br.com.sentinel.conversation.ConversationEngine
import br.com.sentinel.conversation.ConversationResult
import br.com.sentinel.conversation.CombatSummary
import br.com.sentinel.conversation.TheftSummary
import br.com.sentinel.game.chest.ChestCatalog
import br.com.sentinel.game.chest.ChestId
import br.com.sentinel.game.chest.ChestRuleException
import br.com.sentinel.game.chest.ChestService
import br.com.sentinel.game.chest.ChestStatus
import br.com.sentinel.game.equipment.EquipmentCatalog
import br.com.sentinel.game.equipment.EquipmentDefinition
import br.com.sentinel.game.equipment.EquipmentId
import br.com.sentinel.game.equipment.EquipmentLoadout
import br.com.sentinel.game.equipment.EquipmentSlot
import br.com.sentinel.game.inventory.InventoryEngine
import br.com.sentinel.game.item.ItemCatalog
import br.com.sentinel.game.item.ConsumableItemEngine
import br.com.sentinel.game.item.ItemDefinition
import br.com.sentinel.game.item.ItemId
import br.com.sentinel.game.item.ItemConsumptionRuleException
import br.com.sentinel.game.encounter.EncounterAction
import br.com.sentinel.game.encounter.EncounterAttemptSource
import br.com.sentinel.game.encounter.EncounterOutcome
import br.com.sentinel.game.encounter.EncounterRuleException
import br.com.sentinel.game.encounter.MonsterLootChoice
import br.com.sentinel.game.encounter.RandomEncounterService
import br.com.sentinel.game.encounter.RandomEncounterSnapshot
import br.com.sentinel.game.encounter.MonsterLootDrop
import br.com.sentinel.game.encounter.MonsterLootKind
import br.com.sentinel.game.house.HouseCatalog
import br.com.sentinel.game.house.HouseId
import br.com.sentinel.game.house.HouseOperation
import br.com.sentinel.game.house.HouseRuleException
import br.com.sentinel.game.house.HouseService
import br.com.sentinel.game.house.HouseStage
import br.com.sentinel.game.house.HouseStatus
import br.com.sentinel.game.house.ResourceType
import br.com.sentinel.game.journey.JourneyCompletionService
import br.com.sentinel.game.journey.JourneySummary
import br.com.sentinel.game.loot.LootEngine
import br.com.sentinel.game.progression.PlayerAttribute
import br.com.sentinel.game.progression.PlayerProgressionService
import br.com.sentinel.game.progression.PlayerProgressionSnapshot
import br.com.sentinel.game.ranking.AdventurerJourneyRecord
import br.com.sentinel.game.ranking.AdventurerRankingService
import br.com.sentinel.game.session.CharacterCreationRequest
import br.com.sentinel.game.session.CharacterCreationService
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.GameSessionRepository
import br.com.sentinel.game.session.MemoryMessage
import br.com.sentinel.game.session.NpcId
import br.com.sentinel.game.session.PlayerAvatar
import br.com.sentinel.game.session.NpcStatus
import br.com.sentinel.game.session.SessionId
import br.com.sentinel.game.session.SessionLifecycle
import br.com.sentinel.game.theft.EquipmentTransferConfirmation
import br.com.sentinel.game.trade.MerchantTradeEngine
import br.com.sentinel.game.trade.MerchantTradeResult
import br.com.sentinel.game.trade.MerchantTradeSummary
import br.com.sentinel.game.trade.PendingTradeOffer
import br.com.sentinel.game.trade.TradeDirection
import br.com.sentinel.game.trade.TradeItemSource
import br.com.sentinel.game.world.WorldStateEngine
import br.com.sentinel.npc.NpcCatalog
import br.com.sentinel.npc.NpcDefinition
import br.com.sentinel.npc.NpcKind
import br.com.sentinel.world.RegionCatalog
import br.com.sentinel.world.WorldRegion
import org.springframework.http.MediaType
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController

@RestController
class ChatController(
    private val characterCreationService: CharacterCreationService,
    private val repository: GameSessionRepository,
    private val npcCatalog: NpcCatalog,
    private val conversationEngine: ConversationEngine,
    private val adventurerRankingService: AdventurerRankingService,
    private val journeyCompletionService: JourneyCompletionService,
    private val regionCatalog: RegionCatalog = RegionCatalog(),
    private val houseCatalog: HouseCatalog = HouseCatalog(),
    private val houseService: HouseService = HouseService(repository, houseCatalog),
    private val equipmentCatalog: EquipmentCatalog = EquipmentCatalog(),
    private val itemCatalog: ItemCatalog = ItemCatalog(),
    private val chestCatalog: ChestCatalog = ChestCatalog(equipmentCatalog),
    private val chestService: ChestService = ChestService(repository, chestCatalog, equipmentCatalog),
    private val worldStateEngine: WorldStateEngine = WorldStateEngine(),
    private val inventoryEngine: InventoryEngine = InventoryEngine(equipmentCatalog),
    private val consumableItemEngine: ConsumableItemEngine = ConsumableItemEngine(itemCatalog),
    private val lootEngine: LootEngine = LootEngine(equipmentCatalog),
    private val progressionService: PlayerProgressionService = PlayerProgressionService(),
    private val merchantTradeEngine: MerchantTradeEngine = MerchantTradeEngine(equipmentCatalog),
    private val randomEncounterService: RandomEncounterService = RandomEncounterService(
        repository = repository,
        equipmentCatalog = equipmentCatalog,
        itemCatalog = itemCatalog,
        progressionService = progressionService,
    ),
) {
    @GetMapping("/", produces = [MediaType.TEXT_HTML_VALUE])
    fun home(): String = CharacterCreationPage.render()

    @PostMapping("/api/session")
    fun createSession(@RequestBody request: CreateSessionRequest): CreateSessionResponse {
        val session = characterCreationService.createSession(
            CharacterCreationRequest(
                name = request.name,
                attack = request.attack,
                defense = request.defense,
                agility = request.agility,
                wisdom = request.wisdom,
                avatar = request.avatar?.let { PlayerAvatar.valueOf(it) } ?: PlayerAvatar.MALE,
            ),
        )
        repository.save(session)

        return CreateSessionResponse(session.id.value)
    }

    @GetMapping("/npcs", produces = [MediaType.TEXT_HTML_VALUE])
    fun npcs(): String = MainMapPage.render(regionCatalog.all())

    @GetMapping("/regions/{regionSlug}", produces = [MediaType.TEXT_HTML_VALUE])
    fun region(@PathVariable regionSlug: String): String {
        val region = regionCatalog.findBySlug(regionSlug)
        return NpcSelectionPage.render(
            region = region,
            npcs = npcCatalog.inRegion(region.id),
            houses = houseCatalog.inRegion(region.id),
            chests = chestCatalog.inRegion(region.id),
            parentRegion = region.parent?.let(regionCatalog::find),
            subregions = regionCatalog.childrenOf(region.id),
        )
    }

    @GetMapping("/houses/{houseId}", produces = [MediaType.TEXT_HTML_VALUE])
    fun house(@PathVariable houseId: String): String =
        HousePage.render(houseCatalog.find(HouseId(houseId)))

    @GetMapping("/api/session/{sessionId}/houses/{houseId}")
    fun houseState(
        @PathVariable sessionId: String,
        @PathVariable houseId: String,
    ): HouseStateResponse = houseService.status(SessionId(sessionId), HouseId(houseId)).toResponse()

    @GetMapping("/api/session/{sessionId}/houses/{houseId}/interior")
    fun houseInterior(
        @PathVariable sessionId: String,
        @PathVariable houseId: String,
    ): ResponseEntity<HouseActionResponse> =
        try {
            val status = houseService.interior(SessionId(sessionId), HouseId(houseId))
            ResponseEntity.ok(HouseActionResponse(true, false, "Residência aberta.", status.toResponse()))
        } catch (exception: HouseRuleException) {
            ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(HouseActionResponse(false, false, exception.message ?: "Acesso recusado."))
        }

    @PostMapping("/api/session/{sessionId}/houses/{houseId}/purchase")
    fun purchaseHouse(
        @PathVariable sessionId: String,
        @PathVariable houseId: String,
    ): ResponseEntity<HouseActionResponse> =
        houseAction(SessionId(sessionId), HouseId(houseId)) { houseService.purchase(it, HouseId(houseId)) }

    @PostMapping("/api/session/{sessionId}/houses/{houseId}/upgrade")
    fun upgradeHouse(
        @PathVariable sessionId: String,
        @PathVariable houseId: String,
        @RequestBody request: HouseUpgradeRequest,
    ): ResponseEntity<HouseActionResponse> =
        houseAction(SessionId(sessionId), HouseId(houseId)) {
            houseService.upgrade(it, HouseId(houseId), request.targetStage)
        }

    @GetMapping("/api/session/{sessionId}/chests/{chestId}")
    fun chestState(
        @PathVariable sessionId: String,
        @PathVariable chestId: String,
    ): ChestStateResponse =
        chestService.status(SessionId(sessionId), ChestId(chestId)).toResponse()

    @PostMapping("/api/session/{sessionId}/chests/{chestId}/open")
    fun openChest(
        @PathVariable sessionId: String,
        @PathVariable chestId: String,
    ): ResponseEntity<ChestActionResponse> =
        try {
            val result = chestService.open(SessionId(sessionId), ChestId(chestId))
            ResponseEntity.ok(
                ChestActionResponse(
                    success = true,
                    changed = result.changed,
                    message = result.message,
                    chest = result.status.toResponse(),
                    item = result.status.item.toResponse(revealBonuses = true),
                ),
            )
        } catch (exception: ChestRuleException) {
            ResponseEntity.status(HttpStatus.CONFLICT).body(
                ChestActionResponse(
                    success = false,
                    changed = false,
                    message = exception.message ?: "O baú não pôde ser aberto.",
                ),
            )
        }

    @GetMapping("/api/npcs")
    fun npcList() = npcCatalog.all()

    @PostMapping("/api/session/{sessionId}/regions/{regionSlug}/encounters/attempt")
    fun attemptRandomEncounter(
        @PathVariable sessionId: String,
        @PathVariable regionSlug: String,
        @RequestBody request: RandomEncounterAttemptRequest,
    ): RandomEncounterResponse {
        val result = randomEncounterService.attempt(
            sessionId = SessionId(sessionId),
            region = WorldRegion.fromSlug(regionSlug),
            source = EncounterAttemptSource.valueOf(request.source.uppercase()),
        )
        return randomEncounterResponse(
            sessionId = SessionId(sessionId),
            encounter = result.encounter,
            cooldownRemainingMillis = result.cooldownRemainingMillis,
        )
    }

    @GetMapping("/api/session/{sessionId}/encounters/active")
    fun activeRandomEncounter(@PathVariable sessionId: String): RandomEncounterResponse {
        val encounter = randomEncounterService.current(SessionId(sessionId))
        return randomEncounterResponse(SessionId(sessionId), encounter)
    }

    @PostMapping("/api/session/{sessionId}/encounters/action")
    fun actInRandomEncounter(
        @PathVariable sessionId: String,
        @RequestBody request: RandomEncounterActionRequest,
    ): ResponseEntity<RandomEncounterResponse> =
        try {
            val encounter = randomEncounterService.act(
                SessionId(sessionId),
                EncounterAction.valueOf(request.action.uppercase()),
            )
            ResponseEntity.ok(randomEncounterResponse(SessionId(sessionId), encounter))
        } catch (exception: EncounterRuleException) {
            ResponseEntity.status(HttpStatus.CONFLICT).body(RandomEncounterResponse(triggered = false))
        }

    @PostMapping("/api/session/{sessionId}/encounters/loot")
    fun resolveRandomEncounterLoot(
        @PathVariable sessionId: String,
        @RequestBody request: RandomEncounterLootRequest,
    ): ResponseEntity<RandomEncounterLootResponse> =
        try {
            val id = SessionId(sessionId)
            val choice = runCatching {
                MonsterLootChoice.valueOf(request.choice.uppercase())
            }.getOrElse {
                throw EncounterRuleException("Escolha de espólio inválida.")
            }
            val resolution = randomEncounterService.resolveLoot(id, choice)
            val session = requireNotNull(repository.findById(id))
            val collected = resolution.choice == MonsterLootChoice.COLLECT
            ResponseEntity.ok(
                RandomEncounterLootResponse(
                    success = true,
                    choice = resolution.choice.name,
                    message = if (collected) "Os espólios foram guardados em seu inventário." else "Você deixou os espólios para trás.",
                    loot = resolution.encounter.loot.map { drop -> drop.toInventoryItemResponse() },
                    inventory = session.playerInventory.map { equipmentId ->
                        equipmentCatalog.find(equipmentId).toResponse(revealBonuses = true)
                    },
                    itemInventory = session.toItemInventoryResponse(),
                ),
            )
        } catch (exception: EncounterRuleException) {
            ResponseEntity.status(HttpStatus.CONFLICT).body(
                RandomEncounterLootResponse(
                    success = false,
                    message = exception.message ?: "Os espólios não puderam ser decididos.",
                ),
            )
        }

    @GetMapping("/api/session/{sessionId}/profile")
    fun playerProfile(@PathVariable sessionId: String): PlayerProfileResponse {
        val session = repository.findById(SessionId(sessionId)) ?: error("Session not found: $sessionId.")
        return session.toPlayerProfileResponse()
    }

    @PostMapping("/api/session/{sessionId}/player/attribute")
    fun increaseProfileAttribute(
        @PathVariable sessionId: String,
        @RequestBody request: AttributeIncreaseRequest,
    ): PlayerProfileResponse {
        val id = SessionId(sessionId)
        val session = repository.findById(id) ?: error("Session not found: $sessionId.")
        val attribute = PlayerAttribute.valueOf(request.attribute.uppercase())
        val updatedSession = progressionService.spendAttributePoint(session, attribute)
        repository.save(updatedSession)

        return updatedSession.toPlayerProfileResponse()
    }

    @GetMapping("/api/session/{sessionId}/journey-summary")
    fun journeySummary(@PathVariable sessionId: String): JourneySummaryResponse {
        val session = repository.findById(SessionId(sessionId)) ?: error("Session not found: $sessionId.")
        return journeyCompletionService.complete(session).toResponse()
    }

    @GetMapping("/api/adventurers/best")
    fun bestAdventurers(): List<AdventurerJourneyResponse> =
        adventurerRankingService.best().map { it.toResponse() }

    @GetMapping("/api/adventurers/recent")
    fun recentAdventurers(): List<AdventurerJourneyResponse> =
        adventurerRankingService.recent().map { it.toResponse() }

    @PostMapping("/api/session/{sessionId}/inventory/equip")
    fun equipInventoryItem(
        @PathVariable sessionId: String,
        @RequestBody request: InventoryEquipRequest,
    ): PlayerProfileResponse {
        val id = SessionId(sessionId)
        val session = repository.findById(id) ?: error("Session not found: $sessionId.")
        val updatedSession = inventoryEngine.equipStoredItem(session, EquipmentId(request.itemId))
        repository.save(updatedSession)
        return updatedSession.toPlayerProfileResponse()
    }

    @PostMapping("/api/session/{sessionId}/inventory/items/{itemId}/consume")
    fun consumeInventoryItem(
        @PathVariable sessionId: String,
        @PathVariable itemId: String,
    ): ResponseEntity<ItemConsumptionResponse> =
        try {
            val id = SessionId(sessionId)
            val session = repository.findById(id) ?: error("Session not found: $sessionId.")
            val result = consumableItemEngine.consume(session, ItemId(itemId))
            repository.save(result.updatedSession)
            ResponseEntity.ok(
                ItemConsumptionResponse(
                    success = true,
                    message = "${result.item.name} restaurou ${result.restoredHitPoints} HP.",
                    healedHitPoints = result.restoredHitPoints,
                    remainingQuantity = result.remainingQuantity,
                    profile = result.updatedSession.toPlayerProfileResponse(),
                ),
            )
        } catch (exception: ItemConsumptionRuleException) {
            ResponseEntity.status(HttpStatus.CONFLICT).body(
                ItemConsumptionResponse(
                    success = false,
                    message = exception.message ?: "O item não pôde ser consumido.",
                ),
            )
        }

    @PostMapping("/api/session/{sessionId}/npc/{npcId}/select")
    fun selectNpc(
        @PathVariable sessionId: String,
        @PathVariable npcId: String,
    ) {
        val id = SessionId(sessionId)
        val session = repository.findById(id) ?: error("Session not found: $sessionId.")
        repository.save(worldStateEngine.selectNpc(session, NpcId(npcId)))
    }

    @GetMapping("/conversation/{npcId}", produces = [MediaType.TEXT_HTML_VALUE])
    fun conversation(@PathVariable npcId: String): String =
        ConversationPage.render(npcCatalog.find(NpcId(npcId)))

    @GetMapping("/api/session/{sessionId}/npc/{npcId}/history")
    fun history(
        @PathVariable sessionId: String,
        @PathVariable npcId: String,
    ): ConversationHistoryResponse {
        val id = NpcId(npcId)
        npcCatalog.find(id)

        val session = repository.findById(SessionId(sessionId)) ?: error("Session not found: $sessionId.")
        val messages = session.memories[id]
            ?.messages
            .orEmpty()
            .map { message ->
                ConversationHistoryMessageResponse(
                    role = if (message.speaker.equals("player", ignoreCase = true)) "user" else "sentinel",
                    content = message.content,
                )
            }

        return ConversationHistoryResponse(messages)
    }

    @PostMapping("/api/session/{sessionId}/npc/{npcId}/encounter")
    fun beginMonsterEncounter(
        @PathVariable sessionId: String,
        @PathVariable npcId: String,
    ): MonsterEncounterResponse {
        val id = SessionId(sessionId)
        val result = conversationEngine.beginMonsterEncounter(id, NpcId(npcId))
            ?: return MonsterEncounterResponse(triggered = false)
        return MonsterEncounterResponse(
            triggered = true,
            conversation = ConversationResponse(
                answer = result.answer,
                sessionEnded = result.sessionEnded,
                combatSummary = result.combatSummary?.toResponse(),
                playerProgression = result.playerProgression?.toResponse(),
                journeySummary = journeySummaryFor(id, result),
            ),
        )
    }

    @GetMapping("/api/session/{sessionId}/npc/{npcId}/equipment")
    fun equipment(
        @PathVariable sessionId: String,
        @PathVariable npcId: String,
    ): EquipmentStateResponse =
        equipmentState(SessionId(sessionId), NpcId(npcId))

    @PostMapping("/api/session/{sessionId}/npc/{npcId}/talk")
    fun talk(
        @PathVariable sessionId: String,
        @PathVariable npcId: String,
        @RequestBody request: ConversationRequest,
    ): ConversationResponse {
        val id = SessionId(sessionId)
        val result = conversationEngine.handle(
            sessionId = id,
            npcId = NpcId(npcId),
            action = ConversationAction.Talk(request.message),
        )

        return ConversationResponse(
            answer = result.answer,
            sessionEnded = result.sessionEnded,
            combatSummary = result.combatSummary?.toResponse(),
            theftSummary = result.theftSummary?.toResponse(),
            playerProgression = result.playerProgression?.toResponse(),
            merchantTrade = result.merchantTrade?.toResponse(npcCatalog.find(NpcId(npcId))),
            journeySummary = journeySummaryFor(id, result),
        )
    }

    @PostMapping("/api/session/{sessionId}/npc/{npcId}/attack")
    fun attack(
        @PathVariable sessionId: String,
        @PathVariable npcId: String,
        @RequestBody request: AttackRequest,
    ): ConversationResponse {
        val id = SessionId(sessionId)
        val result = conversationEngine.handle(
            sessionId = id,
            npcId = NpcId(npcId),
            action = ConversationAction.Attack(request.flavor),
        )

        return ConversationResponse(
            answer = result.answer,
            sessionEnded = result.sessionEnded,
            combatSummary = result.combatSummary?.toResponse(),
            theftSummary = result.theftSummary?.toResponse(),
            playerProgression = result.playerProgression?.toResponse(),
            journeySummary = journeySummaryFor(id, result),
        )
    }

    @PostMapping("/api/session/{sessionId}/npc/{npcId}/steal")
    fun steal(
        @PathVariable sessionId: String,
        @PathVariable npcId: String,
        @RequestBody request: StealRequest,
    ): ConversationResponse {
        val id = SessionId(sessionId)
        val npc = NpcId(npcId)
        val result = conversationEngine.handle(
            sessionId = id,
            npcId = npc,
            action = ConversationAction.Steal(
                slot = EquipmentSlot.valueOf(request.slot),
                approach = request.message.orEmpty(),
                confirmed = request.confirmed == true,
            ),
        )

        return ConversationResponse(
            answer = result.answer,
            sessionEnded = result.sessionEnded,
            combatSummary = result.combatSummary?.toResponse(),
            theftSummary = result.theftSummary?.toResponse(),
            equipmentConfirmation = result.equipmentConfirmation?.toResponse(),
            equipment = equipmentState(id, npc),
            playerProgression = result.playerProgression?.toResponse(),
            journeySummary = journeySummaryFor(id, result),
        )
    }

    @PostMapping("/api/session/{sessionId}/npc/{npcId}/player/attribute")
    fun increaseAttribute(
        @PathVariable sessionId: String,
        @PathVariable npcId: String,
        @RequestBody request: AttributeIncreaseRequest,
    ): EquipmentStateResponse {
        val id = SessionId(sessionId)
        val npc = NpcId(npcId)
        npcCatalog.find(npc)
        val session = repository.findById(id) ?: error("Session not found: $sessionId.")
        val attribute = PlayerAttribute.valueOf(request.attribute.uppercase())
        repository.save(progressionService.spendAttributePoint(session, attribute))

        return equipmentState(id, npc)
    }

    @PostMapping("/api/session/{sessionId}/npc/{npcId}/loot")
    fun loot(
        @PathVariable sessionId: String,
        @PathVariable npcId: String,
        @RequestBody request: LootRequest,
    ): LootResponse {
        val id = SessionId(sessionId)
        val npc = NpcId(npcId)
        val session = repository.findById(id) ?: error("Session not found: $sessionId.")
        val result = lootEngine.claim(
            session = session,
            npcId = npc,
            slot = EquipmentSlot.valueOf(request.slot),
            confirmed = request.confirmed == true,
        )

        repository.save(result.updatedSession)

        return LootResponse(
            claimedItem = result.claimedItem?.toResponse(revealBonuses = true),
            equipment = equipmentState(id, npc),
            equipmentConfirmation = result.confirmation?.toResponse(),
        )
    }

    @PostMapping("/api/session/{sessionId}/npc/{npcId}/trade/offer")
    fun offerTrade(
        @PathVariable sessionId: String,
        @PathVariable npcId: String,
        @RequestBody request: MerchantOfferRequest,
    ): MerchantTradeResponse =
        executeTrade(SessionId(sessionId), NpcId(npcId), "Oferecer item") { session, merchant ->
            merchantTradeEngine.offer(
                session = session,
                merchant = merchant,
                itemId = EquipmentId(request.itemId),
                preferredSource = request.source?.let { TradeItemSource.valueOf(it) },
            )
        }

    @PostMapping("/api/session/{sessionId}/npc/{npcId}/trade/purchase/offer")
    fun offerPurchase(
        @PathVariable sessionId: String,
        @PathVariable npcId: String,
        @RequestBody request: MerchantOfferRequest,
    ): MerchantTradeResponse =
        executeTrade(SessionId(sessionId), NpcId(npcId), "Comprar item") { session, merchant ->
            merchantTradeEngine.offerPurchase(
                session = session,
                merchant = merchant,
                itemId = EquipmentId(request.itemId),
            )
        }

    @PostMapping("/api/session/{sessionId}/npc/{npcId}/trade/accept")
    fun acceptTrade(
        @PathVariable sessionId: String,
        @PathVariable npcId: String,
    ): MerchantTradeResponse =
        executeTrade(SessionId(sessionId), NpcId(npcId), "Sim") { session, merchant ->
            merchantTradeEngine.accept(session, merchant)
        }

    @PostMapping("/api/session/{sessionId}/npc/{npcId}/trade/decline")
    fun declineTrade(
        @PathVariable sessionId: String,
        @PathVariable npcId: String,
    ): MerchantTradeResponse =
        executeTrade(SessionId(sessionId), NpcId(npcId), "Recusar proposta") { session, merchant ->
            merchantTradeEngine.decline(session, merchant)
        }

    private fun executeTrade(
        sessionId: SessionId,
        npcId: NpcId,
        playerMessage: String,
        operation: (GameSession, NpcDefinition) -> MerchantTradeResult,
    ): MerchantTradeResponse {
        val session = repository.findById(sessionId) ?: error("Session not found: ${sessionId.value}.")
        val merchant = npcCatalog.find(npcId)
        val result = operation(session, merchant)
        val itemName = result.offer?.let { equipmentCatalog.find(it.itemId).name }
        val recordedPlayerMessage = when {
            playerMessage == "Oferecer item" && itemName != null -> "Oferecer $itemName"
            playerMessage == "Comprar item" && itemName != null -> "Perguntar o preco de $itemName"
            else -> playerMessage
        }
        val updated = result.updatedSession
            .let { worldStateEngine.appendMemory(it, npcId, MemoryMessage("player", recordedPlayerMessage)) }
            .let { worldStateEngine.appendMemory(it, npcId, MemoryMessage(merchant.name, result.message)) }
        repository.save(updated)
        return MerchantTradeResponse(
            trade = result.copy(updatedSession = updated).toResponse(merchant),
            equipment = equipmentState(sessionId, npcId),
        )
    }

    private fun CombatSummary.toResponse(): CombatSummaryResponse =
        CombatSummaryResponse(
            damageDealt = damageDealt,
            damageTaken = damageTaken,
            playerLife = playerLife,
            npcLife = npcLife,
            experienceGained = experienceGained,
            levelsGained = levelsGained,
            playerAttackDodged = playerAttackDodged,
            npcCounterattackDodged = npcCounterattackDodged,
            npcDied = npcDied,
            playerDied = playerDied,
        )

    private fun TheftSummary.toResponse(): TheftSummaryResponse =
        TheftSummaryResponse(
            success = success,
            slot = slot.name,
            stolenItem = stolenItem?.toResponse(revealBonuses = true),
            damageTaken = damageTaken,
            playerLife = playerLife,
            playerDied = playerDied,
        )

    private fun EquipmentTransferConfirmation.toResponse(): EquipmentTransferConfirmationResponse =
        EquipmentTransferConfirmationResponse(
            slot = slot.name,
            currentItem = currentItem.toResponse(revealBonuses = true),
            incomingItem = incomingItem.toResponse(revealBonuses = true),
        )

    private fun equipmentState(sessionId: SessionId, npcId: NpcId): EquipmentStateResponse {
        val npc = npcCatalog.find(npcId)
        val session = repository.findById(sessionId) ?: error("Session not found: ${sessionId.value}.")
        val player = session.player ?: error("Session has no player: ${sessionId.value}.")
        val effectiveAttributes = equipmentCatalog.effectiveAttributes(player.attributes, session.playerEquipment)

        return EquipmentStateResponse(
            npc = session.npcEquipment[npcId].orEmptySlots(
                revealBonuses = false,
                brokenItems = session.brokenNpcEquipment[npcId].orEmpty(),
            ),
            player = session.playerEquipment.toSlots(revealBonuses = true),
            inventory = session.playerInventory.map { equipmentId ->
                equipmentCatalog.find(equipmentId).toResponse(revealBonuses = true)
            },
            itemInventory = session.toItemInventoryResponse(),
            playerName = player.name,
            playerAvatar = player.avatar.imagePath,
            playerStatus = PlayerStatusResponse(
                life = player.life.value,
                maxLife = player.maxLife.value,
                attack = effectiveAttributes.attack,
                defense = effectiveAttributes.defense,
                agility = effectiveAttributes.agility,
                wisdom = effectiveAttributes.wisdom,
            ),
            playerProgression = progressionService.snapshot(session.progression).toResponse(),
            npcAttention = session.npcAttention[npcId] ?: 0,
            npcDead = session.npcs[npcId]?.status == NpcStatus.DEAD,
            goldCoins = session.goldCoins.value,
            merchant = npc.kind == NpcKind.MERCHANT,
            merchantInventory = session.merchantInventories[npcId].orEmpty().map { equipmentId ->
                equipmentCatalog.find(equipmentId).toResponse(revealBonuses = true)
            },
            pendingTradeOffer = session.pendingTradeOffer
                ?.takeIf { it.merchantId == npcId && session.npcs[npcId]?.status == NpcStatus.ALIVE }
                ?.toResponse(npc, session.goldCoins.value),
        )
    }

    private fun GameSession.toPlayerProfileResponse(): PlayerProfileResponse {
        val player = requireNotNull(player)
        val attributes = equipmentCatalog.effectiveAttributes(player.attributes, playerEquipment)

        return PlayerProfileResponse(
            name = player.name,
            avatar = player.avatar.imagePath,
            status = PlayerStatusResponse(
                life = player.life.value,
                maxLife = player.maxLife.value,
                attack = attributes.attack,
                defense = attributes.defense,
                agility = attributes.agility,
                wisdom = attributes.wisdom,
            ),
            progression = progressionService.snapshot(progression).toResponse(),
            equipment = playerEquipment.toSlots(revealBonuses = true),
            inventory = playerInventory.map { equipmentId ->
                equipmentCatalog.find(equipmentId).toResponse(revealBonuses = true)
            },
            itemInventory = toItemInventoryResponse(),
            goldCoins = goldCoins.value,
            citizenship = citizenship?.name,
        )
    }

    private fun journeySummaryFor(sessionId: SessionId, result: ConversationResult): JourneySummaryResponse? {
        val playerDied = result.combatSummary?.playerDied == true || result.theftSummary?.playerDied == true
        if (!playerDied) return null

        val session = repository.findById(sessionId) ?: error("Session not found: ${sessionId.value}.")
        return journeyCompletionService.complete(session).toResponse()
    }

    private fun AdventurerJourneyRecord.toResponse(): AdventurerJourneyResponse =
        AdventurerJourneyResponse(
            journeyId = journeyId,
            name = name,
            avatar = avatar,
            level = level,
            experience = experience,
            journeyScore = journeyScore,
            gold = gold,
            journeyEndedAt = journeyEndedAt,
        )

    private fun JourneySummary.toResponse(): JourneySummaryResponse =
        JourneySummaryResponse(
            name = playerName,
            avatar = avatar,
            status = PlayerStatusResponse(
                life = life,
                maxLife = maxLife,
                attack = attack,
                defense = defense,
                agility = agility,
                wisdom = wisdom,
            ),
            progression = progression.toResponse(),
            goldCoins = goldCoins,
            defeatedNpcs = defeatedNpcs,
            equippedItems = equippedItems,
            equipment = equipment.toSlots(revealBonuses = true),
            storedItems = storedItems,
            score = score,
            citizenship = citizenship,
        )

    private fun MerchantTradeResult.toResponse(merchant: NpcDefinition): MerchantTradeStateResponse =
        MerchantTradeStateResponse(
            status = status.name,
            message = message,
            goldCoins = updatedSession.goldCoins.value,
            offer = offer?.toResponse(merchant, updatedSession.goldCoins.value),
        )

    private fun MerchantTradeSummary.toResponse(merchant: NpcDefinition): MerchantTradeStateResponse =
        MerchantTradeStateResponse(
            status = status.name,
            message = message,
            goldCoins = goldCoins,
            offer = offer?.toResponse(merchant, goldCoins),
        )

    private fun PendingTradeOffer.toResponse(
        merchant: NpcDefinition,
        playerGoldCoins: Int,
    ): MerchantTradeOfferResponse =
        MerchantTradeOfferResponse(
            item = equipmentCatalog.find(itemId).toResponse(revealBonuses = true),
            direction = direction.name,
            source = source.name,
            slot = slot.name,
            goldValue = goldValue,
            merchantName = merchant.name,
            canAfford = direction != TradeDirection.BUY_FROM_MERCHANT || playerGoldCoins >= goldValue,
        )

    private fun PlayerProgressionSnapshot.toResponse(): PlayerProgressionResponse =
        PlayerProgressionResponse(
            level = level,
            experience = experience,
            currentLevelExperience = currentLevelExperience,
            nextLevelExperience = nextLevelExperience,
            experienceIntoLevel = experienceIntoLevel,
            experienceToNextLevel = experienceToNextLevel,
            progressPercent = progressPercent,
            unspentAttributePoints = unspentAttributePoints,
            maxLevel = maxLevel,
        )

    private fun RandomEncounterSnapshot.toResponse(): RandomEncounterCombatResponse =
        RandomEncounterCombatResponse(
            monsterId = monster.id.value,
            monsterName = monster.name,
            description = monster.description,
            avatar = monster.avatar,
            combatImage = monster.combatImage,
            region = region.title,
            playerName = playerName,
            playerAvatar = playerAvatar,
            playerLife = playerLife.value,
            playerMaxLife = playerMaxLife.value,
            monsterLife = monsterLife.value,
            monsterMaxLife = monsterMaxLife.value,
            experienceReward = monster.experienceReward,
            fleeChancePercent = (monster.fleeChance * 100).toInt(),
            outcome = outcome.name,
            experienceGained = experienceGained,
            levelsGained = levelsGained,
            loot = loot.map { drop -> drop.toInventoryItemResponse() },
            log = log.map { entry ->
                RandomEncounterLogResponse(entry.message, entry.tone.name)
            },
        )

    private fun randomEncounterResponse(
        sessionId: SessionId,
        encounter: RandomEncounterSnapshot?,
        cooldownRemainingMillis: Long = 0,
    ): RandomEncounterResponse {
        val session = repository.findById(sessionId)
        val endedSession = session?.takeIf { it.lifecycle == SessionLifecycle.ENDED }
        val journeySummary = if (encounter?.outcome == EncounterOutcome.DEFEAT || (encounter == null && endedSession != null)) {
            journeyCompletionService.complete(requireNotNull(endedSession)).toResponse()
        } else {
            null
        }
        return RandomEncounterResponse(
            triggered = encounter != null,
            cooldownRemainingMillis = cooldownRemainingMillis,
            encounter = encounter?.toResponse(),
            playerProgression = session?.let { progressionService.snapshot(it.progression).toResponse() },
            inventory = session?.playerInventory.orEmpty().map { equipmentId ->
                equipmentCatalog.find(equipmentId).toResponse(revealBonuses = true)
            },
            itemInventory = session?.toItemInventoryResponse().orEmpty(),
            journeySummary = journeySummary,
        )
    }

    private fun houseAction(
        sessionId: SessionId,
        houseId: HouseId,
        operation: (SessionId) -> HouseOperation,
    ): ResponseEntity<HouseActionResponse> =
        try {
            val result = operation(sessionId)
            ResponseEntity.ok(
                HouseActionResponse(
                    success = true,
                    changed = result.changed,
                    message = result.message,
                    house = result.status.toResponse(),
                ),
            )
        } catch (exception: HouseRuleException) {
            val state = runCatching { houseService.status(sessionId, houseId).toResponse() }.getOrNull()
            ResponseEntity.status(HttpStatus.CONFLICT).body(
                HouseActionResponse(
                    success = false,
                    changed = false,
                    message = exception.message ?: "A operação não pôde ser concluída.",
                    house = state,
                ),
            )
        }

    private fun HouseStatus.toResponse(): HouseStateResponse {
        val owned = session.ownedHouse?.takeIf { it.id == house.id && it.ownerPlayerId == session.id.value }
        val currentStage = owned?.currentStage ?: HouseStage.STAGE_1
        val nextStage = currentStage.next()
        val resourceBalances = ResourceType.entries.map { type ->
            HouseResourceResponse(type.name, type.displayName, session.resources[type] ?: 0)
        }
        val nextUpgrade = nextStage?.let { target ->
            val requirements = house.upgradeRequirements.getValue(target)
            HouseUpgradeResponse(
                targetStage = target.value,
                requirements = requirements.map { requirement ->
                    HouseResourceResponse(
                        resourceType = requirement.resourceType.name,
                        name = requirement.resourceType.displayName,
                        quantity = requirement.quantity,
                    )
                },
                canAfford = requirements.all { requirement ->
                    (session.resources[requirement.resourceType] ?: 0) >= requirement.quantity
                },
            )
        }
        val purchaseBlockReason = when {
            owned != null -> "Esta casa já pertence a você."
            session.ownedHouse != null -> "Você já possui uma residência."
            !house.available -> "Esta propriedade não está disponível."
            session.goldCoins.value < house.purchasePrice -> "Saldo insuficiente."
            else -> null
        }

        return HouseStateResponse(
            id = house.id.value,
            name = house.name,
            subregionId = house.subregion.slug,
            subregion = house.subregion.title,
            location = house.location,
            purchasePrice = house.purchasePrice,
            available = house.available,
            ownedByPlayer = owned != null,
            accessible = owned != null,
            canPurchase = purchaseBlockReason == null,
            purchaseBlockReason = purchaseBlockReason,
            currentStage = currentStage.value,
            stageImage = house.stageImages.getValue(currentStage),
            citizenship = session.citizenship?.name,
            goldCoins = session.goldCoins.value,
            resources = resourceBalances,
            nextUpgrade = nextUpgrade,
        )
    }

    private fun ChestStatus.toResponse(): ChestStateResponse =
        ChestStateResponse(
            id = chest.id.value,
            name = chest.name,
            regionId = chest.region.slug,
            region = chest.region.title,
            opened = opened,
        )

    private fun EquipmentLoadout?.orEmptySlots(
        revealBonuses: Boolean,
        brokenItems: Map<EquipmentSlot, EquipmentId> = emptyMap(),
    ): List<EquipmentSlotResponse> =
        (this ?: EquipmentLoadout()).toSlots(revealBonuses, brokenItems)

    private fun EquipmentLoadout.toSlots(
        revealBonuses: Boolean,
        brokenItems: Map<EquipmentSlot, EquipmentId> = emptyMap(),
    ): List<EquipmentSlotResponse> =
        EquipmentSlot.entries.map { slot ->
            val brokenItem = brokenItems[slot]
            val item = (get(slot) ?: brokenItem)
                ?.let(equipmentCatalog::find)
                ?.toResponse(revealBonuses)

            EquipmentSlotResponse(slot = slot.name, item = item, broken = brokenItem != null)
        }

    private fun EquipmentDefinition.toResponse(revealBonuses: Boolean): EquipmentItemResponse =
        EquipmentItemResponse(
            id = id.value,
            name = name,
            slot = slot.name,
            category = category.name,
            rarity = rarity.name,
            description = description,
            icon = icon,
            attackBonus = attackBonus.takeIf { revealBonuses },
            defenseBonus = defenseBonus.takeIf { revealBonuses },
            agilityBonus = agilityBonus.takeIf { revealBonuses },
        )

    private fun GameSession.toItemInventoryResponse(): List<InventoryItemResponse> =
        playerItems.entries
            .sortedBy { (itemId, _) -> itemCatalog.find(itemId).name }
            .map { (itemId, quantity) -> itemCatalog.find(itemId).toInventoryItemResponse(quantity) }

    private fun MonsterLootDrop.toInventoryItemResponse(): InventoryItemResponse =
        when (kind) {
            MonsterLootKind.ITEM -> itemCatalog.find(ItemId(itemId)).toInventoryItemResponse(quantity)
            MonsterLootKind.EQUIPMENT -> equipmentCatalog.find(EquipmentId(itemId)).toInventoryItemResponse(quantity)
        }

    private fun ItemDefinition.toInventoryItemResponse(quantity: Int): InventoryItemResponse =
        InventoryItemResponse(
            id = id.value,
            name = name,
            category = category.name,
            rarity = rarity.name,
            description = description,
            icon = icon,
            quantity = quantity,
            equippable = false,
            goldValue = goldValue,
            consumable = healing != null,
            minHealing = healing?.minHitPoints,
            maxHealing = healing?.maxHitPoints,
        )

    private fun EquipmentDefinition.toInventoryItemResponse(quantity: Int): InventoryItemResponse =
        InventoryItemResponse(
            id = id.value,
            name = name,
            category = category.name,
            rarity = rarity.name,
            description = description,
            icon = icon,
            quantity = quantity,
            equippable = true,
            slot = slot.name,
            attackBonus = attackBonus,
            defenseBonus = defenseBonus,
            agilityBonus = agilityBonus,
            goldValue = goldValue,
        )
}
