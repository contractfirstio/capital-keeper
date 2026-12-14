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
