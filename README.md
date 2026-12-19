# Automated Gherkin & BDD Test Scenario Generator

<img src="docs/brand/curatores-emblem.png" alt="CURATORES emblem" width="128" align="right">

A developer tool that reads software requirements written as **EARS** sentences or **user stories** and translates them into **Gherkin** feature files (Given / When / Then) for Behavior-Driven Development. Free-text requirements can optionally be rewritten as EARS sentences by an external LLM service.

```text
Input (login.txt)
  REQ-3: While the user is on the login page, when the user enters a wrong password,
         the system shall display an error message.

Output (user_login.feature)
  Feature: User login
    @REQ-3 @positive
    Scenario: The user enters a wrong password
      Given the user is on the login page
      When the user enters a wrong password
      Then the system displays an error message
```

CSE 443 Object-Oriented Analysis and Design term project, Gebze Technical University, Fall 2026.

## Team CURATORES

*Curatores* is Latin for "those who take care"; in Rome it named the officials who looked after public
works. The emblem's three columns stand for the three of us, the green mark for a passed test.

| Name | Student ID |
| --- | --- |
| Emre Kaan Şahin | 220104004047 |
| Halit Batuhan Aslan | 220104004003 |
| Ömer Faruk Gedikli | 220104004103 |

## Deliverables

| # | Deliverable | Location | Status |
| --- | --- | --- | --- |
| 1 | Requirements Analysis Document (RAD) | [`docs/deliverable1-rad/`](docs/deliverable1-rad/) | Submitted 30 Oct 2026 (tag `v0.1-rad`); Issue 1.1 revised after the instructor's review, 18 Nov 2026 |
| 2 | Software Design Document (SDD) | [`docs/deliverable2-sdd/`](docs/deliverable2-sdd/) | Submitted 19 Dec 2026 (tag `v0.2-sdd`) |
| 3 | Software Test Document (STD) | `docs/` | Planned |
| 4 | Implementation and presentation | `src/`, `docs/` | Planned |

## Repository structure

```text
.
├── docs/
│   ├── deliverable1-rad/   RAD (.docx and .pdf)
│   ├── deliverable2-sdd/   SDD (.docx and .pdf) and its diagrams
│   └── diagrams/           PlantUML sources and images of all RAD figures
├── samples/                Example requirement files used in the RAD scenarios
│   └── expected/           Expected generator output for the samples
├── src/main/java/          Source code (Java 17)
├── src/test/java/          Unit tests (JUnit 5)
└── pom.xml                 Maven build
```

The packages follow the SDD. The command line and the window call the same control objects.
[`docs/rad-coverage.md`](docs/rad-coverage.md) shows how each requirement of the RAD is covered.

| Package | Responsibility |
| --- | --- |
| `cli` | Command-line interface |
| `control` | Coordinates validation, scenario generation and export |
| `gui` | Graphical interface |
| `input` | Reading, format detection and validation of requirements |
| `model` | Requirements and the Gherkin model (Feature, Scenario, Step) |
| `generation` | Translation of requirements into scenarios |
| `output` | Gherkin, Markdown and JSON output |
| `llm` | Gateway to the external LLM service |

## Build

Requirements: Java 17 or later and Maven 3.9 or later.

```bash
mvn verify
java -jar target/gherkingen.jar generate --help
java -jar target/gherkingen.jar generate samples/login.txt --in ears --preview-only
java -jar target/gherkingen.jar generate samples/login.txt --in ears -o features
java -jar target/gherkingen.jar generate samples/cart.txt --in story -o features
java -jar target/gherkingen.jar generate samples/security.txt --negative --boundary --preview-only
java -jar target/gherkingen.jar generate samples/cart.txt --out markdown -o docs-out
java -jar target/gherkingen.jar generate samples/login.txt --out json -o features
java -jar target/gherkingen.jar generate samples/payment.txt --report errors.txt
```

The login example writes six scenarios to `features/user_login.feature`. The cart example writes
five scenarios across three feature files. Omit `--in` to detect the format of each requirement.
Acceptance criteria go directly below a user story as Given, When, Then and And lines.
With `--negative`, eligible EARS requirements get an extra scenario tagged `@negative`.
With `--boundary`, a requirement with a numeric limit ("three times", "more than 5 items", "between 8 and
64 characters", "within 2 seconds") gets a Scenario Outline with the values just below, at and above the
limit; only the first limit of a requirement is used. Limits may be written in digits or words
("twenty five") and may be negative ("below -5 degrees"); a requirement that contains `<...>` gets a warning
instead of an outline.
The security example previews two positive and two negative scenarios and one boundary outline.
`--out` selects `gherkin` (default), `markdown` or `json`; the preview is always shown as Gherkin.
The structure of the JSON files is described by
[`gherkingen-output.schema.json`](src/main/resources/gherkingen-output.schema.json). Given steps shared
by all scenarios of a feature are written once as its Background. `--report <file>` also saves the
error report to that file; an existing file is replaced only after confirmation, the name of an output file is refused, and with `--preview-only` nothing is saved. `--verbose` logs each processing step. The default output
directory is `features`. Existing files require confirmation and are skipped without a console.
Exit codes are 0 for success, 1 for invalid requirements (valid lines are still processed)
and 2 for usage or file errors. The preview, the summary and the error report are written to the
standard output; `INPUT ERROR` and `INTERNAL ERROR` to the standard error, so `> file` does not hide
them (`generate --help` says the same). Try `samples/payment.txt` to see the validation report.

## Graphical interface

```bash
java -jar target/gherkingen.jar gui
```

Choose a requirements file, press **Generate**, review the preview and the error report, then press
**Export**. The same result can be exported again in another format. **Help > How to use** lists every
step, the input formats, the options, the Jira functions and what to do when something goes wrong.
**File > Import from Jira...** reads issues; after an export, **File > Attach to Jira issue...** attaches the
written files to an issue (after a question).

The window opens after a short welcome screen and has a dark theme under **View**. Run the program
without arguments in a terminal for a welcome and the first commands.

## Cucumber tests

`mvn verify` runs Cucumber in two ways and leaves an HTML report for each in `target/cucumber/`:

- [`generator.feature`](src/test/resources/acceptance/generator.feature) describes what the generated
  files must contain.
- Every `.feature` file generated from the samples is run, and each scenario and example row is counted.
  The steps accept anything, because there is no application behind the sample requirements: this shows
  that Cucumber can execute the files, not that a system behaves.

## LLM normalization of free text

Free-text requirements are rejected unless normalization is switched on (`--llm`, or the check box in the
window). The LLM Service is any HTTPS endpoint with the OpenAI chat completions format. Create
`gherkingen.properties` in the folder you run the program from:

```properties
llm.endpoint=https://api.openai.com/v1/chat/completions
llm.model=<model name>
# Optional: the environment variable that holds the key (default GHERKINGEN_LLM_API_KEY)
llm.apiKeyVariable=GHERKINGEN_LLM_API_KEY
```

Put the API key in that environment variable, never in the file:

```powershell
$env:GHERKINGEN_LLM_API_KEY = "<your key>"
java -jar target/gherkingen.jar generate samples/notes.txt --llm
```

The program asks once before it sends anything to a third party (the answer is remembered in
`~/.gherkingen/llm-consent`), shows each rewrite for you to accept or reject, and tags the accepted
scenarios `@llm-normalized`. Both questions need a terminal or the window. Only free-text requirements are
sent. Without `--llm` nothing leaves the computer.

A failure is explained without quoting the answer of the service (a wrong key is `HTTP 401`, a wrong model
name `HTTP 404`, no credit `HTTP 429`, no answer in time says so). The ChatGPT plans do not pay for the API:
the key comes from platform.openai.com with its own billing. How to test it by hand with OpenAI:
[docs/llm-test-guide.md](docs/llm-test-guide.md). It was tried once on the command line with a real OpenAI model (18 December 2026);
a model may add details that the author did not write (a number, for example), so read every rewrite before accepting it.

## Jira connection

Requirements often live in Jira. Two commands connect gherkingen to it: `jira import` turns issues into a
requirements file, and `jira publish` attaches the feature files to an issue. The window has both under
the **File** menu (**Import from Jira...**, **Attach to Jira issue...**).

Settings go into the same `gherkingen.properties` as the LLM settings:

```properties
jira.url=https://company.atlassian.net
# Jira Cloud: the e-mail of the account. Leave it out for a personal access token (Server, Data Center).
jira.user=me@company.com
# Optional: the environment variable that holds the token (default GHERKINGEN_JIRA_TOKEN)
jira.tokenVariable=GHERKINGEN_JIRA_TOKEN
# Optional: cloud or server; guessed from the address (atlassian.net is Cloud)
jira.flavor=cloud
```

Put the token in that environment variable, never in the file. Create it under the Atlassian account
settings (Security, API tokens).

```powershell
$env:GHERKINGEN_JIRA_TOKEN = "<your token>"
java -jar target/gherkingen.jar jira import SHOP-12 SHOP-13
java -jar target/gherkingen.jar jira import --jql "project = SHOP AND status = 'Ready for test'"
java -jar target/gherkingen.jar generate jira-requirements.txt --negative --boundary --traceability matrix.md
java -jar target/gherkingen.jar jira publish SHOP-12 features/cart.feature
```

What an issue becomes:

| The issue holds | The requirements file gets |
| --- | --- |
| "As a ..., I want ..." and Given/When/Then lines | a user story with its criteria |
| a sentence with "shall" | an EARS requirement; with several sentences the IDs are `SHOP-12`, `SHOP-12.2`, ... |
| neither | its title as free text, which needs `--llm` or a rewrite |

The issue key is the requirement ID, so every scenario is tagged with it (`@SHOP-12`) and can be found
again in Jira. Issues are grouped by their epic (or project) into features. The file is a normal
requirements file: read it, correct it, keep it in version control. `jira import` asks before it replaces
a file; `jira publish` asks before anything leaves the computer (`--yes` for pipelines, `--no-comment` to
attach without a comment). One query reads at most 500 issues.

The connection uses the REST interface version 2 of Jira Cloud, Server and Data Center, over https only.
The token is sent in the request header and is never written to a file, a message or a log. It has been
tested against a stand-in Jira on this computer (real HTTP, paging, login errors, attachments), and on
15 December 2026 by hand against a free Jira Cloud site: three issues were imported (a story, an EARS
sentence and a free-text issue), scenarios were generated, and the feature files were attached to two issues
(the attachment calls were accepted by Jira). It has not been tried against Server or Data Center, or a
Jira of a company with single sign-on or an access proxy.

How to test it yourself, with a free Jira Cloud site, is in [docs/jira-test-guide.md](docs/jira-test-guide.md).

## Traceability matrix

`generate ... --traceability matrix.md` also writes a Markdown table that shows, for each requirement,
its line, the file that holds its scenarios, how many positive, negative and boundary scenarios it has,
and the reason when there is none. It answers the question of an audit or a review: "which test covers
this requirement?". Like the error report, a preview does not save it and an existing file is replaced
only after a yes.

## Testing background

The scenario kinds follow well-known test design ideas. Positive and negative scenarios correspond to valid
and invalid equivalence partitions, and the boundary outlines to boundary value analysis (values below, at
and above a limit), both black-box techniques of the ISTQB syllabus. The traceability matrix is the
traceability between requirements (the test basis) and test cases. The Given/When/Then form of the scenarios
follows Martin Fowler's description; the tests follow his test pyramid (many unit tests, a small Cucumber
specification on top), and the Jira stand-in of the tests is a fake in his sense of a test double.

- ISTQB, [Certified Tester Foundation Level Syllabus v4.0.1](https://www.istqb.org/wp-content/uploads/2024/11/ISTQB_CTFL_Syllabus_v4.0.1.pdf), and the [Glossary](https://glossary.istqb.org/)
- M. Fowler, [Given When Then](https://martinfowler.com/bliki/GivenWhenThen.html) and [Specification By Example](https://martinfowler.com/bliki/SpecificationByExample.html)
- M. Fowler, [Test Pyramid](https://martinfowler.com/bliki/TestPyramid.html) and [Mocks Aren't Stubs](https://martinfowler.com/articles/mocksArentStubs.html)

## Third-party libraries

| Library | Use | Licence |
| --- | --- | --- |
| picocli | Command line | Apache 2.0 |
| Jackson | JSON | Apache 2.0 |
| FlatLaf | Look of the window | Apache 2.0 |
| JUnit 5, JaCoCo | Tests and coverage only | EPL 2.0 |
| Cucumber (Java, Gherkin parser) | Tests only | MIT |

## Sample inputs

The files in `samples/` are the inputs of the scenarios in Section 3.4.1 of the RAD:

| File | Format | Used in |
| --- | --- | --- |
| `login.txt` | EARS | generateLoginScenarios, Mock-up 2, Figure 13 |
| `payment.txt` | EARS with two invalid lines (4 and 9) | fixInvalidRequirements, Mock-up 3 |
| `cart.txt` | User stories with acceptance criteria | userStoriesToMarkdown, Mock-up 4 |
| `security.txt` | EARS | negativeAndBoundaryScenarios, Section 3.1, Mock-up 5 |
| `notes.txt` | Free text | freeTextWithLlm, Mock-up 6 |

## Working on the repository

- `main` always holds a version that can be handed in.
- Work on a branch (`docs/...`, `feature/...`, `fix/...`) and merge it with a pull request reviewed by another team member.
- Every deliverable is tagged: `v0.1-rad`, `v0.2-sdd`, `v0.3-std`, `v1.0-final`.
- Never commit API keys; the LLM key is read from an environment variable.
