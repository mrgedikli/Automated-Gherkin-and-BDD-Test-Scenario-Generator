package edu.gtu.cse443.gherkingen.gui;

/** The text of Help > How to use. Every step of the normal work is here, so that no manual is needed. */
final class HelpText {
    private HelpText() {}

    static final String HOW_TO_USE = """
            FIRST USE (about five minutes)
            1. Press Browse... (or File > Open...) and choose a .txt or .md requirements file. The folder
               "samples" of the repository has five examples.
            2. Press Generate. The Preview tab shows the scenarios, the Error report tab shows what could not
               be used and why.
            3. Press Export. The files are written to the folder in the field "Output folder" (default: features).
               An existing file is replaced only after you agree.

            WHAT A REQUIREMENT LOOKS LIKE
            - EARS: When the user clicks "Log out", the system shall display the login page.
            - User story: As a customer, I want to add items to the cart, so that I can buy them.
              Under it, the criteria: Given ... / When ... / Then ... (And for more).
            - Start a line with an ID such as REQ-1: to keep it; without one the line number is used.
            - "Feature: <title>" on a line of its own groups the requirements under it. Lines that start
              with # are comments.
            - Input format: "Auto-detect" is right for mixed files; choose a format to treat all lines alike.

            OPTIONS
            - Negative scenarios: for each requirement, one scenario in which the condition is not met.
            - Boundary scenarios: for limits such as "at most 20 items" a Scenario Outline with the values
              below, at and above the limit.
            - Output format: Gherkin (.feature), Markdown or JSON. After an export you can choose another
              format and press Export again.
            - Save report...: saves the error report as a text file.

            JIRA (needs gherkingen.properties, see below)
            - File > Import from Jira... Enter issue keys (SHOP-1 SHOP-2) or a JQL query (project = SHOP).
              The requirements are saved as a file and put into "Requirements file"; press Generate.
              A user story with Given/When/Then lines stays a story, a sentence with "shall" becomes an EARS
              requirement, other issues are free text and need the LLM normalization or a rewrite.
            - File > Attach to Jira issue... After an export, attaches the written files to an issue and adds
              a comment. You are asked before anything is sent.
            - Settings, in the file gherkingen.properties in the folder you start the program from:
                  jira.url=https://company.atlassian.net
                  jira.user=you@company.com
              Put the API token in the environment variable GHERKINGEN_JIRA_TOKEN, never in the file. Create
              the token in your Atlassian account under Security > API tokens.

            LLM NORMALIZATION OF FREE TEXT (optional)
            - File > LLM settings... shows and saves the address of the service and the model name in
              gherkingen.properties. It says whether the key variable is set; the key is never shown.
            - Tick "LLM normalization of free text". It needs llm.endpoint and llm.model in
              gherkingen.properties and the key in GHERKINGEN_LLM_API_KEY. The program asks once before it
              sends anything and shows each rewrite for you to accept or reject.

            IF SOMETHING GOES WRONG
            - INPUT ERROR means that something in your input or settings has to change; the message says what.
            - A line in the Error report tab says which requirement, why, the expected pattern and a hint.
            - Nothing is changed in Jira and no file is replaced without your answer.
            - The same functions are available on the command line: java -jar gherkingen.jar --help
            """;
}
