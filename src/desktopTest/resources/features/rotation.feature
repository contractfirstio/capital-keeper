Feature: Capital rotation

  Scenario: The ACS panel collapses, expands, and resizes
    When the application window opens
    When the user opens the rotation panel
    Then the ACS panel should float inside the canvas
    When the user drags the ACS panel
    Then the ACS panel should sit further down the canvas
    When the user enlarges the ACS panel
    Then the ACS panel should be wider and taller
    And the ACS panel should stay on the canvas
    When the user collapses the ACS panel
    Then the ACS panel should be collapsed on the canvas
    When the user expands the ACS panel
    Then the ACS panel should fill the canvas
    When the user restores the ACS panel
    Then the ACS panel should be wider and taller
    And the ACS panel should stay on the canvas

  Scenario: The ACS screen puts the account beside the target
    When the application window opens
    When the rotation funds are on the watch list with prices
    When the user opens the rotation panel
    When the user evaluates the session
    Then the screen should show "Account"
    And the screen should show "Should be"
    And the screen should show "None"
    And the screen should show "Symbol  Shares    Average"
    And the screen should show "Symbol  Weight  Action          Stage        Entry     Stop      Goal"
    And the screen should show "GLD     100%    ENTER           Advancing    130.14    119.73    162.67"
    And the screen should not show "BOXX    100%    ENTER           Basing       91.50     84.18     114.38"
    And the screen should not show "ACS tells you what to do with your money."
    When the account holds 100 of "GLD" at 130.14
    When the user evaluates the session
    Then the screen should show "GLD     100       130.14"
    And the screen should show "GLD     100%    HOLD            Advancing    130.14    119.73    162.67"
    And the screen should not show "None"
    And the screen should not show "GLD     100%    ENTER           Advancing    130.14    119.73    162.67"

  Scenario: BOXX is a buy or a sell in the target table
    When the application window opens
    When the rotation funds are on the watch list with prices
    When the user opens the rotation panel
    When the account holds 100 of "BOXX" at 91.50
    When the user evaluates the session
    Then the screen should show "BOXX    100       91.50"
    And the screen should show "BOXX    100%    ROTATE          Basing       91.50     84.18     114.38"
    And the screen should show "GLD     100%    ENTER           Advancing    130.14    119.73    162.67"
    And the screen should not show "Cash 0% in BOXX"
    When the user sets the trend sessions to "400"
    When the user evaluates the session
    Then the screen should show "BOXX    100%    HOLD            Transition   91.50     84.18     114.38"
    And the screen should not show "BOXX    100%    ROTATE          Basing       91.50     84.18     114.38"

  Scenario: A check follows the account at the gateway
    When the application window opens
    When the rotation funds are on the watch list with prices
    When the user opens the rotation panel
    When the user evaluates the session
    Then the screen should show "GLD     100%    ENTER           Advancing    130.14    119.73    162.67"
    When the user evaluates the session
    Then the screen should show "GLD     100%    ENTER           Advancing    130.14    119.73    162.67"
    And the screen should not show "GLD     100%    HOLD            Advancing    130.14    119.73    162.67"
    When the account holds 100 of "BOXX" at 91.50
    When the user evaluates the session
    Then the screen should show "GLD     100%    ENTER           Advancing    130.14    119.73    162.67"
    And the screen should show "BOXX    100       91.50"
    And the screen should show "BOXX    100%    ROTATE          Basing       91.50     84.18     114.38"

  Scenario: The ACS screen says what to do and why
    When the application window opens
    When the user opens the rotation panel
    Then the screen should show "Check today"
    When the user evaluates the session
    Then the screen should show "BOXX    100%    ENTER           Cash"

  Scenario: Unallocated capital sits in BOXX
    When the application window opens
    When the user opens the rotation panel
    When the user evaluates the session
    Then the screen should show "BOXX    100%    ENTER           Cash"
    And the screen should not show "Cash 100% in BIL"

  Scenario: An empty watch list waits in cash
    When the application window opens
    When the user opens the rotation panel
    When the user evaluates the session
    Then the screen should show "BOXX    100%    ENTER           Cash"

  Scenario: Only priced watch-list funds are evaluated
    When the application window opens
    When the user adds "QQQ" to the watch list
    When the user adds "SPY" to the watch list
    When the user updates prices for "QQQ"
    When the user updates prices for "SPY"
    When the user opens the rotation panel
    When the user evaluates the session
    Then the screen should show "BOXX    100%    ENTER           Cash"

  Scenario: A stock on the watch list is left out of the rotation
    When the application window opens
    When the user adds "AAPL" to the watch list
    When the user adds "QQQ" to the watch list
    When the user adds "SPY" to the watch list
    When the user updates prices for "AAPL"
    When the user updates prices for "QQQ"
    When the user opens the rotation panel
    When the user evaluates the session
    Then the screen should show "AAPL"
    And the screen should show "BOXX    100%    ENTER           Cash"

  Scenario: The latest session owns the strongest confirmed fund
    When the application window opens
    When the rotation funds are on the watch list with prices
    When the user opens the rotation panel
    When the user evaluates the session
    Then the screen should show "Session 2026-12-14"
    And the screen should show "GLD     100%    ENTER           Advancing    130.14    119.73    162.67"
    And the screen should not show "BOXX    100%    ENTER           Basing       91.50     84.18     114.38"

  Scenario: A later session steps aside from a fund that lost its confirmation
    When the application window opens
    When the rotation funds are on the watch list with prices
    When the user opens the rotation panel
    When the user sets the rotation session to "2026-08-19"
    When the user evaluates the session
    Then the screen should show "IWM     50%     ENTER           Advancing    124.71    114.74    155.89"
    And the screen should show "GLD     50%     ENTER           Advancing    119.53    109.97    149.41"
    When the account holds 100 of "IWM" at 124.71
    When the account holds 100 of "GLD" at 119.53
    When the user sets the rotation session to "2026-12-14"
    When the user evaluates the session
    Then the screen should show "IWM     50%     ROTATE          Advancing    124.71    114.74    155.89"
    And the screen should show "GLD     100%    ADJUST_STOP     Advancing    119.53    119.73    149.41"
    And the screen should not show "BOXX    100%    ENTER           Basing       91.50     84.18     114.38"

  Scenario: A close through the stop sells the leader
    When the application window opens
    When the rotation funds are on the watch list with prices
    When the account holds 100 of "GLD" at 200
    When the user opens the rotation panel
    When the user evaluates the session
    Then the screen should show "GLD     100%    EXIT_TO_CASH    Advancing    200.00    184.00    250.00"
    And the screen should show "BOXX    100%    ENTER           Basing       91.50     84.18     114.38"
    And the screen should not show "GLD     100%    HOLD            Advancing    200.00    184.00    250.00"

  Scenario: A profit goal leaves a leader at a full share
    When the application window opens
    When the rotation funds are on the watch list with prices
    When the user opens the rotation panel
    When the user sets the rotation session to "2026-08-19"
    When the user evaluates the session
    When the user sets the target percent to "1"
    When the account holds 100 of "IWM" at 124.71
    When the account holds 100 of "GLD" at 119.53
    When the user sets the rotation session to "2026-09-18"
    When the user evaluates the session
    Then the screen should show "IWM     50%     ADJUST_STOP     Advancing    124.71    116.30    155.89"
    And the screen should show "GLD     50%     ADJUST_STOP     Advancing    119.53    112.42    149.41"
    And the screen should not show "IWM     50%     PARTIAL_TRIM    Advancing    124.71    114.74    155.89"
    And the screen should not show "BOXX    50%     ENTER           Basing       91.50     84.18     92.42"

  Scenario: No confirmed fund waits in cash
    When the application window opens
    When the rotation funds are on the watch list with prices
    When the user opens the rotation panel
    When the user sets the trend sessions to "400"
    When the user evaluates the session
    Then the screen should show "BOXX    100%    ENTER           Transition   91.50     84.18     114.38"
    And the screen should not show "GLD     100%    ENTER           Advancing    130.14    119.73    162.67"

  Scenario: A broken trend exits to cash
    When the application window opens
    When the rotation funds are on the watch list with prices
    When the user opens the rotation panel
    When the user evaluates the session
    When the account holds 100 of "GLD" at 130.14
    When the user sets the trend sessions to "400"
    When the user evaluates the session
    Then the screen should show "GLD     100%    EXIT_TO_CASH    Transition   130.14    119.73    162.67"
    And the screen should show "BOXX    100%    ENTER           Transition   91.50     84.18     114.38"

  Scenario: Automated mode routes the buys
    When the application window opens
    When the rotation funds are on the watch list with prices
    When the user opens the rotation panel
    When the user chooses automated mode
    When the user evaluates the session
    Then the screen should show "Routed buy GLD"
    And the screen should not show "Routed buy SH"

  Scenario: Evaluating the same session again holds
    When the application window opens
    When the rotation funds are on the watch list with prices
    When the user opens the rotation panel
    When the user evaluates the session
    When the account holds 100 of "GLD" at 130.14
    When the user evaluates the session
    Then the screen should show "GLD     100%    HOLD            Advancing    130.14    119.73    162.67"
    And the screen should not show "GLD     100%    ENTER           Advancing    130.14    119.73    162.67"

  Scenario: The book is still there after the window opens again
    When the application window opens
    When the rotation funds are on the watch list with prices
    When the user opens the rotation panel
    When the user evaluates the session
    When the application window opens again
    When the account holds 100 of "GLD" at 130.14
    When the user opens the rotation panel
    When the user evaluates the session
    Then the screen should show "GLD     100%    HOLD            Advancing    130.14    119.73    162.67"

  Scenario: An inverse fund stays blocked while gold clears the defensive buffer
    When the application window opens
    When the rotation funds are on the watch list with prices
    When the user opens the rotation panel
    When the user evaluates the session
    Then the screen should show "Session 2026-12-14"
    And the screen should show "GLD     100%    ENTER           Advancing    130.14    119.73    162.67"
    And the screen should show "SH blocked: SPY not in confirmed Stage 4"
    And the screen should show "PSQ blocked: price and trend are not aligned"
    And the screen should show "UUP blocked: failed consecutive-close / slope buffer"
    And the screen should show "IWM blocked: volatility regime is elevated"
    And the screen should show "GLD passed: defensive buffer cleared"
    And the screen should show "Capital is deployed in GLD."
    And the screen should not show "SH      50%     ENTER           Advancing    114.35    105.20    142.93"

  Scenario: A cash hurdle keeps the book in BOXX
    When the application window opens
    When the rotation funds are on the watch list with prices
    When the user opens the rotation panel
    When the user sets the cash hurdle to "50"
    When the user evaluates the session
    Then the screen should show "GLD blocked: failed the cash hurdle"
    And the screen should show "Capital is standing by in BOXX."
    And the screen should show "BOXX    100%    ENTER           Basing       91.50     84.18     114.38"
    And the screen should not show "GLD     100%    ENTER           Advancing    130.14    119.73    162.67"

  Scenario: A re-entry cooldown blocks the fund that just exited
    When the application window opens
    When the rotation funds are on the watch list with prices
    When the user opens the rotation panel
    When the user sets the rotation session to "2026-08-19"
    When the account holds 100 of "IWM" at 124.71
    When the user evaluates the session
    When the user sets the trend sessions to "400"
    When the user evaluates the session
    Then the screen should show "IWM     50%     EXIT_TO_CASH    Transition   124.71    114.74    155.89"
    When the account holds nothing
    When the user sets the trend sessions to "150"
    When the user sets the cooldown sessions to "30"
    When the user sets the rotation session to "2026-09-18"
    When the user evaluates the session
    Then the screen should show "IWM blocked: re-entry cooldown"
    And the screen should show "GLD     50%     ENTER           Advancing    122.19    112.42    152.74"
    And the screen should show "SPY     50%     ENTER           Advancing    761.69    700.75    952.11"
    And the screen should not show "IWM     50%     ENTER           Advancing    126.41    116.30    158.02"

  Scenario: Raising the consecutive-close count keeps gold in cash
    When the application window opens
    When the rotation funds are on the watch list with prices
    When the user opens the rotation panel
    When the user sets the consecutive closes to "200"
    When the user evaluates the session
    Then the screen should show "GLD blocked: failed consecutive-close / slope buffer"
    And the screen should show "Capital is standing by in BOXX."
    And the screen should show "BOXX    100%    ENTER           Basing       91.50     84.18     114.38"

  Scenario: A backup large-cap fund is used when SPY has no prices
    When the application window opens
    When the user adds "VOO" to the watch list
    When the user adds "RSP" to the watch list
    When the user adds "DIA" to the watch list
    When the user adds "VIX" to the watch list
    When the user updates prices for "VOO"
    When the user updates prices for "RSP"
    When the user updates prices for "DIA"
    When the user updates prices for "VIX"
    When the user opens the rotation panel
    When the user sets the rotation session to "2026-08-19"
    When the user evaluates the session
    Then the screen should show "VOO     100%    ENTER           Advancing    122.61    112.81    153.27"
    And the screen should show "VOO passed: price, breadth, and momentum are aligned"
    And the screen should show "Capital is deployed in VOO."

  Scenario: Commodity monitors are context and are not bought
    When the application window opens
    When the rotation funds are on the watch list with prices
    When the user adds "DBA" to the watch list
    When the user adds "USO" to the watch list
    When the user updates prices for "DBA"
    When the user updates prices for "USO"
    When the user opens the rotation panel
    When the user evaluates the session
    Then the screen should not show "Commodity context: DBA Advancing · USO Advancing"
    And the screen should show "GLD     100%    ENTER           Advancing    130.14    119.73    162.67"

  Scenario: A stopped leader is sold and BOXX is trimmed to the residual
    When the application window opens
    When the rotation funds are on the watch list with prices
    When the user opens the rotation panel
    When the user sets the rotation session to "2026-08-19"
    When the account holds 100 of "GLD" at 200
    When the account holds 100 of "BOXX" at 91.50
    When the user evaluates the session
    Then the screen should show "GLD     50%     EXIT_TO_CASH    Advancing    200.00    184.00    250.00"
    And the screen should show "IWM     50%     ENTER           Advancing    124.71    114.74    155.89"
    And the screen should show "BOXX    50%     PARTIAL_TRIM    Basing       91.50     84.18     114.38"
    And the screen should show "Capital is deployed in IWM. Unallocated capital is standing by in BOXX."

  Scenario: Market context and performance stay off the ACS screen
    When the application window opens
    When the rotation funds are on the watch list with prices
    When the user opens the rotation panel
    When the user evaluates the session
    Then the screen should show "GLD     100%    ENTER           Advancing    130.14    119.73    162.67"
    And the screen should show "Capital is deployed in GLD."
    And the screen should not show "Context: SPY Transition · QQQ Declining · RSP Advancing · DIA Advancing · VIX 27.90 elevated"
    And the screen should not show "Cumulative return 2.09%"
    And the screen should not show "Buy and hold SPY -9.31%"
    And the screen should not show "Time in BOXX 0%"
