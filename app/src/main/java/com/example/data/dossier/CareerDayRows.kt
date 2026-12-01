package com.example.data.dossier

import com.example.data.db.InLoveDao
import com.example.data.model.AnniversaryDateEntity
import com.example.shared.calendar.CareerDayCatalog
import java.util.Locale
import java.util.UUID

/** Row type of the derived occupation anniversary rows (shared by CareerDayRows, the repository and the reconciler). */
const val CAREER_TYPE = "CAREER"

/** [removedIds] lists only soft-deletes that were committed before the epoch fence (if any) tripped. */
data class CareerSyncResult(val removedIds: List<Long>, val changed: Boolean)

/**
 * Keeps the local CAREER anniversary rows in step with the user's occupation.
 * Rows are local-only (no outbox). Identity = type "CAREER" + description "career:<dayKey>".
 *
 * Before every write [currentEpoch] must still equal [expectedEpoch]; otherwise we stop and
 * report what was already committed. Check and write are not atomic (residual risk R11,
 * closed by the T5b drain).
 */
object CareerDayRows {
  private const val PREFIX = "career:"

  suspend fun sync(
    dao: InLoveDao,
    occupation: String,
    region: String,
    nickname: String,
    isEnglish: Boolean,
    year: Int,
    expectedEpoch: Long,
    currentEpoch: () -> Long,
  ): CareerSyncResult {
    val wanted = CareerDayCatalog.daysFor(occupation, region)
    val existing = dao.getAnniversaryDatesList()
      .filter { it.type == CAREER_TYPE && it.description.startsWith(PREFIX) }
    // Oldest row per key wins (it may carry the user's mute); a duplicate left by two racing writers is dropped below.
    val byKey = existing.sortedBy { it.id }.distinctBy { it.description }.associateBy { it.description }
    val keptIds = byKey.values.mapTo(HashSet()) { it.id }
    val removed = mutableListOf<Long>()
    var changed = false
    fun open() = currentEpoch() == expectedEpoch

    for (day in wanted) {
      val title = buildTitle(day.emoji, if (isEnglish) day.titleEn else day.titleVi, nickname)
      val row = byKey[PREFIX + day.key]
      if (row == null) {
        if (!open()) return CareerSyncResult(removed, changed)
        dao.insertAnniversaryDate(
          AnniversaryDateEntity(
            title = title,
            dateText = String.format(Locale.ROOT, "%02d/%02d/%d", day.day, day.month, year),
            type = CAREER_TYPE,
            description = PREFIX + day.key,
            isAnnual = true,
            notificationEnabled = true,
            reminderDaysBefore = 1,
            relationshipId = null,
            syncId = UUID.randomUUID().toString(),
            updatedAt = System.currentTimeMillis(),
            pendingSync = false,
          ),
        )
        changed = true
      } else if (row.title != title) {
        if (!open()) return CareerSyncResult(removed, changed)
        // Targeted write: a whole-entity update would re-enable a reminder muted after the rows were read.
        if (dao.updateCareerTitle(row.id, title, System.currentTimeMillis()) > 0) changed = true
      }
    }

    val wantedKeys = wanted.map { PREFIX + it.key }.toSet()
    for (row in existing) {
      if (row.description in wantedKeys && row.id in keptIds) continue
      if (!open()) return CareerSyncResult(removed, changed)
      dao.softDeleteAnniversaryDateById(row.id, System.currentTimeMillis())
      removed += row.id
      changed = true
    }
    return CareerSyncResult(removed, changed)
  }

  private fun buildTitle(emoji: String, name: String, nickname: String): String =
    if (nickname.isBlank()) "$emoji $name" else "$emoji $name - ${nickname.trim()}"
}
