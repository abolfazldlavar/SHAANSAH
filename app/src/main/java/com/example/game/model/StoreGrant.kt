package com.example.game.model

data class StoreGrant(
    val purchaseId: String = "",
    val gold: Int = 0,
    val wood: Int = 0,
    val stone: Int = 0,
    val iron: Int = 0,
    val food: Int = 0,
    val swordsmen: Int = 0,
    val archers: Int = 0,
    val weaponLevels: Int = 0
)
