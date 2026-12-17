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
    And the screen should show "Symbol  Weight  Action      Entry     Stop      Goal"
    And the screen should show "SH      50%     Buy         114.35    105.20    142.93"
    And the screen should show "GLD     50%     Buy         130.14    119.73    162.67"
    And the screen should not show "BOXX    100%    Buy         91.50     84.18     114.38"
    And the screen should not show "ACS tells you what to do with your money."
    When the account holds 100 of "SH" at 114.35
    When the account holds 100 of "GLD" at 130.14
    When the user evaluates the session
    Then the screen should show "SH      100       114.35"
    And the screen should show "GLD     100       130.14"
    And the screen should show "SH      50%     Keep        114.35    105.20    142.93"
    And the screen should show "GLD     50%     Keep        130.14    119.73    162.67"
    And the screen should not show "None"
    And the screen should not show "SH      50%     Buy         114.35    105.20    142.93"

  Scenario: BOXX is a buy or a sell in the target table
    When the application window opens
    When the rotation funds are on the watch list with prices
    When the user opens the rotation panel
    When the account holds 100 of "BOXX" at 91.50
    When the user evaluates the session
    Then the screen should show "BOXX    100       91.50"
    And the screen should show "BOXX    100%    Sell        91.50     84.18     114.38"
    And the screen should show "SH      50%     Buy         114.35    105.20    142.93"
    And the screen should show "GLD     50%     Buy         130.14    119.73    162.67"
    And the screen should not show "Cash 0% in BOXX"
    When the user sets the trend sessions to "400"
    When the user evaluates the session
    Then the screen should show "BOXX    100%    Keep        91.50     84.18     114.38"
    And the screen should not show "BOXX    100%    Sell        91.50     84.18     114.38"

  Scenario: A check follows the account at the gateway
    When the application window opens
    When the rotation funds are on the watch list with prices
    When the user opens the rotation panel
    When the user evaluates the session
    Then the screen should show "SH      50%     Buy         114.35    105.20    142.93"
    When the user evaluates the session
    Then the screen should show "SH      50%     Buy         114.35    105.20    142.93"
    And the screen should not show "SH      50%     Keep        114.35    105.20    142.93"
    When the account holds 100 of "BOXX" at 91.50
    When the user evaluates the session
    Then the screen should show "SH      50%     Buy         114.35    105.20    142.93"
    And the screen should show "BOXX    100       91.50"
    And the screen should show "BOXX    100%    Sell        91.50     84.18     114.38"

  Scenario: The ACS screen says what to do and why
    When the application window opens
    When the user opens the rotation panel
    Then the screen should show "Check today"
    When the user evaluates the session
    Then the screen should show "BOXX    100%    Buy"

  Scenario: Unallocated capital sits in BOXX
    When the application window opens
    When the user opens the rotation panel
    When the user evaluates the session
    Then the screen should show "BOXX    100%    Buy"
    And the screen should not show "Cash 100% in BIL"

  Scenario: An empty watch list waits in cash
    When the application window opens
    When the user opens the rotation panel
    When the user evaluates the session
    Then the screen should show "BOXX    100%    Buy"

  Scenario: Only priced watch-list funds are evaluated
    When the application window opens
    When the user adds "QQQ" to the watch list
    When the user adds "SPY" to the watch list
    When the user updates prices for "QQQ"
    When the user updates prices for "SPY"
    When the user opens the rotation panel
    When the user evaluates the session
    Then the screen should show "BOXX    100%    Buy"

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
    And the screen should show "BOXX    100%    Buy"

  Scenario: The latest session owns the two strongest advancing funds
    When the application window opens
    When the rotation funds are on the watch list with prices
    When the user opens the rotation panel
    When the user evaluates the session
    Then the screen should show "Session 2026-12-14"
    And the screen should show "SH      50%     Buy         114.35    105.20    142.93"
    And the screen should show "GLD     50%     Buy         130.14    119.73    162.67"
    And the screen should not show "BOXX    100%    Buy         91.50     84.18     114.38"

  Scenario: A later session steps aside from a fund that lost its rank
    When the application window opens
    When the rotation funds are on the watch list with prices
    When the user opens the rotation panel
    When the user sets the rotation session to "2026-08-19"
    When the user evaluates the session
    Then the screen should show "IWM     50%     Buy         124.71    114.74    155.89"
    And the screen should show "GLD     50%     Buy         119.53    109.97    149.41"
    When the account holds 100 of "IWM" at 124.71
    When the account holds 100 of "GLD" at 119.53
    When the user sets the rotation session to "2026-12-14"
    When the user evaluates the session
    Then the screen should show "IWM     50%     Sell        124.71    114.74    155.89"
    And the screen should show "GLD     50%     Raise stop  119.53    119.73    149.41"
    And the screen should show "SH      50%     Buy         114.35    105.20    142.93"
    And the screen should not show "BOXX    100%    Buy         91.50     84.18     114.38"

  Scenario: A close through the stop sells the leader
    When the application window opens
    When the rotation funds are on the watch list with prices
    When the account holds 100 of "SH" at 200
    When the user opens the rotation panel
    When the user evaluates the session
    Then the screen should show "SH      50%     Sell        200.00    184.00    250.00"
    And the screen should show "GLD     50%     Buy         130.14    119.73    162.67"
    And the screen should show "BOXX    50%     Buy         91.50     84.18     114.38"
    And the screen should not show "SH      50%     Keep        200.00    184.00    250.00"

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
    Then the screen should show "IWM     50%     Raise stop  124.71    116.30    155.89"
    And the screen should show "GLD     50%     Raise stop  119.53    112.42    149.41"
    And the screen should not show "IWM     25%     Sell half   124.71    114.74    127.68"
    And the screen should not show "BOXX    50%     Buy         91.50     84.18     92.42"

  Scenario: No advancing fund waits in cash
    When the application window opens
    When the rotation funds are on the watch list with prices
    When the user opens the rotation panel
    When the user sets the trend sessions to "400"
    When the user evaluates the session
    Then the screen should show "BOXX    100%    Buy         91.50     84.18     114.38"
    And the screen should not show "SH      50%     Buy         114.35    105.20    142.93"

  Scenario: A broken trend exits to cash
    When the application window opens
    When the rotation funds are on the watch list with prices
    When the user opens the rotation panel
    When the user evaluates the session
    When the account holds 100 of "SH" at 114.35
    When the account holds 100 of "GLD" at 130.14
    When the user sets the trend sessions to "400"
    When the user evaluates the session
    Then the screen should show "SH      50%     Sell        114.35    105.20    142.93"
    And the screen should show "GLD     50%     Sell        130.14    119.73    162.67"
    And the screen should show "BOXX    100%    Buy         91.50     84.18     114.38"

  Scenario: Automated mode routes the buys
    When the application window opens
    When the rotation funds are on the watch list with prices
    When the user opens the rotation panel
    When the user chooses automated mode
    When the user evaluates the session
    Then the screen should show "Routed buy SH"
    And the screen should show "Routed buy GLD"

  Scenario: Evaluating the same session again holds
    When the application window opens
    When the rotation funds are on the watch list with prices
    When the user opens the rotation panel
    When the user evaluates the session
    When the account holds 100 of "SH" at 114.35
    When the account holds 100 of "GLD" at 130.14
    When the user evaluates the session
    Then the screen should show "SH      50%     Keep        114.35    105.20    142.93"
    And the screen should show "GLD     50%     Keep        130.14    119.73    162.67"
    And the screen should not show "SH      50%     Buy         114.35    105.20    142.93"

  Scenario: The book is still there after the window opens again
    When the application window opens
    When the rotation funds are on the watch list with prices
    When the user opens the rotation panel
    When the user evaluates the session
    When the application window opens again
    When the account holds 100 of "SH" at 114.35
    When the account holds 100 of "GLD" at 130.14
    When the user opens the rotation panel
    When the user evaluates the session
    Then the screen should show "SH      50%     Keep        114.35    105.20    142.93"
    And the screen should show "GLD     50%     Keep        130.14    119.73    162.67"
