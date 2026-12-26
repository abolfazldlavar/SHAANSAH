package com.example.data

import kotlinx.coroutines.flow.Flow

class SaveRepository(private val dao: SaveSlotDao) {
    val allSlots: Flow<List<SaveSlotEntity>> = dao.observeAllSlots()

    suspend fun getSlot(slotId: Int): SaveSlotEntity? = dao.getSlot(slotId)

    suspend fun getLatestSlot(): SaveSlotEntity? = dao.getLatestSlot()

    suspend fun saveSlot(slot: SaveSlotEntity) = dao.upsertSlot(slot)

    suspend fun deleteSlot(slotId: Int) = dao.deleteSlot(slotId)
}
