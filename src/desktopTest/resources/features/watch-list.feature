Feature: Watch list

  Scenario: Add a symbol to the watch list
    When the application window opens
    Then the screen should show "Watch list (0)"
    And the screen should show "No symbols yet"
    When the user adds "QQQ" to the watch list
    Then the screen should show "QQQ"
    And the screen should show "Watch list (1)"

  Scenario: The watch list floats on the canvas
    When the application window opens
    Then the watch list panel should float inside the canvas
    When the user drags the watch list panel
    Then the watch list panel should sit further across the canvas

  Scenario: Collapse and expand the watch list panel
    When the application window opens
    When the user collapses the watch list panel
    Then the watch list panel should be collapsed on the canvas
    When the user expands the watch list panel
    Then the watch list panel should fill the canvas

  Scenario: A resolved symbol shows the gateway listing
    When the application window opens
    When the user starts adding "QQQ"
    Then the screen should show "Invesco QQQ Trust"
    And the screen should show "From IB: NASDAQ · USD"
    And the screen should show "Trading session: US · USD"
    And the screen should show "1 share minimum · Min tick 0.01"
    When the user confirms the symbol
    Then the screen should show "QQQ"
    And the screen should show "NASDAQ · USD"
    And the screen should show "Watch list (1)"

  Scenario: A dual-listed symbol asks which venue to keep
    When the application window opens
    When the user starts adding "NWG"
    Then the screen should show "Multiple venues found — select one to continue."
    And the screen should show "LSE · GBP"
    And the screen should show "NYSE · USD"
    When the user chooses the "LSE · GBP" listing
    Then the screen should show "Trading session: EUR · GBP"
    And the screen should show "Selected listing:"
    When the user confirms the symbol
    Then the screen should show "NatWest Group PLC"
    And the screen should show "LSE · GBP"
    And the screen should show "Watch list (1)"

  Scenario: A Hong Kong code resolves on SEHK
    When the application window opens
    When the user starts adding "00700"
    Then the screen should show "Tencent Holdings Ltd."
    And the screen should show "From IB: SEHK · HKD"
    And the screen should show "Trading session: HK · HKD"
    And the screen should show "Min 100, step 100 · Min tick 0.20"
    When the user confirms the symbol
    Then the screen should show "700"
    And the screen should show "SEHK · HKD"
    When the user adds "700" to the watch list
    Then the screen should show "Watch list (1)"

  Scenario: Remove a symbol from the watch list
    When the application window opens
    When the user adds "QQQ" to the watch list
    When the user adds "SPY" to the watch list
    When the user removes "QQQ" from the watch list
    Then the screen should show "Watch list (1)"
    And the screen should show "SPY"
    And the screen should not show "QQQ"
    And the screen should not show "Invesco QQQ Trust"
    When the application window opens again
    Then the screen should show "Watch list (1)"
    And the screen should show "SPY"
    And the screen should not show "QQQ"

  Scenario: Adding the same symbol again leaves one row
    When the application window opens
    When the user adds "QQQ" to the watch list
    When the user adds "qqq" to the watch list
    Then the screen should show "Watch list (1)"
    And the screen should show "Invesco QQQ Trust"

  Scenario: An unknown symbol is left off the watch list
    When the application window opens
    When the user starts adding "ZZZZ"
    Then the screen should show "No listing found."
    And the screen should show "Watch list (0)"

  Scenario: Update daily prices for one symbol
    When the application window opens
    When the user adds "QQQ" to the watch list
    When the user updates prices for "QQQ"
    Then the screen should show "251 daily prices"
    And the screen should show "Last close 631.80"
    When the application window opens again
    Then the screen should show "251 daily prices"
    And the screen should show "Last close 631.80"

  Scenario: Each symbol keeps its own daily prices
    When the application window opens
    When the user adds "QQQ" to the watch list
    When the user adds "SPY" to the watch list
    When the user updates prices for "QQQ"
    When the user updates prices for "SPY"
    Then the screen should show "Last close 631.80"
    And the screen should show "Last close 697.43"

  Scenario: Resize the floating watch list panel
    When the application window opens
    When the user enlarges the watch list panel
    Then the watch list panel should be wider and taller
    And the watch list panel should float inside the canvas
    When the user expands the watch list panel
    Then the watch list panel should fill the canvas
    When the user restores the watch list panel
    Then the watch list panel should be wider and taller
    And the watch list panel should float inside the canvas

  Scenario: A volatility index resolves on CBOE
    When the application window opens
    When the user starts adding "VIX"
    Then the screen should show "CBOE Volatility Index"
    And the screen should show "From IB: CBOE · USD"
    And the screen should show "Trading session: US · USD"
    When the user confirms the symbol
    Then the screen should show "VIX"
    And the screen should show "CBOE · USD"
    And the screen should show "Watch list (1)"
    When the user updates prices for "VIX"
    Then the screen should show "251 daily prices"
    And the screen should show "Last close 27.90"

  Scenario: The watch list scrolls when symbols do not fit
    When the application window opens
    Then the watch list should not show a scroll bar
    When the user adds "AAPL" to the watch list
    When the user adds "AMD" to the watch list
    When the user adds "AMZN" to the watch list
    When the user adds "META" to the watch list
    When the user adds "MSFT" to the watch list
    When the user adds "NVDA" to the watch list
    When the user adds "QQQ" to the watch list
    When the user adds "SPY" to the watch list
    When the user adds "TSLA" to the watch list
    When the user adds "UUP" to the watch list
    Then the watch list should show a scroll bar
    And the watch list should leave "UUP" below the panel
    When the user scrolls the watch list to "UUP"
    Then the watch list should show "UUP"
