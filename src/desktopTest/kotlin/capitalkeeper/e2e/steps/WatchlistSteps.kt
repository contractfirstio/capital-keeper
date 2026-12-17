package capitalkeeper.e2e.steps

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import io.cucumber.java.After
import io.cucumber.java.Before
import io.cucumber.java.en.Then
import io.cucumber.java.en.When
import java.io.File

@OptIn(ExperimentalTestApi::class)
class WatchlistSteps {
    private var database: File? = null
    private var panelOrigin: Offset? = null
    private var panelSize: Size? = null

    @Before
    fun isolateWatchList() {
        val file = File.createTempFile("capital-keeper-", ".db")
        file.delete()
        database = file
        System.setProperty("capitalkeeper.db", file.absolutePath)
        System.clearProperty("capitalkeeper.positions")
        AppSession.open()
    }

    @After
    fun removeWatchList() {
        AppSession.close()
        System.clearProperty("capitalkeeper.db")
        System.clearProperty("capitalkeeper.positions")
        val file = database ?: return
        file.delete()
        File("${file.path}-wal").delete()
        File("${file.path}-shm").delete()
    }

    @When("the user adds {string} to the watch list")
    fun theUserAddsToTheWatchList(symbol: String) {
        theUserStartsAdding(symbol)
        theUserConfirmsTheSymbol()
    }

    @When("the user starts adding {string}")
    fun theUserStartsAdding(symbol: String) {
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
        }
    }

    @When("the user chooses the {string} listing")
    fun theUserChoosesTheListing(listing: String) {
        AppSession.use {
            onNodeWithText(listing).performClick()
        }
    }

    @When("the user removes {string} from the watch list")
    fun theUserRemovesFromTheWatchList(symbol: String) {
        AppSession.use {
            onNodeWithContentDescription("Remove $symbol").performClick()
        }
    }

    @When("the application window opens again")
    fun theApplicationWindowOpensAgain() {
        AppSession.close()
        AppSession.open()
    }

    @When("the user updates prices for {string}")
    fun theUserUpdatesPricesFor(symbol: String) {
        AppSession.use {
            val node = onNodeWithContentDescription("Update prices for $symbol")
            runCatching { node.performScrollTo() }
            val before = onAllNodesWithText("Last close", substring = true).fetchSemanticsNodes().size
            node.performClick()
            waitUntil(timeoutMillis = 8_000) {
                onAllNodesWithText("Last close", substring = true).fetchSemanticsNodes().size > before
            }
        }
    }

    @When("the user confirms the symbol")
    fun theUserConfirmsTheSymbol() {
        AppSession.use {
            waitUntil(timeoutMillis = 3_000) {
                onAllNodes(hasText("Add") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithText("Add", substring = false).performClick()
        }
    }

    @Then("the watch list panel should float inside the canvas")
    fun theWatchListPanelShouldFloatInsideTheCanvas() {
        AppSession.use {
            assertPanelFloatsInsideCanvas()
        }
    }

    @When("the user drags the watch list panel")
    fun theUserDragsTheWatchListPanel() {
        AppSession.use {
            panelOrigin = onNodeWithTag("watch-list-panel").fetchSemanticsNode().boundsInRoot.topLeft
            onNodeWithText("Watch list (0)").performTouchInput {
                down(center)
                moveBy(Offset(120f, 80f))
                up()
            }
        }
    }

    @Then("the watch list panel should sit further across the canvas")
    fun theWatchListPanelShouldSitFurtherAcrossTheCanvas() {
        val origin = checkNotNull(panelOrigin)
        AppSession.use {
            val panel = onNodeWithTag("watch-list-panel").fetchSemanticsNode().boundsInRoot
            check(panel.left > origin.x + 40f) {
                "panel left ${panel.left} did not move past ${origin.x}"
            }
            check(panel.top > origin.y + 40f) {
                "panel top ${panel.top} did not move past ${origin.y}"
            }
            assertPanelFloatsInsideCanvas()
        }
    }

    @When("the user collapses the watch list panel")
    fun theUserCollapsesTheWatchListPanel() {
        AppSession.use {
            onNodeWithContentDescription("Collapse").performClick()
        }
    }

    @Then("the watch list panel should be collapsed on the canvas")
    fun theWatchListPanelShouldBeCollapsedOnTheCanvas() {
        AppSession.use {
            onNodeWithText("Watch list (0)").assertIsDisplayed()
            onNodeWithText("No symbols yet").assertDoesNotExist()
            val canvas = onNodeWithTag("canvas").fetchSemanticsNode().boundsInRoot
            val panel = onNodeWithTag("watch-list-panel").fetchSemanticsNode().boundsInRoot
            check(panel.height < canvas.height / 2f) {
                "collapsed panel height ${panel.height} is not shorter than the canvas"
            }
            check(panel.right < canvas.right && panel.bottom < canvas.bottom) {
                "collapsed panel still fills the canvas"
            }
        }
    }

    @When("the user expands the watch list panel")
    fun theUserExpandsTheWatchListPanel() {
        AppSession.use {
            onNodeWithContentDescription("Expand").performClick()
        }
    }

    @When("the user enlarges the watch list panel")
    fun theUserEnlargesTheWatchListPanel() {
        AppSession.use {
            panelSize = onNodeWithTag("watch-list-panel").fetchSemanticsNode().boundsInRoot.size
            onNodeWithContentDescription("Resize").performTouchInput {
                down(center)
                moveBy(Offset(100f, 80f))
                up()
            }
        }
    }

    @Then("the watch list panel should be wider and taller")
    fun theWatchListPanelShouldBeWiderAndTaller() {
        val origin = checkNotNull(panelSize)
        AppSession.use {
            val panel = onNodeWithTag("watch-list-panel").fetchSemanticsNode().boundsInRoot
            check(panel.width > origin.width + 40f) {
                "panel width ${panel.width} did not grow past ${origin.width}"
            }
            check(panel.height > origin.height + 40f) {
                "panel height ${panel.height} did not grow past ${origin.height}"
            }
        }
    }

    @When("the user restores the watch list panel")
    fun theUserRestoresTheWatchListPanel() {
        AppSession.use {
            onNodeWithContentDescription("Restore").performClick()
        }
    }

    @Then("the watch list should not show a scroll bar")
    fun theWatchListShouldNotShowAScrollBar() {
        AppSession.use {
            onNodeWithContentDescription("Watch list scroll bar").assertDoesNotExist()
        }
    }

    @Then("the watch list should show a scroll bar")
    fun theWatchListShouldShowAScrollBar() {
        AppSession.use {
            onNodeWithContentDescription("Watch list scroll bar").assertIsDisplayed()
        }
    }

    @Then("the watch list should leave {string} below the panel")
    fun theWatchListShouldLeaveBelowThePanel(symbol: String) {
        AppSession.use {
            onNodeWithText(symbol).fetchSemanticsNode()
            onNodeWithText(symbol).assertIsNotDisplayed()
        }
    }

    @When("the user scrolls the watch list to {string}")
    fun theUserScrollsTheWatchListTo(symbol: String) {
        AppSession.use {
            onNodeWithText(symbol).performScrollTo()
            waitForIdle()
        }
    }

    @Then("the watch list should show {string}")
    fun theWatchListShouldShow(symbol: String) {
        AppSession.use {
            val panel = onNodeWithTag("watch-list-panel").fetchSemanticsNode().boundsInRoot
            val row = onNodeWithText(symbol).fetchSemanticsNode().boundsInRoot
            check(row.top >= panel.top && row.bottom <= panel.bottom) {
                "$symbol bounds $row are outside the watch list $panel"
            }
        }
    }

    @Then("the watch list panel should fill the canvas")
    fun theWatchListPanelShouldFillTheCanvas() {
        AppSession.use {
            onNodeWithText("No symbols yet").assertIsDisplayed()
            val canvas = onNodeWithTag("canvas").fetchSemanticsNode().boundsInRoot
            val panel = onNodeWithTag("watch-list-panel").fetchSemanticsNode().boundsInRoot
            check(kotlin.math.abs(panel.left - canvas.left) < 1f) { "left ${panel.left}" }
            check(kotlin.math.abs(panel.top - canvas.top) < 1f) { "top ${panel.top}" }
            check(kotlin.math.abs(panel.right - canvas.right) < 1f) { "right ${panel.right}" }
            check(kotlin.math.abs(panel.bottom - canvas.bottom) < 1f) { "bottom ${panel.bottom}" }
        }
    }
}

@OptIn(ExperimentalTestApi::class)
private fun androidx.compose.ui.test.ComposeUiTest.assertPanelFloatsInsideCanvas() {
    val canvas = onNodeWithTag("canvas").fetchSemanticsNode().boundsInRoot
    val panel = onNodeWithTag("watch-list-panel").fetchSemanticsNode().boundsInRoot
    check(panel.left > canvas.left) { "panel is flush with the canvas left edge" }
    check(panel.top > canvas.top) { "panel is flush with the canvas top edge" }
    check(panel.right < canvas.right) { "panel reaches the canvas right edge" }
    check(panel.bottom < canvas.bottom) { "panel reaches the canvas bottom edge" }
}
