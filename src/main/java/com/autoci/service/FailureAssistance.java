package com.autoci.service;

import com.autoci.logs.FailureReport;
import com.autoci.model.FailureExplanation;

/** The rule-based report (facts) and the AI's reviewed explanation (advice), side by side. */
public record FailureAssistance(FailureReport report, FailureExplanation explanation) {
}
