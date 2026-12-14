// AutoCI frontend: calls the REST API and shows the results.
// Server data is always inserted with textContent, never innerHTML,
// so a folder name or YAML line can't inject HTML or scripts into the page.

const $ = (id) => document.getElementById(id);

let lastPath = "";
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

// --- Analyze ---

const yesNo = (value) => (value ? "Yes" : "No");
const orNone = (value) => value ?? "Not detected";

function showAnalysis(project) {
    const rows = [
        ["Language", project.language],
        ["Build tool", project.buildTool],
        ["Framework", orNone(project.framework)],
        ["Testing", orNone(project.testFramework)],
        ["Java version", orNone(project.javaVersion)],
        ["Tests folder", yesNo(project.hasTests)],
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
    showMessage(project.supported ? "" : "AutoCI currently supports Java + Maven projects only.", !project.supported);
}

$("analyze-form").addEventListener("submit", (event) => {
    event.preventDefault();
    const button = event.submitter;
    withBusy(button, async () => {
        showMessage("");
        $("workflow-section").hidden = true;
        lastPath = $("project-path").value.trim();
        showAnalysis(await postJson("/api/projects/analyze", { projectPath: lastPath }));
        loadAIInsights(lastPath); // not awaited: scanner results show without waiting for AI
    });
});

// --- AI insights (optional: AI may be off or slow) ---

async function loadAIInsights(projectPath) {
    const requestId = ++aiRequestId;
    $("ai-section").hidden = false;
    $("ai-result").hidden = true;
    $("recommend-result").hidden = true;
    $("recommend-status").textContent = "";
    $("ai-status").textContent = "Asking AI…";
    try {
        const analysis = await postJson("/api/ai/analyze", { projectPath });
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
        ["Java version", rec.javaVersion ?? "No opinion"],
        ["Run tests", opinion(rec.runTests)],
        ["Maven cache", opinion(rec.useMavenCache)],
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
    const projectPath = lastPath;
    withBusy(event.currentTarget, async () => {
        $("recommend-status").textContent = "Asking AI…";
        $("recommend-result").hidden = true;
        try {
            const rec = await postJson("/api/ai/recommend", { projectPath });
            if (projectPath !== lastPath) return; // a different project was analyzed meanwhile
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
    const result = await postJson("/api/ci/generate", { projectPath: lastPath, recommendation });
    $("workflow-path").textContent = result.file.path;
    $("workflow").value = result.file.content;
    $("workflow-section").hidden = false;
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
