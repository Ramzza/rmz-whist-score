package hu.rmz.whistscore.ui

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import hu.rmz.whistscore.MainActivity
import hu.rmz.whistscore.WhistApp
import hu.rmz.whistscore.model.GameStatus
import hu.rmz.whistscore.model.Phase
import hu.rmz.whistscore.model.Scoring
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A valódi képernyők végigjárása Robolectricen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
class AppFlowTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val app get() = (rule.activity.application as WhistApp).state

    private fun button(text: String): SemanticsNodeInteraction =
        rule.onNode(hasText(text) and hasClickAction())

    private fun tap(text: String) {
        val n = button(text)
        runCatching { n.performScrollTo() }
        n.performClick()
        rule.waitForIdle()
    }

    private fun tapNth(text: String, index: Int) {
        val n = rule.onAllNodes(hasText(text) and hasClickAction())[index]
        runCatching { n.performScrollTo() }
        n.performClick()
        rule.waitForIdle()
    }

    private fun tapDesc(desc: String) {
        val n = rule.onNodeWithContentDescription(desc)
        runCatching { n.performScrollTo() }
        n.performClick()
        rule.waitForIdle()
    }

    @Test
    fun playRoundWithButtonsUndoRedoAndPause() {
        tap("Új játék")
        listOf("Jani", "Laci", "Bela", "Bandi").forEachIndexed { i, n -> rule.onAllNodes(hasSetTextAction())[i].performTextInput(n) }
        tap("Játék indítása")
        rule.onNodeWithText("1. kör · 1 lap").assertExists()
        rule.onNodeWithText("Jani tippel").assertExists()

        // Jani, Laci, Bela 0-t tippel; Bandi (osztó) nem mondhat 1-et.
        repeat(3) { tapDesc("Tipp 0") }
        rule.onNodeWithText("Bandi tippel").assertExists()
        rule.onNodeWithContentDescription("Tipp 1").assertIsNotEnabled()
        tapDesc("Tipp 0")
        rule.onNodeWithText("Alá licit: −1").assertExists()

        tap("Kör vége: eredmény beírása")
        rule.onNodeWithText("Ki bukott?").assertExists()
        // Laci bukott: az eltérés (+1) a hiányzó ütésből automatikusan kitöltődik.
        tapNth("Bukott", 1)
        rule.onNodeWithText("Rendben: az ütések összege 1.").assertExists()
        tap("Kör rögzítése")
        rule.onNodeWithText("2. kör · 1 lap").assertExists()

        val g = app.session!!.game
        val st = Scoring.standings(g)
        val score = g.players.associate { it.name to st.total(it.id) }
        assertEquals(mapOf("Jani" to 5, "Laci" to -1, "Bela" to 5, "Bandi" to 5), score)

        // Visszavonás → vissza az eredmény beírásához; újra → 2. kör.
        tapDesc("Visszavonás")
        assertEquals(Phase.RESULTS, app.session!!.game.draft!!.phase)
        tapDesc("Újra")
        rule.onNodeWithText("2. kör · 1 lap").assertExists()

        tap("Pontok")
        tap("Pontozólap")
        rule.onNodeWithText("Össz.").assertExists()
        tap("Körök")
        rule.onNodeWithText("1. kör · 1 lap").assertExists()

        tapDesc("Menü")
        tap("Játék szüneteltetése")
        assertEquals(Screen.Home, app.screen)
        rule.onNodeWithText("FOLYTATHATÓ JÁTÉKOK").assertExists()
        assertEquals(GameStatus.PAUSED, app.games.single().status)

        // Folytatás az előzményekből.
        tap("Előzmények")
        tap("Jani · Laci · Bela · Bandi")
        rule.onNodeWithText("2. kör · 1 lap").assertExists()
        assertEquals(GameStatus.ACTIVE, app.session!!.game.status)
    }

    @Test
    fun importExportRoundTrip() {
        tap("Új játék")
        tap("+ 5. játékos hozzáadása")
        listOf("A", "B", "C", "D", "E").forEachIndexed { i, n -> rule.onAllNodes(hasSetTextAction())[i].performTextInput(n) }
        tap("Játék indítása")
        rule.onNodeWithText("Legkisebb").assertExists()
        assertEquals(27, app.session!!.game.totalRounds)
        val id = app.session!!.game.id
        val json = app.exportJson(listOf(id))
        app.delete(setOf(id))
        val report = app.importTexts(listOf(json, "nem json"))
        assertEquals(1, report.added)
        assertEquals(1, report.failed)
        assertEquals(true, app.games.single().imported)
    }
}
