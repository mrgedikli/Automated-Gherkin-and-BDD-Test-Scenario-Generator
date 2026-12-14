Feature: User login

  @REQ-1 @positive
  Scenario: The user submits a valid username and password
    When the user submits a valid username and password
    Then the system displays the dashboard

  @REQ-2 @positive
  Scenario: The user clicks "Forgot password"
    When the user clicks "Forgot password"
    Then the system displays the password reset page

  @REQ-3 @positive
  Scenario: The user enters a wrong password
    Given the user is on the login page
    When the user enters a wrong password
    Then the system displays an error message

  @REQ-4 @positive
  Scenario: The username field is empty
    When the username field is empty
    Then the system displays the message "Username is required"

  @REQ-5 @positive
  Scenario: The user logs in
    Given the option "Remember me" is enabled
    When the user logs in
    Then the system keeps the user signed in after the browser is closed

  @REQ-6 @positive
  Scenario: The user clicks "Log out"
    When the user clicks "Log out"
    Then the system displays the login page
