package com.adamixeraiop.android.eclipsehome

import com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel
import com.adamixeraiop.android.eclipsehome.data.model.UserPreferencesDoc
import com.adamixeraiop.android.eclipsehome.data.remote.EclipseCloudRepository
import com.adamixeraiop.android.eclipsehome.data.remote.reconcileRemotePreferencesDoc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AiModelSelectionPersistenceTest {

    @Test
    fun `every EclipseAiModel id is allowlisted in cloud repository and firestore rules`() {
        val rulesFile = listOf(
            File("../firestore.rules"),
            File("firestore.rules")
        ).firstOrNull { it.exists() } ?: error("Could not locate firestore.rules")
        val rulesText = rulesFile.readText()

        val prefLine = rulesText.lineSequence()
            .firstOrNull { "data.selectedAiModel in [" in it }
            ?: error("Missing selectedAiModel rule")
        val threadLine = rulesText.lineSequence()
            .firstOrNull { "data.modelId in [" in it }
            ?: error("Missing modelId rule")

        for (model in EclipseAiModel.entries) {
            assertTrue(
                "Model ${model.id} missing from VALID_CLOUD_MODEL_IDS",
                model.id in EclipseCloudRepository.VALID_CLOUD_MODEL_IDS
            )
            assertTrue(
                "Model ${model.id} missing from firestore.rules selectedAiModel allowlist",
                "'${model.id}'" in prefLine
            )
            assertTrue(
                "Model ${model.id} missing from firestore.rules modelId allowlist",
                "'${model.id}'" in threadLine
            )
        }
    }

    @Test
    fun `stale uranium cloud snapshot cannot overwrite dirty local model selection`() {
        val local = UserPreferencesDoc(
            userId = "user_1",
            selectedAiModel = EclipseAiModel.HYDROGEN.id,
            themeMode = "DARK"
        )
        val staleCloud = UserPreferencesDoc(
            userId = "user_1",
            selectedAiModel = EclipseAiModel.URANIUM.id,
            themeMode = "LIGHT"
        )

        val reconciledDirty = reconcileRemotePreferencesDoc(
            userId = "user_1",
            remote = staleCloud,
            currentLocal = local,
            localModelDirty = true
        )
        assertEquals(EclipseAiModel.HYDROGEN.id, reconciledDirty.selectedAiModel)
        assertEquals("LIGHT", reconciledDirty.themeMode)

        val reconciledHpsDirty = reconcileRemotePreferencesDoc(
            userId = "user_1",
            remote = staleCloud,
            currentLocal = local.copy(selectedAiModel = EclipseAiModel.HPS_4_5.id),
            localModelDirty = true
        )
        assertEquals(EclipseAiModel.HPS_4_5.id, reconciledHpsDirty.selectedAiModel)

        val reconciledSynced = reconcileRemotePreferencesDoc(
            userId = "user_1",
            remote = staleCloud,
            currentLocal = local,
            localModelDirty = false
        )
        assertEquals(EclipseAiModel.URANIUM.id, reconciledSynced.selectedAiModel)
    }

    @Test
    fun `fromId restores every EclipseAiModel including hps_4_5 without falling back to uranium`() {
        for (model in EclipseAiModel.entries) {
            assertEquals(model, EclipseAiModel.fromId(model.id))
        }
        assertEquals(EclipseAiModel.LIGHT_3_5, EclipseAiModel.fromId("light_5_5"))
    }
}
