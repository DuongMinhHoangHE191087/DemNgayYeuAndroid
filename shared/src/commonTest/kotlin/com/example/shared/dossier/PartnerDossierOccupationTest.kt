package com.example.shared.dossier

import com.example.shared.sync.DossierMergePolicy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class PartnerDossierOccupationTest {

    @Test
    fun oldJsonWithoutOccupationKey_decodesToEmpty() {
        val decoded = PartnerDossierJson.decodeOrNull("""{"scopeId":"u1","nickname":"Bé"}""")
        assertNotNull(decoded)
        assertEquals("", decoded.occupation)
    }

    @Test
    fun occupation_roundTripsThroughJson() {
        val encoded = PartnerDossierJson.encode(PartnerDossier(scopeId = "u1", occupation = "nurse"))
        assertEquals("nurse", PartnerDossierJson.decodeOrDefault(encoded).occupation)
    }

    @Test
    fun merge_keepsNewerSnapshotsOccupation() {
        val older = PartnerDossier(scopeId = "u1", occupation = "teacher", updatedAtEpochMs = 100L)
        val newer = PartnerDossier(scopeId = "u1", occupation = "nurse", updatedAtEpochMs = 200L)

        assertEquals("nurse", DossierMergePolicy.merge(local = older, remote = newer).occupation)
        assertEquals("nurse", DossierMergePolicy.merge(local = newer, remote = older).occupation)
    }
}
