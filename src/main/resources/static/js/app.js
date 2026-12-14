// AutoCI frontend: calls the REST API and shows the results.
// Server data is always inserted with textContent, never innerHTML,
// so a folder name or YAML line can't inject HTML or scripts into the page.

const $ = (id) => document.getElementById(id);

let lastSource = null; // { projectPath } or { repository }
let lastRecommendation = null;
let aiRequestId = 0; // ignores AI answers that arrive after a newer analysis started

/** POSTs JSON and returns the parsed response, or throws with the server's error message. */
async function postJson(url, body) {
    const response = await fetch(url, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(body),
    });
    const data = await response.json().catch(() => ({}));
    if (!response.ok) {
        throw new Error(data.detail || data.title || `Request failed (${response.status})`);
    }
    return data;
}

function showMessage(text, isError = false) {
    $("message").textContent = text;
    $("message").className = isError ? "message error" : "message";
}

/** Disables a button while its request runs, so it can't be sent twice. */
async function withBusy(button, action) {
    button.disabled = true;
    try {
        await action();
    } catch (error) {
        showMessage(error.message, true);
    } finally {
        button.disabled = false;
    }
}

// --- Project source: local folder or GitHub repository ---

const isGitHub = () => document.querySelector('input[name="source"]:checked').value === "github";

for (const radio of document.querySelectorAll('input[name="source"]')) {
    radio.addEventListener("change", () => {
        $("project-label").textContent = isGitHub() ? "Repository (owner/name)" : "Project folder";
        $("project-path").placeholder = isGitHub() ? "octocat/hello-world" : "/path/to/project";
    });
}

/** The request fields naming the current project. */
function currentSource() {
    const value = $("project-path").value.trim();
    return isGitHub() ? { repository: value } : { projectPath: value };
}

const sameSource = (a, b) => JSON.stringify(a) === JSON.stringify(b);

// --- Analyze ---

const yesNo = (value) => (value ? "Yes" : "No");
const orNone = (value) => value ?? "Not detected";

function showAnalysis(project) {
    const rows = [
        ["Language", project.language],
        ["Build tool", project.buildTool],
        ["Framework", orNone(project.framework)],
        ["Testing", orNone(project.testFramework)],
        [project.language === "JAVASCRIPT" ? "Node.js version" : "Java version", orNone(project.runtimeVersion)],
        ["Tests", yesNo(project.hasTests)],
        ["Docker", yesNo(project.hasDocker)],
    ];
    const list = $("analysis");
    list.replaceChildren();
    for (const [label, value] of rows) {
        const dt = document.createElement("dt");
        const dd = document.createElement("dd");
        dt.textContent = label;
        dd.textContent = value;
        list.append(dt, dd);
    }
    $("analysis-section").hidden = false;
    $("generate-button").hidden = !project.supported;
    showMessage(project.supported ? "" : "AutoCI supports Java + Maven and Node.js + npm projects.", !project.supported);
}

$("analyze-form").addEventListener("submit", (event) => {
    event.preventDefault();
    const button = event.submitter;
    withBusy(button, async () => {
        showMessage("");
        $("workflow-section").hidden = true;
        startCIStatus({}); // hide the previous project's CI status
        lastSource = currentSource();
        lastRecommendation = null;
        $("pull-request-result").replaceChildren();
        showAnalysis(await postJson("/api/projects/analyze", lastSource));
        startCIStatus(lastSource);
        loadAIInsights(lastSource); // not awaited: scanner results show without waiting for AI
    });
});

// --- CI status (GitHub only; read-only) ---

const STATE_LABELS = {
    SUCCESS: "✓ Passed", FAILURE: "✗ Failed", CANCELLED: "Cancelled", SKIPPED: "Skipped",
    RUNNING: "● Running", QUEUED: "○ Queued", NEEDS_ACTION: "! Needs approval", UNKNOWN: "Unknown",
};
const REFRESH_MS = 60_000; // anonymous GitHub access allows 60 requests an hour
let ciTimer = null;

async function getJson(url) {
    const response = await fetch(url);
    const data = await response.json().catch(() => ({}));
    if (!response.ok) {
        throw new Error(data.detail || data.title || `Request failed (${response.status})`);
    }
    return data;
}

function stateBadge(state) {
    const badge = document.createElement("span");
    badge.className = `state ${state}`;
    badge.textContent = STATE_LABELS[state] ?? state;
    return badge;
}

/** A link to GitHub, only if the address is plain https. */
function gitHubLink(url, text) {
    if (!url || !url.startsWith("https://")) return document.createTextNode("");
    const link = document.createElement("a");
    link.href = url;
    link.textContent = text;
    link.target = "_blank";
    link.rel = "noopener noreferrer";
    return link;
}

function startCIStatus(source) {
    clearTimeout(ciTimer);
    $("ci-section").hidden = !source.repository;
    $("ci-runs").replaceChildren();
    if (source.repository) refreshCIStatus();
}

async function refreshCIStatus() {
    clearTimeout(ciTimer);
    const repository = lastSource?.repository;
    if (!repository) return;
    $("ci-status").textContent = "Loading…";
    try {
        const status = await getJson(`/api/github/runs?repository=${encodeURIComponent(repository)}`);
        if (repository !== lastSource?.repository) return; // another project was analyzed meanwhile
        showRuns(status.runs);
        const active = status.runs.some((run) => run.state === "RUNNING" || run.state === "QUEUED");
        $("ci-status").textContent = status.runs.length === 0
            ? "No GitHub Actions runs yet."
            : `Updated ${new Date().toLocaleTimeString()}${active ? " · refreshing every minute while runs are active" : ""}`;
        if (active) ciTimer = setTimeout(refreshCIStatus, REFRESH_MS);
    } catch (error) {
        $("ci-status").textContent = `CI status not available: ${error.message}`;
    }
}

function showRuns(runs) {
    const list = $("ci-runs");
    list.replaceChildren();
    for (const run of runs) {
        const li = document.createElement("li");
        const details = document.createElement("span");
        details.textContent = `${run.workflow} · ${run.title ?? ""} · ${run.branch} @ ${run.commit} · ${run.event} · `;
        const jobsButton = document.createElement("button");
        jobsButton.type = "button";
        jobsButton.className = "secondary";
        jobsButton.textContent = "Jobs";
        const jobs = document.createElement("ul");
        jobs.className = "jobs";
        jobsButton.addEventListener("click", () => withBusy(jobsButton, () => showJobs(run.id, jobs)));
        li.append(stateBadge(run.state), details, gitHubLink(run.url, "open on GitHub"), " ", jobsButton, jobs);
        list.append(li);
    }
}

async function showJobs(runId, target) {
    const repository = encodeURIComponent(lastSource.repository);
    const jobs = await getJson(`/api/github/runs/${runId}/jobs?repository=${repository}`);
    target.replaceChildren();
    for (const job of jobs) {
        const li = document.createElement("li");
        const failed = job.failedSteps.length ? ` · failed step: ${job.failedSteps.join(", ")}` : "";
        li.append(stateBadge(job.state), document.createTextNode(`${job.name}${failed} `), gitHubLink(job.url, "log"));
        if (job.state === "FAILURE") {
            const button = document.createElement("button");
            button.type = "button";
            button.className = "secondary";
            button.textContent = "Analyze failure";
            const report = document.createElement("div");
            button.addEventListener("click", () => withBusy(button, async () => {
                report.replaceChildren(renderReport(await getJson(
                    `/api/github/jobs/${job.id}/failure?repository=${repository}`),
                    { repository: lastSource.repository, jobId: job.id }));
            }));
            li.append(" ", button, report);
        }
        target.append(li);
    }
    if (jobs.length === 0) target.textContent = "No jobs.";
}

$("ci-refresh-button").addEventListener("click", (event) => {
    withBusy(event.currentTarget, refreshCIStatus);
});

// --- Failure analysis (deterministic; the server masks secrets) ---

/** Shows a failure report; `source` ({ log } or { repository, jobId }) lets the user ask AI about it. */
function renderReport(report, source) {
    const box = document.createElement("div");
    box.className = "report";
    const title = document.createElement("p");
    title.className = report.category === "NO_FAILURE_FOUND" ? "status-ok" : "status-bad";
    title.textContent = report.title + (report.failedStep ? ` in step "${report.failedStep}"` : "");
    const hint = document.createElement("p");
    hint.textContent = report.hint;
    box.append(title, hint,
        issueList("Failing tests", report.failedTests, "errors"),
        issueList("Error lines", report.errorLines, "errors"));
    if (report.excerpt.length) {
        const heading = document.createElement("h3");
        heading.textContent = "Log excerpt";
        const pre = document.createElement("pre");
        pre.textContent = report.excerpt.join("\n");
        box.append(heading, pre);
    }
    if (report.truncated) {
        const note = document.createElement("p");
        note.className = "hint";
        note.textContent = "The log was very large: only its end was analyzed.";
        box.append(note);
    }
    if (report.category !== "NO_FAILURE_FOUND") {
        const button = document.createElement("button");
        button.type = "button";
        button.className = "secondary";
        button.textContent = "Ask AI to explain";
        const output = document.createElement("div");
        output.setAttribute("aria-live", "polite");
        button.addEventListener("click", () => withBusy(button, async () => {
            output.textContent = "Asking AI…";
            try {
                const result = await postJson("/api/ai/explain-failure", source);
                output.replaceChildren(renderExplanation(result.explanation));
            } catch (error) {
                output.textContent = `AI explanation not available: ${error.message}`;
            }
        }));
        box.append(button, output);
    }
    return box;
}

function renderExplanation(explanation) {
    const box = document.createElement("div");
    box.className = "explanation";
    const heading = document.createElement("h3");
    heading.textContent = `AI explanation (confidence: ${explanation.confidence.toLowerCase()})`;
    const summary = document.createElement("p");
    summary.textContent = explanation.summary;
    const cause = document.createElement("p");
    cause.textContent = explanation.likelyCause ? `Likely cause: ${explanation.likelyCause}` : "";
    box.append(heading, summary, cause);
    for (const fix of explanation.fixes) {
        const title = document.createElement("h4");
        title.textContent = fix.title || "Suggested fix";
        box.append(title);
        for (const warning of fix.warnings) {
            const p = document.createElement("p");
            p.className = "status-bad";
            p.textContent = `⚠ AutoCI warning: ${warning}`;
            box.append(p);
        }
        if (fix.details) {
            const pre = document.createElement("pre");
            pre.textContent = fix.details;
            box.append(pre);
        }
    }
    const note = document.createElement("p");
    note.className = "hint";
    note.textContent = "Generated by AI and may be wrong. Suggestions only: AutoCI never changes your code. Review before applying.";
    box.append(note);
    return box;
}

$("log-button").addEventListener("click", (event) => {
    withBusy(event.currentTarget, async () => {
        const report = await postJson("/api/logs/analyze", { log: $("log-input").value });
        $("log-report").replaceChildren(renderReport(report, { log: $("log-input").value }));
    });
});

// --- AI insights (optional: AI may be off or slow) ---

async function loadAIInsights(source) {
    const requestId = ++aiRequestId;
    $("ai-section").hidden = false;
    $("ai-result").hidden = true;
    $("recommend-result").hidden = true;
    $("recommend-status").textContent = "";
    $("ai-status").textContent = "Asking AI…";
    try {
        const analysis = await postJson("/api/ai/analyze", source);
        if (requestId !== aiRequestId) return;
        $("ai-summary").textContent = analysis.summary;
        $("ai-type").textContent = analysis.projectType;
        const list = $("ai-observations");
        list.replaceChildren();
        for (const observation of analysis.observations) {
            const li = document.createElement("li");
            li.textContent = observation;
            list.append(li);
        }
        $("ai-status").textContent = "";
        $("ai-result").hidden = false;
    } catch (error) {
        if (requestId !== aiRequestId) return;
        $("ai-status").textContent = `AI insights not available: ${error.message}`;
    }
}

// --- AI recommendations (on request: a second AI call takes time) ---

const TRIGGER_NAMES = { PUSH: "push", PULL_REQUEST: "pull request" };

/** Shows true/false as Yes/No, and null as "No opinion". */
const opinion = (value) => (value === null || value === undefined ? "No opinion" : yesNo(value));

function showRecommendation(rec) {
    const rows = [
        ["Triggers", rec.triggers.length ? rec.triggers.map((t) => TRIGGER_NAMES[t]).join(", ") : "No opinion"],
        ["Runtime version", rec.runtimeVersion ?? "No opinion"],
        ["Run tests", opinion(rec.runTests)],
        ["Dependency cache", opinion(rec.useCache)],
        ["Test command", rec.testCommand ?? "No opinion"],
        ["Build command", rec.buildCommand ?? "No opinion"],
    ];
    const list = $("recommendations");
    list.replaceChildren();
    for (const [label, value] of rows) {
        const dt = document.createElement("dt");
        const dd = document.createElement("dd");
        dt.textContent = label;
        dd.textContent = value;
        list.append(dt, dd);
    }
    const reasons = $("recommend-reasons");
    reasons.replaceChildren();
    for (const reason of rec.reasons) {
        const li = document.createElement("li");
        li.textContent = reason;
        reasons.append(li);
    }
    $("recommend-result").hidden = false;
}

$("recommend-button").addEventListener("click", (event) => {
    const source = lastSource;
    withBusy(event.currentTarget, async () => {
        $("recommend-status").textContent = "Asking AI…";
        $("recommend-result").hidden = true;
        try {
            const rec = await postJson("/api/ai/recommend", source);
            if (!sameSource(source, lastSource)) return; // a different project was analyzed meanwhile
            $("recommend-status").textContent = "";
            lastRecommendation = rec;
            showRecommendation(rec);
        } catch (error) {
            $("recommend-status").textContent = `AI recommendations not available: ${error.message}`;
        }
    });
});

// --- Generate ---

/** Generates the CI. With a recommendation, the server's Rules Engine decides what to use. */
async function generate(recommendation) {
    const result = await postJson("/api/ci/generate", { ...lastSource, recommendation });
    $("workflow-path").textContent = result.file.path;
    $("workflow").value = result.file.content;
    $("workflow-section").hidden = false;
    $("pull-request-button").hidden = !lastSource.repository;
    $("pull-request-result").replaceChildren();
    showDecisions(result.decisions);
    showValidation(result.validation);
}

function showDecisions(decisions) {
    const list = $("decision-list");
    list.replaceChildren();
    for (const d of decisions) {
        const li = document.createElement("li");
        li.className = d.accepted ? "accepted" : "rejected";
        li.textContent = `${d.accepted ? "✓ Used" : "✗ Rejected"}: ${d.setting} = ${d.suggested} (${d.reason})`;
        list.append(li);
    }
    $("decisions").hidden = decisions.length === 0;
}

$("generate-button").addEventListener("click", (event) => {
    withBusy(event.currentTarget, () => generate(null));
});

$("generate-ai-button").addEventListener("click", (event) => {
    withBusy(event.currentTarget, () => generate(lastRecommendation));
});

// --- Validate ---

function issueList(title, items, className) {
    const fragment = document.createDocumentFragment();
    if (items.length === 0) return fragment;
    const heading = document.createElement("h3");
    heading.textContent = title;
    const list = document.createElement("ul");
    list.className = className;
    for (const item of items) {
        const li = document.createElement("li");
        li.textContent = item;
        list.append(li);
    }
    fragment.append(heading, list);
    return fragment;
}

function showValidation(result) {
    const status = document.createElement("p");
    status.className = result.valid ? "status-ok" : "status-bad";
    status.textContent = result.valid ? "✓ Workflow is valid" : "✗ Workflow has errors";
    $("validation").replaceChildren(
        status,
        issueList("Errors", result.errors, "errors"),
        issueList("Warnings", result.warnings, "warnings"));
}

$("validate-button").addEventListener("click", (event) => {
    withBusy(event.currentTarget, async () => {
        showValidation(await postJson("/api/ci/validate", { content: $("workflow").value }));
    });
});

// --- Copy and download (in the browser only; nothing is written on the server) ---

$("copy-button").addEventListener("click", async () => {
    try {
        await navigator.clipboard.writeText($("workflow").value);
        showMessage("Copied to clipboard.");
    } catch {
        showMessage("Could not copy; select the text and copy it manually.", true);
    }
});

$("download-button").addEventListener("click", () => {
    const blob = new Blob([$("workflow").value], { type: "text/yaml" });
    const link = document.createElement("a");
    link.href = URL.createObjectURL(blob);
    link.download = "ci.yml";
    link.click();
    URL.revokeObjectURL(link.href);
});

// --- Pull request (GitHub only; nothing happens without the user's confirmation) ---

$("pull-request-button").addEventListener("click", (event) => {
    const repository = lastSource.repository;
    const approved = confirm(
        `Create a new branch and pull request in ${repository} with the workflow shown?\n\n` +
        "Nothing changes on the default branch until you merge the pull request on GitHub.");
    if (!approved) return;
    withBusy(event.currentTarget, async () => {
        const result = await postJson("/api/github/pull-request", { repository, content: $("workflow").value });
        const message = document.createElement("span");
        message.className = "status-ok";
        message.textContent = "✓ Pull request created: ";
        const link = document.createElement("a");
        // Only ever link to an https address, never e.g. a javascript: URL.
        link.href = result.url.startsWith("https://") ? result.url : "#";
        link.textContent = result.url;
        link.target = "_blank";
        link.rel = "noopener noreferrer";
        $("pull-request-result").replaceChildren(message, link);
    });
});
