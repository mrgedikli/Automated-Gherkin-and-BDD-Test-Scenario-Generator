# RAD requirement coverage

How each requirement of RAD Issue 1.1 (Sections 3.2 and 3.3) is covered by the code.
"Tested" means an automated test exercises it. "By design" and "Checked by hand" have no automated test.

| Requirement | Status | Where | Checked by |
| --- | --- | --- | --- |
| FR-1 | Tested | RequirementsFileReader | GherkinGenTest |
| FR-2 | Tested | GenerationControl, CommandLineInterface | GherkinGenTest.missingInputIsFatal, SentenceHandlingCliTest.unreadableFileIsExplained |
| FR-3 to FR-6 | Tested | RequirementsFileReader | GherkinGenTest, UserStoryCliTest |
| FR-7 | Tested | RequirementsFileReader, UserStoryParser | UserStoryCliTest |
| FR-8 | Tested | CommandLineInterface; summary in the window | GherkinGenTest |
| FR-9, FR-11, FR-12 | Tested | FormatDetector | UserStoryCliTest.autoDetectsMixedRequirements... |
| FR-10 | Tested | CommandParser (--in), ValidationControl | InputFormatCliTest |
| FR-13 | Tested | EarsParser, PatternHandler | RequirementTest, GherkinGenTest |
| FR-14 to FR-19 | Tested | EarsRequirementAdapter, ScenarioBuilder | ScenarioBuilderTest, GherkinGenTest |
| FR-20 to FR-22 | Tested | UserStoryAdapter | UserStoryCliTest |
| FR-23 to FR-27 | Tested | ScenarioBuilder, FeatureAssembler | ScenarioBuilderTest, GherkinGenTest |
| FR-28 | Tested | NegativeScenarioStrategy | NegativeScenarioCliTest |
| FR-29 | Tested | BoundaryScenarioStrategy, NumericLimitFinder | BoundaryCliTest |
| FR-30 | Tested | BackgroundExtractor | BackgroundCliTest |
| FR-31 to FR-38 | Tested | ValidationControl and the RequirementHandler chain | GherkinGenTest, SentenceHandlingCliTest, UserStoryCliTest |
| FR-39 to FR-41 | Tested | ErrorReportFormatter, ExportControl | ErrorReportCliTest |
| FR-42, FR-43 | Tested | PreviewView, Summary; preview and summary tabs | GraphicalInterfaceTest, LlmCliTest |
| FR-44 | Tested | CommandLineInterface (--preview-only) | GherkinGenTest.previewWritesNothing |
| FR-45 | Tested (note 1) | ExportControl | GherkinGenTest, GraphicalInterfaceTest |
| FR-46, FR-47 | Tested | Feature, SafeFileWriter | FeatureTest; CLI tests write into new folders |
| FR-48 | Tested (note 2) | ExportControl, UserInteraction | GherkinGenTest, GraphicalInterfaceTest |
| FR-49, FR-50 | Tested | ExportControl, ExportResult | WriteFailureTest, GherkinGenTest |
| FR-51, FR-52 | Tested | FormatterFactory and the three formatters | OutputFormatCliTest, FormatterTest |
| FR-53 | Tested with a stand-in; checked by hand with a real service (note 3) | NormalizationControl, HttpLlmServiceGateway | LlmCliTest, HttpLlmServiceGatewayTest; manual-tests (L, W) |
| FR-54 to FR-58 | Tested | NormalizationControl, ScenarioGenerator | LlmCliTest, GraphicalInterfaceTest |
| FR-59 | Tested with a shorter limit | HttpLlmServiceGateway (30 s) | HttpLlmServiceGatewayTest (with a shorter limit) |
| NFR-1 | Tested | CommandLineInterface | RequirementsCliTest.helpListsEveryCommandAndOption |
| NFR-2 | Tested | ValidationError, ErrorReportFormatter | ErrorReportCliTest |
| NFR-3 | Checked by hand (note 4) | README | Manual |
| NFR-4 | Tested (note 5) | ResponsePhraser | SentenceHandlingCliTest |
| NFR-5 | Tested | GraphicalInterface: Browse, Generate, Export | GraphicalInterfaceTest |
| NFR-6 | Tested | Validation chain | GherkinGenTest |
| NFR-7 | Tested | Whole rule-based path | RequirementsCliTest.identicalRunsGiveIdenticalFiles |
| NFR-8 | Tested | SafeFileWriter (temporary file, then move) | WriteFailureTest.aFailureWhileWritingKeepsTheOldFile |
| NFR-9 | Tested | INPUT ERROR and INTERNAL ERROR prefixes | GherkinGenTest, LlmCliTest |
| NFR-10, NFR-12 | Tested | Build limits the test JVM to 512 MB | RequirementsCliTest.largeFilesAreProcessedInTime |
| NFR-11 | Checked by hand | Measured: help in about 0.3 s on a Windows 11 laptop | Manual |
| NFR-13 to NFR-15 | By design, not tested | RequirementParser, FeatureFormatter, RequirementHandler | Design review |
| NFR-16 | Tested | gherkingen.properties | LlmCliTest |
| NFR-17 | Tested | JaCoCo check in mvn verify, about 90% of lines | The build fails below 70% |
| NFR-18 | Tested | --verbose | RequirementsCliTest.verboseLogsEachStep |
| NFR-19 | Tested | Java 17, Maven | CI |
| NFR-20, NFR-21 | By design, checked by reading the code | input, generation and llm packages | Design review |
| NFR-22, NFR-23 | Checked by hand | Repository; UTF-8 reader | - |
| NFR-24 | Tested | GherkinFormatter | CucumberTest runs the generated files |
| NFR-25 | Tested | CommandLineInterface | GherkinGenTest, LlmCliTest |
| NFR-26 | Tested | gherkingen-output.schema.json | OutputFormatCliTest |
| NFR-27 | Tested | LlmSetup, HttpLlmServiceGateway | LlmCliTest.theKeyNeverAppearsInOutputOrFiles |
| NFR-28 | Tested | gui package | GraphicalInterfaceTest |
| NFR-29 | Checked by hand | Shaded JAR, README, samples/ | CI |
| NFR-30 | Checked by hand (note 7) | gherkingen gui on Windows 11 and macOS | Manual |
| NFR-31 | Checked by hand (note 6) | picocli, Jackson, FlatLaf (Apache 2.0) | - |
| NFR-32 | Tested | Gateway is created only with --llm | LlmCliTest.withoutTheOptionNothingIsSent |
| NFR-33 | Tested | ConsentStore, NormalizationControl | LlmCliTest |

## Notes

1. On the command line, running `generate` without `--preview-only` is the confirmation of the export. In the window it is the Export button.
2. Without a terminal (CI, redirected input) the answer is "no": existing files are kept and listed as skipped.
3. The automated tests use a stand-in and a local HTTPS server, because the tests have no API key. By hand, the path was run against a real provider: on 18 December 2026 on the command line, and on 19 December 2026 on the command line, in the window and with free-text Jira issues (`docs/llm-test-guide.md`, `manual-tests/README.md`, Record). Accepted rewrites were tagged `@llm-normalized`, a wrong key gave HTTP 401 without printing the key, and an injected instruction never reached a scenario.
4. Timed trial on 18 December 2026: a team member who knows EARS but had not worked on the code built the project and wrote his first feature file from three EARS requirements of his own, reading only the README, in about 4 minutes (limit 10). macOS 27.0.1 (Apple Silicon), Java 27, Maven 3.10.3.
5. In a compound requirement only the first verb of each response is conjugated.
6. JUnit and JaCoCo (EPL 2.0) are used to build and test only; they are not part of the JAR.
7. Checked on macOS 27.0.1 (Apple Silicon) with Java 27 on 18 December 2026: `mvn verify` passes (180 tests), and in the window Generate, the negative and boundary options, the dark theme, the overwrite question and Export work. With Java 27, JaCoCo 0.8.13 prints stack traces ("Unsupported class file major version 71") for JDK classes while the tests run; the build still succeeds.

## Differences from the SDD

- Some method signatures differ from the class diagrams (for example, the control objects also take a logger, and `FeatureAssembler.add` also takes the source requirement so that every user story becomes a feature of its own).
- All classes and operations of the SDD class diagrams exist. `CommandParser.parse` takes no arguments, because picocli fills the options before it is called.
- The Jira connection and the traceability matrix are an optional extension outside the RAD; the SDD describes them in section 3.2.8. New classes: package `jira` (`JiraGateway`, `HttpJiraGateway`, `JiraIssue`, `JiraSettings`, `JiraUnavailableException`, `IssueConverter`), `control.JiraControl`, `control.JiraSetup`, `control.JiraConfigurationLoader`, `cli.JiraCommands` and `output.TraceabilityFormatter`. Nothing changes for users who do not use them.
- The window is opened by the entry point `GherkinGen`, which gives the command line a way to open it; `cli` and `gui` do not depend on each other.
