package edu.gtu.cse443.gherkingen.llm;

import edu.gtu.cse443.gherkingen.input.ValidationControl;
import edu.gtu.cse443.gherkingen.model.EarsRequirement;
import edu.gtu.cse443.gherkingen.model.ErrorReport;
import edu.gtu.cse443.gherkingen.model.FreeTextRequirement;
import edu.gtu.cse443.gherkingen.model.Severity;
import edu.gtu.cse443.gherkingen.model.ValidationError;
import java.io.IOException;
import java.util.Optional;
import java.util.function.Consumer;

/** Rewrites one free-text requirement as EARS, checks the rewrite and asks the Test Engineer (UC-9). */
public final class NormalizationControl {
    private final LlmServiceGateway gateway;
    private final ConsentStore consent;
    private final NormalizationDialog dialog;
    private final Consumer<String> log;
    private final ValidationControl validation = new ValidationControl();
    private Boolean agreed;

    public NormalizationControl(LlmServiceGateway gateway, ConsentStore consent, NormalizationDialog dialog,
                                Consumer<String> log) {
        this.gateway = gateway;
        this.consent = consent;
        this.dialog = dialog;
        this.log = log;
    }

    /**
     * Rewrites a free-text requirement as EARS (UC-9).
     *
     * <p>Pre: the requirement is LOADED and free text.<br>
     * Post: with an accepted rewrite the requirement is TRANSLATED and the result holds the EARS requirement.
     * Otherwise the result is empty, the requirement is invalid and the report says why. Nothing is sent
     * unless the user agreed to the use of the LLM Service.
     *
     * @return the accepted rewrite, or empty
     */

    public Optional<EarsRequirement> normalize(FreeTextRequirement requirement, ErrorReport report) {
        if (!consented()) {
            return reject(requirement, report, "free text requires LLM normalization",
                    "Agree to the use of the LLM Service or rewrite the requirement.");
        }
        log.accept("sending " + requirement.requirementId() + " to the LLM Service");
        String answer;
        try {
            answer = gateway.requestEarsRewrite(requirement.text());
        } catch (LlmUnavailableException e) {
            log.accept("no answer for " + requirement.requirementId() + ": " + e.getMessage());
            return reject(requirement, report, "LLM service unavailable",
                    "Try again later or rewrite the requirement (" + e.getMessage() + ").");
        }
        String sentence = unquoted(answer.strip());
        // The answer is untrusted data: one line that passes the same rules as any requirement.
        if (sentence.isEmpty() || sentence.lines().count() != 1
                || sentence.chars().anyMatch(Character::isISOControl)) {
            return reject(requirement, report, "normalization failed", "Rewrite the requirement in EARS form.");
        }
        var candidate = validation.validateCandidate(sentence, requirement);
        if (candidate.requirement().isEmpty()) {
            return reject(requirement, report, "normalization failed", "Rewrite the requirement in EARS form.");
        }
        EarsRequirement normalized = candidate.requirement().get();
        requirement.recordNormalization(normalized);
        if (!dialog.acceptNormalization(requirement.text(), sentence)) {
            requirement.rejectNormalization();
            report.add(finding(requirement, "normalization rejected", "Rewrite the requirement in EARS form."));
            return Optional.empty();
        }
        requirement.acceptNormalization();
        return Optional.of(normalized);
    }

    private boolean consented() {
        if (agreed == null) {
            agreed = consent.isGranted();
            if (!agreed && dialog.confirmThirdPartyUse()) {
                agreed = true;
                try {
                    consent.grant();
                } catch (IOException e) {
                    log.accept("the consent could not be saved, it will be asked again: " + e.getMessage());
                }
            }
        }
        return agreed;
    }

    private Optional<EarsRequirement> reject(FreeTextRequirement requirement, ErrorReport report,
                                             String reason, String hint) {
        requirement.markInvalid();
        report.add(finding(requirement, reason, hint));
        return Optional.empty();
    }

    private ValidationError finding(FreeTextRequirement requirement, String reason, String hint) {
        return new ValidationError(requirement, reason, "The <system> shall <response>.", hint, Severity.ERROR);
    }

    private String unquoted(String text) {
        boolean wrapped = text.length() > 1 && text.startsWith("\"") && text.endsWith("\"")
                && text.indexOf('"', 1) == text.length() - 1;
        return wrapped ? text.substring(1, text.length() - 1).strip() : text;
    }
}
