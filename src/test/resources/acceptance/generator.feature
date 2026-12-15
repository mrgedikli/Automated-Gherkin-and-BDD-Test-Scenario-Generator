Feature: Generating Gherkin from requirements
  The files that gherkingen writes, described as behaviour and checked by Cucumber.

  Background:
    Given the requirements file "login.txt":
      """
      Feature: User login
      REQ-1: When the user enters a wrong password, the system shall display an error message.
      REQ-2: While the account is locked, when the user signs in, the system shall reject the request.
      """

  Scenario: Every requirement becomes a tagged scenario
    When I generate from "login.txt"
    Then the exit code is 0
    And the file "user_login.feature" contains:
      """
      @REQ-1 @positive
      Scenario: The user enters a wrong password
        When the user enters a wrong password
        Then the system displays an error message
      @REQ-2 @positive
      Scenario: The user signs in
        Given the account is locked
        When the user signs in
        Then the system rejects the request
      """
    And the file "user_login.feature" does not contain "@negative"

  Scenario: Negative scenarios are added on request
    When I generate from "login.txt" with "--negative"
    Then the file "user_login.feature" contains:
      """
      Then the system does not display an error message
      """

  Scenario: A traceability matrix lists each requirement with its scenarios
    When I generate from "login.txt" with a traceability matrix "matrix.md"
    Then the exit code is 0
    And the file "matrix.md" contains:
      """
      | Requirement | Line | Text | File | Positive | Negative | Boundary | Status |
      | --- | ---: | --- | --- | ---: | ---: | ---: | --- |
      | REQ-1 | 2 | When the user enters a wrong password, the system shall display an error message. | user_login.feature | 1 | 0 | 0 | covered |
      | REQ-2 | 3 | While the account is locked, when the user signs in, the system shall reject the request. | user_login.feature | 1 | 0 | 0 | covered |
      2 of 2 requirements are covered by scenarios.
      """

  Scenario: Markdown output
    When I generate from "login.txt" with "--out markdown"
    Then the file "user_login.md" contains:
      """
      # Feature: User login
      """

  Scenario: JSON output
    When I generate from "login.txt" with "--out json"
    Then the file "user_login.json" contains:
      """
      "feature" : "User login",
      """

  Scenario: A preview writes nothing
    When I generate from "login.txt" with "--preview-only"
    Then the exit code is 0
    And no output file is written

  Scenario: An invalid line is reported and the others are still generated
    Given the requirements file "mixed.txt":
      """
      A: When the user pays, the system shall print a receipt.
      B: When the user pays, the system prints nothing.
      """
    When I generate from "mixed.txt"
    Then the exit code is 1
    And the console shows "missing response clause"
    And the file "mixed.feature" contains:
      """
      @A @positive
      """

  Scenario Outline: A numeric limit becomes a boundary outline
    Given the requirements file "limits.txt":
      """
      R: When the cart has more than <limit> items, the system shall show a warning.
      """
    When I generate from "limits.txt" with "--boundary"
    Then the file "limits.feature" contains:
      """
      Scenario Outline:
      """
    And the file "limits.feature" contains:
      """
      | <above> |
      """

    Examples:
      | limit | above |
      | 5     | 6     |
      | 20    | 21    |
