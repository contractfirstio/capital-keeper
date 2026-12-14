package capitalkeeper.e2e.steps

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import capitalkeeper.App
import io.cucumber.java.en.Then
import io.cucumber.java.en.When

@OptIn(ExperimentalTestApi::class)
class HelloWorldSteps {
    private var opened = false

    @When("the application window opens")
    fun theApplicationWindowOpens() {
        opened = true
    }

    @Then("the screen should show {string}")
    fun theScreenShouldShow(text: String) {
        check(opened)
        runComposeUiTest {
            setContent { App() }
            onNodeWithText(text).assertIsDisplayed()
        }
    }
}
