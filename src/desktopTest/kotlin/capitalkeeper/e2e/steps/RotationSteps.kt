package capitalkeeper.e2e.steps

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import io.cucumber.java.en.Then
import io.cucumber.java.en.When

@OptIn(ExperimentalTestApi::class)
class RotationSteps {
    private var panelOrigin: Offset? = null
    private var panelSize: Size? = null

    @When("the rotation funds are on the watch list with prices")
    fun theRotationFundsAreOnTheWatchListWithPrices() {
        AppSession.use {
            onNodeWithContentDescription("Expand").performClick()
        }
        listOf("QQQ", "SPY", "IWM", "RSP", "DIA", "VIX", "GLD", "TLT", "UUP", "SH", "PSQ", "BOXX").forEach { symbol ->
            addFund(symbol)
            updateFund(symbol)
        }
    }

    @When("the user opens the rotation panel")
    fun theUserOpensTheRotationPanel() {
        AppSession.use {
            onNodeWithContentDescription("Open rotation").performClick()
        }
    }

    @When("the user evaluates the session")
    fun theUserEvaluatesTheSession() {
        AppSession.use {
            onNodeWithContentDescription("Evaluate session").performClick()
            waitUntil(timeoutMillis = 20_000) {
                val evaluating = onAllNodesWithText("Checking today", substring = true).fetchSemanticsNodes().isNotEmpty()
                val ready = onAllNodesWithText("Should be", substring = true).fetchSemanticsNodes().isNotEmpty()
                !evaluating && ready
            }
        }
    }

    @When("the user sets the rotation session to {string}")
    fun theUserSetsTheRotationSessionTo(session: String) {
        AppSession.use {
            onNodeWithContentDescription("Session").performTextReplacement(session)
        }
    }

    @When("the user sets the trend sessions to {string}")
    fun theUserSetsTheTrendSessionsTo(sessions: String) {
        AppSession.use {
            onNodeWithContentDescription("Trend sessions").performTextReplacement(sessions)
        }
    }

    @When("the user sets the target percent to {string}")
    fun theUserSetsTheTargetPercentTo(percent: String) {
        AppSession.use {
            onNodeWithContentDescription("Target percent").performTextReplacement(percent)
        }
    }

    @When("the user sets the cash hurdle to {string}")
    fun theUserSetsTheCashHurdleTo(percent: String) {
        AppSession.use {
            onNodeWithContentDescription("Cash hurdle").performTextReplacement(percent)
        }
    }

    @When("the user sets the cooldown sessions to {string}")
    fun theUserSetsTheCooldownSessionsTo(sessions: String) {
        AppSession.use {
            onNodeWithContentDescription("Cooldown sessions").performTextReplacement(sessions)
        }
    }

    @When("the user sets the consecutive closes to {string}")
    fun theUserSetsTheConsecutiveClosesTo(closes: String) {
        AppSession.use {
            onNodeWithContentDescription("Consecutive closes").performTextReplacement(closes)
        }
    }

    @When("the account holds nothing")
    fun theAccountHoldsNothing() {
        System.clearProperty(ACCOUNT_POSITIONS)
    }

    @When("the user chooses automated mode")
    fun theUserChoosesAutomatedMode() {
        AppSession.use {
            onNodeWithContentDescription("Use automated mode").performClick()
        }
    }

    @Then("the ACS panel should float inside the canvas")
    fun theAcsPanelShouldFloatInsideTheCanvas() {
        AppSession.use {
            assertRotationFloatsInsideCanvas()
        }
    }

    @When("the user drags the ACS panel")
    fun theUserDragsTheAcsPanel() {
        AppSession.use {
            panelOrigin = onNodeWithTag("rotation-panel").fetchSemanticsNode().boundsInRoot.topLeft
            onNodeWithContentDescription("ACS title").performTouchInput {
                down(center)
                moveBy(Offset(-120f, 80f))
                up()
            }
        }
    }

    @Then("the ACS panel should sit further down the canvas")
    fun theAcsPanelShouldSitFurtherDownTheCanvas() {
        val origin = checkNotNull(panelOrigin)
        AppSession.use {
            val panel = onNodeWithTag("rotation-panel").fetchSemanticsNode().boundsInRoot
            check(panel.left < origin.x - 40f) {
                "panel left ${panel.left} did not move back from ${origin.x}"
            }
            check(panel.top > origin.y + 40f) {
                "panel top ${panel.top} did not move past ${origin.y}"
            }
            assertRotationFloatsInsideCanvas()
        }
    }

    @When("the user enlarges the ACS panel")
    fun theUserEnlargesTheAcsPanel() {
        AppSession.use {
            panelSize = onNodeWithTag("rotation-panel").fetchSemanticsNode().boundsInRoot.size
            onNodeWithContentDescription("Resize rotation").performTouchInput {
                down(center)
                moveBy(Offset(40f, 80f))
                up()
            }
        }
    }

    @Then("the ACS panel should be wider and taller")
    fun theAcsPanelShouldBeWiderAndTaller() {
        val origin = checkNotNull(panelSize)
        AppSession.use {
            val panel = onNodeWithTag("rotation-panel").fetchSemanticsNode().boundsInRoot
            check(panel.width > origin.width + 24f) {
                "panel width ${panel.width} did not grow past ${origin.width}"
            }
            check(panel.height > origin.height + 40f) {
                "panel height ${panel.height} did not grow past ${origin.height}"
            }
        }
    }

    @Then("the ACS panel should stay on the canvas")
    fun theAcsPanelShouldStayOnTheCanvas() {
        AppSession.use {
            val canvas = onNodeWithTag("canvas").fetchSemanticsNode().boundsInRoot
            val panel = onNodeWithTag("rotation-panel").fetchSemanticsNode().boundsInRoot
            check(panel.left >= canvas.left - 1f) { "left ${panel.left}" }
            check(panel.top >= canvas.top - 1f) { "top ${panel.top}" }
            check(panel.right <= canvas.right + 1f) { "right ${panel.right}" }
            check(panel.bottom <= canvas.bottom + 1f) { "bottom ${panel.bottom}" }
        }
    }

    @When("the user collapses the ACS panel")
    fun theUserCollapsesTheAcsPanel() {
        AppSession.use {
            onNodeWithContentDescription("Collapse rotation").performClick()
        }
    }

    @Then("the ACS panel should be collapsed on the canvas")
    fun theAcsPanelShouldBeCollapsedOnTheCanvas() {
        AppSession.use {
            onNodeWithTag("rotation-panel").assertIsDisplayed()
            onNodeWithText("Check today").assertDoesNotExist()
            val canvas = onNodeWithTag("canvas").fetchSemanticsNode().boundsInRoot
            val panel = onNodeWithTag("rotation-panel").fetchSemanticsNode().boundsInRoot
            check(panel.height < canvas.height / 2f) {
                "collapsed panel height ${panel.height} is not shorter than the canvas"
            }
            check(panel.right < canvas.right && panel.bottom < canvas.bottom) {
                "collapsed panel still fills the canvas"
            }
        }
    }

    @When("the user expands the ACS panel")
    fun theUserExpandsTheAcsPanel() {
        AppSession.use {
            onNodeWithContentDescription("Expand rotation").performClick()
        }
    }

    @Then("the ACS panel should fill the canvas")
    fun theAcsPanelShouldFillTheCanvas() {
        AppSession.use {
            onNodeWithText("Check today").assertIsDisplayed()
            val canvas = onNodeWithTag("canvas").fetchSemanticsNode().boundsInRoot
            val panel = onNodeWithTag("rotation-panel").fetchSemanticsNode().boundsInRoot
            check(kotlin.math.abs(panel.left - canvas.left) < 1f) { "left ${panel.left}" }
            check(kotlin.math.abs(panel.top - canvas.top) < 1f) { "top ${panel.top}" }
            check(kotlin.math.abs(panel.right - canvas.right) < 1f) { "right ${panel.right}" }
            check(kotlin.math.abs(panel.bottom - canvas.bottom) < 1f) { "bottom ${panel.bottom}" }
        }
    }

    @When("the user restores the ACS panel")
    fun theUserRestoresTheAcsPanel() {
        AppSession.use {
            onNodeWithContentDescription("Restore rotation").performClick()
        }
    }

    @When("the account holds {int} of {string} at {double}")
    fun theAccountHolds(quantity: Int, symbol: String, averageCost: Double) {
        val current = System.getProperty(ACCOUNT_POSITIONS).orEmpty()
        val holding = "$symbol:$quantity:$averageCost"
        val next = if (current.isBlank()) holding else "$current,$holding"
        System.setProperty(ACCOUNT_POSITIONS, next)
    }

    private fun addFund(symbol: String) {
        AppSession.use {
            onNodeWithText("Add symbol").performClick()
            onNode(hasSetTextAction()).performTextInput(symbol)
            mainClock.advanceTimeBy(500)
            waitForIdle()
            waitUntil(timeoutMillis = 3_000) {
                onAllNodesWithText("From IB:", substring = true).fetchSemanticsNodes().isNotEmpty() ||
                    onAllNodesWithText("No listing found.").fetchSemanticsNodes().isNotEmpty() ||
                    onAllNodesWithText("Multiple venues found — select one to continue.").fetchSemanticsNodes().isNotEmpty()
            }
            waitUntil(timeoutMillis = 3_000) {
                onAllNodes(hasText("Add") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithText("Add", substring = false).performClick()
        }
    }

    private fun updateFund(symbol: String) {
        AppSession.use {
            val node = onNodeWithContentDescription("Update prices for $symbol")
            runCatching { node.performScrollTo() }
            val before = onAllNodesWithText("Last close", substring = true).fetchSemanticsNodes().size
            node.performClick()
            try {
                waitUntil(timeoutMillis = 8_000) {
                    onAllNodesWithText("Last close", substring = true).fetchSemanticsNodes().size > before
                }
            } catch (error: Throwable) {
                error("Prices for $symbol were not stored. Last-close rows stayed at $before.")
            }
        }
    }

    private companion object {
        const val ACCOUNT_POSITIONS = "capitalkeeper.positions"
    }
}

@OptIn(ExperimentalTestApi::class)
private fun androidx.compose.ui.test.ComposeUiTest.assertRotationFloatsInsideCanvas() {
    val canvas = onNodeWithTag("canvas").fetchSemanticsNode().boundsInRoot
    val panel = onNodeWithTag("rotation-panel").fetchSemanticsNode().boundsInRoot
    check(panel.left > canvas.left) { "panel is flush with the canvas left edge" }
    check(panel.top > canvas.top) { "panel is flush with the canvas top edge" }
    check(panel.right < canvas.right) { "panel reaches the canvas right edge" }
    check(panel.bottom < canvas.bottom) { "panel reaches the canvas bottom edge" }
}
