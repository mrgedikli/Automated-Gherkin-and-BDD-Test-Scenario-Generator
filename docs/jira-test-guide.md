# Testing the Jira connection

Automatic tests (no Jira needed): `mvn clean verify` runs `JiraCliTest`, `HttpJiraGatewayTest`,
`IssueConverterTest`, `JiraGuiTest` and the Cucumber scenarios against a stand-in Jira on this computer.
This guide is the test by hand against a real Jira, about fifteen minutes.

## 1. A Jira to test with
Use a free Jira Cloud site (atlassian.com/software/jira/free), not the Jira of a company.
Create a project (key e.g. `SCRUM`) and three issues:

| Type | Summary | Description |
| --- | --- | --- |
| Story | Add to cart | `As a customer, I want to add items to the cart, so that I can buy them.` then the lines `Given the product is in stock`, `When the customer adds it`, `Then the cart shows it` |
| Task | Out of stock | `If the product is out of stock, then the system shall display the message "Out of stock".` |
| Task | Make it fast | empty |

## 2. Token and settings
1. Atlassian account, Security, API tokens, Create API token (short life, for example 7 days).
2. In the folder you start the program from, create `gherkingen.properties` (it is in `.gitignore`):
   ```properties
   jira.url=https://YOURSITE.atlassian.net
   jira.user=you@example.com
   ```
3. In the terminal: `$env:GHERKINGEN_JIRA_TOKEN = "<token>"` (PowerShell). Never write the token into a file.
4. When you are done, delete the token in the same Atlassian page.

## 3. Command line
Use your own issue keys.
```powershell
java -jar target/gherkingen.jar jira import SCRUM-5 SCRUM-6 SCRUM-7
java -jar target/gherkingen.jar generate jira-requirements.txt --negative --boundary --traceability matrix.md -o features
java -jar target/gherkingen.jar jira publish SCRUM-5 features/add_items_to_the_cart.feature
```

| Step | Expected |
| --- | --- |
| import | `Imported 3 issues ...: 1 user stories, 1 EARS requirements, 1 free text`, a hint about the free-text issue |
| generate | scenarios tagged `@SCRUM-5`, `@SCRUM-6`; the free-text issue is in the error report (needs the LLM); `matrix.md` lists the requirements |
| publish | asks `Continue? (y/n)`; after `y`, `Attached 1 files to SCRUM-5`; the issue page shows the attachment and a comment |
| wrong token | `INPUT ERROR: Jira: ... (401)`; the token is not printed |
| unknown issue | `INPUT ERROR: Jira: ... SCRUM-999 ... (404)` |

## 4. Window
1. `java -jar target/gherkingen.jar gui`
2. File, Import from Jira..., enter `SCRUM-5 SCRUM-6`. Expected: status `Imported 2 issues from Jira. Press Generate.`
3. Generate, then Export. File, Attach to Jira issue... is enabled only now. Enter `SCRUM-5`, answer Attach.
   Expected: status `Attached N files to SCRUM-5.`
4. Help, How to use: every step is described.

## 5. What is not covered
Jira Server and Data Center (a personal access token, `jira.flavor=server`), single sign-on, and a company
proxy. Try them with a test project of the company and report what fails (the message names the cause).

## 6. Record of the test by hand
| Date | Where | Result |
| --- | --- | --- |
| 15 Dec 2026 | Free Jira Cloud site, project SCRUM | Import of 3 issues (story, EARS sentence, free text) worked; scenarios were tagged with the issue keys; the feature files were attached to two issues and Jira accepted the calls. The test token was deleted afterwards. |
| 19 Dec 2026 | Same site, 27 issues from `manual-tests/jira/issues-bulk.csv`, command line and window | Import, generate, publish and the error cases as expected (see `manual-tests/README.md`, Record). |
| not yet | Jira Server / Data Center, company Jira | Not tried. |
