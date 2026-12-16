package capitalkeeper.e2e.steps

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import io.cucumber.java.en.Then
import io.cucumber.java.en.When

@OptIn(ExperimentalTestApi::class)
class PriceChartSteps {
    private var panelOrigin: Offset? = null
    private var panelSize: Size? = null

    @When("the user opens the chart for {string}")
    fun theUserOpensTheChartFor(symbol: String) {
        AppSession.use {
            onNodeWithContentDescription("Chart for $symbol").performClick()
        }
    }

    @When("the user turns on the 150 day average")
    @When("the user turns off the 150 day average")
    fun theUserTogglesThe150DayAverage() {
        AppSession.use {
            onNodeWithText("150 day").performClick()
        }
    }

    @When("the user closes the price chart")
    fun theUserClosesThePriceChart() {
        AppSession.use {
            onNodeWithContentDescription("Close chart").performClick()
        }
    }

    @Then("the {string} candle should be {word}")
    fun theCandleShouldBe(session: String, direction: String) {
        AppSession.use {
            onNodeWithContentDescription("$session closed $direction").assertIsDisplayed()
        }
    }

    @Then("the price chart should be closed")
    fun thePriceChartShouldBeClosed() {
        AppSession.use {
            onNodeWithTag("price-chart-panel").assertDoesNotExist()
        }
    }

    @Then("the price chart should float inside the canvas")
    fun thePriceChartShouldFloatInsideTheCanvas() {
        AppSession.use {
            assertChartFloatsInsideCanvas()
        }
    }

    @When("the user drags the price chart")
    fun theUserDragsThePriceChart() {
        AppSession.use {
            panelOrigin = onNodeWithTag("price-chart-panel").fetchSemanticsNode().boundsInRoot.topLeft
            onNodeWithText("Daily · QQQ · 631.80").performTouchInput {
                down(center)
                moveBy(Offset(-120f, 80f))
                up()
            }
        }
    }

    @Then("the price chart should sit further down the canvas")
    fun thePriceChartShouldSitFurtherDownTheCanvas() {
        val origin = checkNotNull(panelOrigin)
        AppSession.use {
            val panel = onNodeWithTag("price-chart-panel").fetchSemanticsNode().boundsInRoot
            check(panel.left < origin.x - 40f) {
                "panel left ${panel.left} did not move back from ${origin.x}"
            }
            check(panel.top > origin.y + 40f) {
                "panel top ${panel.top} did not move past ${origin.y}"
            }
            assertChartFloatsInsideCanvas()
        }
    }

    @When("the user collapses the price chart")
    fun theUserCollapsesThePriceChart() {
        AppSession.use {
            onNodeWithContentDescription("Collapse chart").performClick()
        }
    }

    @Then("the price chart should be collapsed on the canvas")
    fun thePriceChartShouldBeCollapsedOnTheCanvas() {
        AppSession.use {
            onNodeWithText("Daily · QQQ · 631.80").assertIsDisplayed()
            onNodeWithText("775.30").assertDoesNotExist()
            val canvas = onNodeWithTag("canvas").fetchSemanticsNode().boundsInRoot
            val panel = onNodeWithTag("price-chart-panel").fetchSemanticsNode().boundsInRoot
            check(panel.height < canvas.height / 2f) {
                "collapsed panel height ${panel.height} is not shorter than the canvas"
            }
            check(panel.right < canvas.right && panel.bottom < canvas.bottom) {
                "collapsed panel still fills the canvas"
            }
        }
    }

    @When("the user expands the price chart")
    fun theUserExpandsThePriceChart() {
        AppSession.use {
            onNodeWithContentDescription("Expand chart").performClick()
        }
    }

    @Then("the price chart should fill the canvas")
    fun thePriceChartShouldFillTheCanvas() {
        AppSession.use {
            onNodeWithText("Daily · QQQ · 631.80").assertIsDisplayed()
            val canvas = onNodeWithTag("canvas").fetchSemanticsNode().boundsInRoot
            val panel = onNodeWithTag("price-chart-panel").fetchSemanticsNode().boundsInRoot
            check(kotlin.math.abs(panel.left - canvas.left) < 1f) { "left ${panel.left}" }
            check(kotlin.math.abs(panel.top - canvas.top) < 1f) { "top ${panel.top}" }
            check(kotlin.math.abs(panel.right - canvas.right) < 1f) { "right ${panel.right}" }
            check(kotlin.math.abs(panel.bottom - canvas.bottom) < 1f) { "bottom ${panel.bottom}" }
        }
    }

    @When("the user enlarges the price chart")
    fun theUserEnlargesThePriceChart() {
        AppSession.use {
            panelSize = onNodeWithTag("price-chart-panel").fetchSemanticsNode().boundsInRoot.size
            onNodeWithContentDescription("Resize chart").performTouchInput {
                down(center)
                moveBy(Offset(40f, 80f))
                up()
            }
        }
    }

    @Then("the price chart should be wider and taller")
    fun thePriceChartShouldBeWiderAndTaller() {
        val origin = checkNotNull(panelSize)
        AppSession.use {
            val panel = onNodeWithTag("price-chart-panel").fetchSemanticsNode().boundsInRoot
            check(panel.width > origin.width + 24f) {
                "panel width ${panel.width} did not grow past ${origin.width}"
            }
            check(panel.height > origin.height + 40f) {
                "panel height ${panel.height} did not grow past ${origin.height}"
            }
        }
    }

    @Then("the price chart should stay on the canvas")
    fun thePriceChartShouldStayOnTheCanvas() {
        AppSession.use {
            val canvas = onNodeWithTag("canvas").fetchSemanticsNode().boundsInRoot
            val panel = onNodeWithTag("price-chart-panel").fetchSemanticsNode().boundsInRoot
            check(panel.left >= canvas.left - 1f) { "left ${panel.left}" }
            check(panel.top >= canvas.top - 1f) { "top ${panel.top}" }
            check(panel.right <= canvas.right + 1f) { "right ${panel.right}" }
            check(panel.bottom <= canvas.bottom + 1f) { "bottom ${panel.bottom}" }
        }
    }

    @When("the user restores the price chart")
    fun theUserRestoresThePriceChart() {
        AppSession.use {
            onNodeWithContentDescription("Restore chart").performClick()
        }
    }
}

@OptIn(ExperimentalTestApi::class)
private fun androidx.compose.ui.test.ComposeUiTest.assertChartFloatsInsideCanvas() {
    val canvas = onNodeWithTag("canvas").fetchSemanticsNode().boundsInRoot
    val panel = onNodeWithTag("price-chart-panel").fetchSemanticsNode().boundsInRoot
    check(panel.left > canvas.left) { "panel is flush with the canvas left edge" }
    check(panel.top > canvas.top) { "panel is flush with the canvas top edge" }
    check(panel.right < canvas.right) { "panel reaches the canvas right edge" }
    check(panel.bottom < canvas.bottom) { "panel reaches the canvas bottom edge" }
}
