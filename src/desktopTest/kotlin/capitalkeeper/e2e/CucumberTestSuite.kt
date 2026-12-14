package capitalkeeper.e2e

import io.cucumber.junit.Cucumber
import io.cucumber.junit.CucumberOptions
import org.junit.runner.RunWith

@RunWith(Cucumber::class)
@CucumberOptions(
    features = ["classpath:features"],
    glue = ["capitalkeeper.e2e.steps"],
    plugin = ["pretty", "summary"],
)
class CucumberTestSuite
