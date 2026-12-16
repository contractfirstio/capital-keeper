Feature: Price chart

  Scenario: A symbol with prices opens a daily chart
    When the application window opens
    When the user adds "QQQ" to the watch list
    When the user updates prices for "QQQ"
    When the user opens the chart for "QQQ"
    Then the screen should show "Daily · QQQ · 631.80"
    And the screen should show "775.30"
    And the screen should show "543.16"
    And the "2026-12-14" candle should be down
    And the "2026-12-11" candle should be up

  Scenario: The chart dates sessions along the bottom
    When the application window opens
    When the user adds "QQQ" to the watch list
    When the user updates prices for "QQQ"
    When the user opens the chart for "QQQ"
    Then the screen should show "2025-12-15"
    And the screen should show "2026-04-16"
    And the screen should show "2026-08-14"
    And the screen should show "2026-12-14"

  Scenario: A larger chart uses a finer scale
    When the application window opens
    When the user adds "QQQ" to the watch list
    When the user updates prices for "QQQ"
    When the user opens the chart for "QQQ"
    Then the screen should show "650.00"
    And the screen should show "600.00"
    And the screen should show "2026-02-13"
    And the screen should not show "620.00"
    And the screen should not show "2026-01-05"
    When the user expands the price chart
    Then the screen should show "620.00"
    And the screen should show "600.00"
    And the screen should not show "650.00"
    And the screen should show "2026-01-05"
    And the screen should show "2026-04-16"

  Scenario: The 150 day average can be laid over the chart
    When the application window opens
    When the user adds "QQQ" to the watch list
    When the user updates prices for "QQQ"
    When the user opens the chart for "QQQ"
    Then the screen should not show "150 day 707.30"
    When the user turns on the 150 day average
    Then the screen should show "150 day 707.30"
    When the user turns off the 150 day average
    Then the screen should not show "150 day 707.30"

  Scenario: Opening another symbol replaces the chart
    When the application window opens
    When the user adds "QQQ" to the watch list
    When the user adds "SPY" to the watch list
    When the user updates prices for "QQQ"
    When the user updates prices for "SPY"
    When the user opens the chart for "QQQ"
    When the user opens the chart for "SPY"
    Then the screen should show "Daily · SPY · 697.43"
    And the screen should not show "Daily · QQQ · 631.80"

  Scenario: A symbol without prices does not open the chart
    When the application window opens
    When the user adds "QQQ" to the watch list
    When the user opens the chart for "QQQ"
    Then the price chart should be closed

  Scenario: Removing the open symbol closes the chart
    When the application window opens
    When the user adds "QQQ" to the watch list
    When the user updates prices for "QQQ"
    When the user opens the chart for "QQQ"
    When the user removes "QQQ" from the watch list
    Then the price chart should be closed
    And the screen should show "Watch list (0)"

  Scenario: Closing the chart leaves the watch list in place
    When the application window opens
    When the user adds "QQQ" to the watch list
    When the user updates prices for "QQQ"
    When the user opens the chart for "QQQ"
    When the user closes the price chart
    Then the price chart should be closed
    And the screen should show "QQQ"
    And the screen should show "Last close 631.80"

  Scenario: The chart stays closed when the window opens again
    When the application window opens
    When the user adds "QQQ" to the watch list
    When the user updates prices for "QQQ"
    When the user opens the chart for "QQQ"
    When the application window opens again
    Then the price chart should be closed
    And the screen should show "251 daily prices"
    And the screen should show "Last close 631.80"

  Scenario: The price chart floats on the canvas
    When the application window opens
    When the user adds "QQQ" to the watch list
    When the user updates prices for "QQQ"
    When the user opens the chart for "QQQ"
    Then the price chart should float inside the canvas
    When the user drags the price chart
    Then the price chart should sit further down the canvas

  Scenario: Collapse and expand the price chart
    When the application window opens
    When the user adds "QQQ" to the watch list
    When the user updates prices for "QQQ"
    When the user opens the chart for "QQQ"
    When the user collapses the price chart
    Then the price chart should be collapsed on the canvas
    When the user expands the price chart
    Then the price chart should fill the canvas

  Scenario: Resize the price chart
    When the application window opens
    When the user adds "QQQ" to the watch list
    When the user updates prices for "QQQ"
    When the user opens the chart for "QQQ"
    When the user enlarges the price chart
    Then the price chart should be wider and taller
    And the price chart should stay on the canvas
    When the user expands the price chart
    Then the price chart should fill the canvas
    When the user restores the price chart
    Then the price chart should be wider and taller
    And the price chart should stay on the canvas
