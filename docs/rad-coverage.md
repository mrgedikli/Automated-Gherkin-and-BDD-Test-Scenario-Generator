# RAD requirement coverage

How each requirement of RAD Issue 1.1 (Sections 3.2 and 3.3) is covered by the code.
"Met" means implemented; the last column says how it was checked.

| Requirement | Status | Where | Checked by |
| --- | --- | --- | --- |
| FR-1 | Met | RequirementsFileReader | GherkinGenTest |
| FR-2 | Met | GenerationControl, CommandLineInterface | GherkinGenTest.missingInputIsFatal, SentenceHandlingCliTest.unreadableFileIsExplained |
| FR-3 to FR-6 | Met | RequirementsFileReader | GherkinGenTest, UserStoryCliTest |
| FR-7 | Met | RequirementsFileReader, UserStoryParser | UserStoryCliTest |
| FR-8 | Met | CommandLineInterface; summary in the window | GherkinGenTest |
| FR-9, FR-11, FR-12 | Met | FormatDetector | UserStoryCliTest.autoDetectsMixedRequirements... |
| FR-10 | Met | CommandParser (--in), ValidationControl | No test of its own |
| FR-13 | Met | EarsParser, PatternHandler | RequirementTest, GherkinGenTest |
| FR-14 to FR-19 | Met | EarsRequirementAdapter, ScenarioBuilder | ScenarioBuilderTest, GherkinGenTest |
| FR-20 to FR-22 | Met | UserStoryAdapter | UserStoryCliTest |
| FR-23 to FR-27 | Met | ScenarioBuilder, FeatureAssembler | ScenarioBuilderTest, GherkinGenTest |
| FR-28 | Met | NegativeScenarioStrategy | NegativeScenarioCliTest |
| FR-29 | Met | BoundaryScenarioStrategy, NumericLimitFinder | BoundaryCliTest |
| FR-30 | Met | BackgroundExtractor | BackgroundCliTest |
| FR-31 to FR-38 | Met | ValidationControl and the RequirementHandler chain | GherkinGenTest, SentenceHandlingCliTest, UserStoryCliTest |
| FR-39 to FR-41 | Met | ErrorReportFormatter, ExportControl | ErrorReportCliTest |
| FR-42, FR-43 | Met | PreviewView, Summary; preview and summary tabs | GraphicalInterfaceTest, LlmCliTest |
| FR-44 | Met | CommandLineInterface (--preview-only) | GherkinGenTest.previewWritesNothing |
| FR-45 | Met (note 1) | ExportControl | GherkinGenTest, GraphicalInterfaceTest |
| FR-46, FR-47 | Met | Feature, SafeFileWriter | FeatureTest |
| FR-48 | Met (note 2) | ExportControl, UserInteraction | GherkinGenTest, GraphicalInterfaceTest |
| FR-49, FR-50 | Met | ExportControl, ExportResult | No test makes a write fail halfway |
| FR-51, FR-52 | Met | FormatterFactory and the three formatters | OutputFormatCliTest, FormatterTest |
| FR-53 | Met (note 3) | NormalizationControl, HttpLlmServiceGateway | LlmCliTest, HttpLlmServiceGatewayTest |
| FR-54 to FR-58 | Met | NormalizationControl, ScenarioGenerator | LlmCliTest, GraphicalInterfaceTest |
| FR-59 | Met | HttpLlmServiceGateway (30 s) | HttpLlmServiceGatewayTest (with a shorter limit) |
| NFR-1 | Met | CommandLineInterface | RequirementsCliTest.helpListsEveryCommandAndOption |
| NFR-2 | Met | ValidationError, ErrorReportFormatter | ErrorReportCliTest |
| NFR-3 | Not verified (note 4) | README | Needs a test with a person |
| NFR-4 | Met (note 5) | ResponsePhraser | SentenceHandlingCliTest |
| NFR-5 | Met | GraphicalInterface: Browse, Generate, Export | GraphicalInterfaceTest |
| NFR-6 | Met | Validation chain | GherkinGenTest |
| NFR-7 | Met | Whole rule-based path | RequirementsCliTest.identicalRunsGiveIdenticalFiles |
| NFR-8 | Met | SafeFileWriter (temporary file, then move) | No test interrupts a write |
| NFR-9 | Met | INPUT ERROR and INTERNAL ERROR prefixes | GherkinGenTest, LlmCliTest |
| NFR-10, NFR-12 | Met | Build limits the test JVM to 512 MB | RequirementsCliTest.largeFilesAreProcessedInTime |
| NFR-11 | Met | Measured: help in about 0.3 s on a Windows 11 laptop | Manual |
| NFR-13 to NFR-15 | Met by design | RequirementParser, FeatureFormatter, RequirementHandler | Design review |
| NFR-16 | Met | gherkingen.properties | LlmCliTest |
| NFR-17 | Met | JaCoCo check in mvn verify, about 90% of lines | The build fails below 70% |
| NFR-18 | Met | --verbose | RequirementsCliTest.verboseLogsEachStep |
| NFR-19 | Met | Java 17, Maven | CI |
| NFR-20, NFR-21 | Met | input, generation and llm packages | Design review |
| NFR-22, NFR-23 | Met | Repository; UTF-8 reader | - |
| NFR-24 | Met | GherkinFormatter | CucumberTest runs the generated files |
| NFR-25 | Met | CommandLineInterface | GherkinGenTest, LlmCliTest |
| NFR-26 | Met | gherkingen-output.schema.json | OutputFormatCliTest |
| NFR-27 | Met | LlmSetup, HttpLlmServiceGateway | LlmCliTest.theKeyNeverAppearsInOutputOrFiles |
| NFR-28 | Met | gui package | GraphicalInterfaceTest |
| NFR-29 | Met | Shaded JAR, README, samples/ | CI |
| NFR-30 | Met | gherkingen gui | Manual |
| NFR-31 | Met (note 6) | picocli, Jackson, FlatLaf (Apache 2.0) | - |
| NFR-32 | Met | Gateway is created only with --llm | LlmCliTest.withoutTheOptionNothingIsSent |
| NFR-33 | Met | ConsentStore, NormalizationControl | LlmCliTest |

## Notes

1. On the command line, running `generate` without `--preview-only` is the confirmation of the export. In the window it is the Export button.
2. Without a terminal (CI, redirected input) the answer is "no": existing files are kept and listed as skipped.
3. The LLM path is tested against a stand-in and against a local HTTPS server. It has not been run against a real provider, because no API key is available to the team's tests.
4. Needs a timed trial with a user who knows EARS and only reads the README.
5. In a compound requirement only the first verb of each response is conjugated.
6. JUnit and JaCoCo (EPL 2.0) are used to build and test only; they are not part of the JAR.

## Differences from the SDD

- The tokenizer passes a `List<String>` along the chain; the SDD class diagram shows `List<Token>`.
- Some method signatures differ from the class diagrams (for example, the control objects also take a logger).
- `ExportControl` can write a finished session again in another format, which the window needs.
- `gherkingen gui` makes the `cli` package depend on `gui`.
