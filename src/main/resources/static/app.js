/* =========================================================
   HireReady — app.js
   Talks to the Spring Boot backend and drives the 4-step flow:
   Upload -> Analysis -> Interview -> Report
   ========================================================= */

const state = {
  sessionId: null,
  targetRole: "",
  experienceLevel: "fresher",
  focusAreas: ["technical", "project", "behavioral"],
  questions: [],
  currentIndex: 0,
  evaluations: {}, // question_id -> evaluation object
};

const el = (id) => document.getElementById(id);

const dom = {
  apiBaseInput: el("apiBaseInput"),
  stepperList: el("stepperList"),

  // Upload screen
  uploadForm: el("uploadForm"),
  dropzone: el("dropzone"),
  resumeFile: el("resumeFile"),
  dropzoneFilename: el("dropzoneFilename"),
  targetRole: el("targetRole"),
  experienceLevel: el("experienceLevel"),
  focusAreaGroup: el("focusAreaGroup"),
  numQuestions: el("numQuestions"),
  numQuestionsValue: el("numQuestionsValue"),

  // Analysis screen
  analysisCard: el("analysisCard"),
  toInterviewBtn: el("toInterviewBtn"),

  // Interview screen
  progressFill: el("progressFill"),
  progressLabel: el("progressLabel"),
  categoryBadge: el("categoryBadge"),
  whyAsked: el("whyAsked"),
  questionText: el("questionText"),
  answerInput: el("answerInput"),
  submitAnswerBtn: el("submitAnswerBtn"),
  skipQuestionBtn: el("skipQuestionBtn"),
  feedbackPanel: el("feedbackPanel"),
  feedbackScore: el("feedbackScore"),
  feedbackVerdict: el("feedbackVerdict"),
  whatWorkedList: el("whatWorkedList"),
  whatImproveList: el("whatImproveList"),
  modelAnswerSnippet: el("modelAnswerSnippet"),
  nextQuestionBtn: el("nextQuestionBtn"),

  // Report screen
  reportHeadline: el("reportHeadline"),
  gaugeValueCircle: el("gaugeValueCircle"),
  gaugeNumber: el("gaugeNumber"),
  topStrengthsList: el("topStrengthsList"),
  priorityImprovementsList: el("priorityImprovementsList"),
  nextStepsList: el("nextStepsList"),
  breakdownList: el("breakdownList"),
  restartBtn: el("restartBtn"),

  loadingOverlay: el("loadingOverlay"),
  loadingText: el("loadingText"),
  toast: el("toast"),
};

/* ---------------------------------------------------------
   Helpers: API base, loading, toast, screen switching
   --------------------------------------------------------- */
function apiBase() {
  return dom.apiBaseInput.value.replace(/\/$/, "");
}

function showLoading(message) {
  dom.loadingText.textContent = message || "Working...";
  dom.loadingOverlay.classList.remove("hidden");
}

function hideLoading() {
  dom.loadingOverlay.classList.add("hidden");
}

let toastTimer = null;
function showToast(message, isError = false) {
  dom.toast.textContent = message;
  dom.toast.classList.toggle("is-error", isError);
  dom.toast.classList.add("is-visible");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => dom.toast.classList.remove("is-visible"), 4200);
}

async function apiCall(path, options = {}) {
  const url = `${apiBase()}${path}`;
  let response;
  try {
    response = await fetch(url, options);
  } catch (networkError) {
    throw new Error(
      `Couldn't reach the backend at ${apiBase()}. Is the Java server running?`
    );
  }
  if (!response.ok) {
    let detail = `Request failed (${response.status})`;
    try {
      const body = await response.json();
      detail = body.detail || detail;
    } catch (_) {
      /* ignore parse errors on error body */
    }
    throw new Error(detail);
  }
  return response.json();
}

const SCREEN_ORDER = ["upload", "analysis", "interview", "report"];

function goToScreen(name) {
  SCREEN_ORDER.forEach((screenName, index) => {
    const section = el(`screen-${screenName}`);
    const stepEl = dom.stepperList.querySelector(`[data-step="${index + 1}"]`);
    const isActive = screenName === name;
    section.classList.toggle("is-active", isActive);
    stepEl.classList.toggle("is-active", isActive);
    stepEl.classList.toggle("is-done", SCREEN_ORDER.indexOf(name) > index);
  });
  window.scrollTo({ top: 0, behavior: "smooth" });
}

/* ---------------------------------------------------------
   Upload screen
   --------------------------------------------------------- */
dom.dropzone.addEventListener("click", () => dom.resumeFile.click());

dom.dropzone.addEventListener("dragover", (event) => {
  event.preventDefault();
  dom.dropzone.classList.add("is-drag");
});
dom.dropzone.addEventListener("dragleave", () => dom.dropzone.classList.remove("is-drag"));
dom.dropzone.addEventListener("drop", (event) => {
  event.preventDefault();
  dom.dropzone.classList.remove("is-drag");
  if (event.dataTransfer.files.length) {
    dom.resumeFile.files = event.dataTransfer.files;
    updateDropzoneLabel();
  }
});

dom.resumeFile.addEventListener("change", updateDropzoneLabel);

function updateDropzoneLabel() {
  const file = dom.resumeFile.files[0];
  dom.dropzoneFilename.textContent = file ? `Selected: ${file.name}` : "";
}

dom.focusAreaGroup.addEventListener("click", (event) => {
  const chip = event.target.closest(".chip-toggle");
  if (!chip) return;
  chip.classList.toggle("is-on");
  state.focusAreas = [...dom.focusAreaGroup.querySelectorAll(".chip-toggle.is-on")].map(
    (c) => c.dataset.value
  );
});

dom.numQuestions.addEventListener("input", () => {
  dom.numQuestionsValue.textContent = dom.numQuestions.value;
});

dom.uploadForm.addEventListener("submit", async (event) => {
  event.preventDefault();

  const file = dom.resumeFile.files[0];
  if (!file) {
    showToast("Please choose a resume file first.", true);
    return;
  }
  if (state.focusAreas.length === 0) {
    showToast("Pick at least one focus area.", true);
    return;
  }

  state.targetRole = dom.targetRole.value.trim();
  state.experienceLevel = dom.experienceLevel.value;

  const formData = new FormData();
  formData.append("file", file);

  try {
    showLoading("Reading your resume...");
    const uploadResult = await apiCall("/api/upload-resume", {
      method: "POST",
      body: formData,
    });
    state.sessionId = uploadResult.session_id;

    showLoading("Analyzing your resume against the target role...");
    const analysis = await apiCall("/api/analyze-resume", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        session_id: state.sessionId,
        target_role: state.targetRole,
      }),
    });

    renderAnalysis(analysis);
    goToScreen("analysis");
  } catch (error) {
    showToast(error.message, true);
  } finally {
    hideLoading();
  }
});

/* ---------------------------------------------------------
   Analysis screen
   --------------------------------------------------------- */
function renderAnalysis(analysis) {
  const skillChips = (analysis.key_skills || [])
    .map((skill) => `<span class="skill-chip">${escapeHtml(skill)}</span>`)
    .join("");

  const strengths = (analysis.strengths || [])
    .map((s) => `<li>${escapeHtml(s)}</li>`)
    .join("");

  const gaps = (analysis.gaps || []).map((g) => `<li>${escapeHtml(g)}</li>`).join("");

  const tips = (analysis.resume_improvement_tips || [])
    .map((t) => `<li>${escapeHtml(t)}</li>`)
    .join("");

  dom.analysisCard.innerHTML = `
    <p class="summary-text">${escapeHtml(analysis.candidate_summary || "")}</p>
    <div class="skill-chips">${skillChips}</div>
    <div class="analysis-columns">
      <div>
        <h3>Strengths</h3>
        <ul>${strengths || "<li>—</li>"}</ul>
      </div>
      <div>
        <h3>Gaps to address</h3>
        <ul>${gaps || "<li>—</li>"}</ul>
      </div>
    </div>
    <div class="tips-box">
      <h3>Resume tips</h3>
      <ul>${tips || "<li>—</li>"}</ul>
    </div>
  `;
}

dom.toInterviewBtn.addEventListener("click", async () => {
  try {
    showLoading("Generating interview questions from your resume...");
    const result = await apiCall("/api/generate-questions", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        session_id: state.sessionId,
        target_role: state.targetRole,
        experience_level: state.experienceLevel,
        num_questions: Number(dom.numQuestions.value),
        focus_areas: state.focusAreas,
      }),
    });

    state.questions = result.questions;
    state.currentIndex = 0;
    state.evaluations = {};

    renderQuestion();
    goToScreen("interview");
  } catch (error) {
    showToast(error.message, true);
  } finally {
    hideLoading();
  }
});

/* ---------------------------------------------------------
   Interview screen
   --------------------------------------------------------- */
function renderQuestion() {
  const total = state.questions.length;
  const question = state.questions[state.currentIndex];

  dom.progressFill.style.width = `${(state.currentIndex / total) * 100}%`;
  dom.progressLabel.textContent = `Question ${state.currentIndex + 1} of ${total}`;
  dom.categoryBadge.textContent = question.category || "general";
  dom.whyAsked.textContent = question.why_asked ? `Why this is asked: ${question.why_asked}` : "";
  dom.questionText.textContent = question.question;

  dom.answerInput.value = "";
  dom.answerInput.disabled = false;
  dom.submitAnswerBtn.disabled = false;
  dom.skipQuestionBtn.disabled = false;
  dom.feedbackPanel.hidden = true;
  dom.answerInput.focus();
}

dom.submitAnswerBtn.addEventListener("click", async () => {
  const answer = dom.answerInput.value.trim();
  if (!answer) {
    showToast("Type an answer before submitting — even a rough one.", true);
    return;
  }
  const question = state.questions[state.currentIndex];

  try {
    showLoading("Scoring your answer...");
    const evaluation = await apiCall("/api/evaluate-answer", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        session_id: state.sessionId,
        question_id: question.id,
        question: question.question,
        answer,
      }),
    });

    state.evaluations[question.id] = evaluation;
    renderFeedback(evaluation);
  } catch (error) {
    showToast(error.message, true);
  } finally {
    hideLoading();
  }
});

function renderFeedback(evaluation) {
  dom.answerInput.disabled = true;
  dom.submitAnswerBtn.disabled = true;
  dom.skipQuestionBtn.disabled = true;

  dom.feedbackScore.textContent = evaluation.score ?? "–";
  dom.feedbackVerdict.textContent = evaluation.verdict || "";

  dom.whatWorkedList.innerHTML = (evaluation.what_worked || [])
    .map((point) => `<li>${escapeHtml(point)}</li>`)
    .join("") || "<li>—</li>";

  dom.whatImproveList.innerHTML = (evaluation.what_to_improve || [])
    .map((point) => `<li>${escapeHtml(point)}</li>`)
    .join("") || "<li>—</li>";

  dom.modelAnswerSnippet.textContent = evaluation.model_answer_snippet || "";

  dom.nextQuestionBtn.textContent =
    state.currentIndex < state.questions.length - 1 ? "Next question →" : "See my report →";

  dom.feedbackPanel.hidden = false;
}

dom.skipQuestionBtn.addEventListener("click", () => {
  advanceQuestion();
});

dom.nextQuestionBtn.addEventListener("click", () => {
  advanceQuestion();
});

async function advanceQuestion() {
  const isLast = state.currentIndex >= state.questions.length - 1;
  if (isLast) {
    await loadFinalReport();
    return;
  }
  state.currentIndex += 1;
  renderQuestion();
}

/* ---------------------------------------------------------
   Report screen
   --------------------------------------------------------- */
const GAUGE_CIRCUMFERENCE = 2 * Math.PI * 86;
dom.gaugeValueCircle.setAttribute("stroke-dasharray", GAUGE_CIRCUMFERENCE.toFixed(1));
dom.gaugeValueCircle.setAttribute("stroke-dashoffset", GAUGE_CIRCUMFERENCE.toFixed(1));

async function loadFinalReport() {
  if (Object.keys(state.evaluations).length === 0) {
    showToast("Answer at least one question before viewing your report.", true);
    return;
  }
  try {
    showLoading("Building your readiness report...");
    const report = await apiCall("/api/final-report", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ session_id: state.sessionId }),
    });
    renderReport(report);
    goToScreen("report");
  } catch (error) {
    showToast(error.message, true);
  } finally {
    hideLoading();
  }
}

function renderReport(report) {
  const summary = report.summary || {};
  const score = Math.max(0, Math.min(100, summary.overall_readiness_score ?? 0));

  dom.reportHeadline.textContent = summary.headline || "";

  const offset = GAUGE_CIRCUMFERENCE * (1 - score / 100);
  // small delay so the CSS transition is visible on screen change
  requestAnimationFrame(() => {
    dom.gaugeValueCircle.setAttribute("stroke-dashoffset", offset.toFixed(1));
  });
  animateNumber(dom.gaugeNumber, score);

  dom.topStrengthsList.innerHTML = (summary.top_strengths || [])
    .map((s) => `<li>${escapeHtml(s)}</li>`)
    .join("") || "<li>—</li>";

  dom.priorityImprovementsList.innerHTML = (summary.priority_improvements || [])
    .map((s) => `<li>${escapeHtml(s)}</li>`)
    .join("") || "<li>—</li>";

  dom.nextStepsList.innerHTML = (summary.next_steps || [])
    .map((s) => `<li>${escapeHtml(s)}</li>`)
    .join("") || "<li>—</li>";

  dom.breakdownList.innerHTML = (report.evaluations || [])
    .map(
      (e) => `
      <div class="breakdown-item">
        <span class="breakdown-question">${escapeHtml(e.question || "")}</span>
        <span class="breakdown-score">${e.score ?? "–"}/10</span>
      </div>
    `
    )
    .join("");
}

function animateNumber(target, endValue) {
  const duration = 800;
  const start = performance.now();
  function tick(now) {
    const progress = Math.min(1, (now - start) / duration);
    target.textContent = Math.round(progress * endValue);
    if (progress < 1) requestAnimationFrame(tick);
  }
  requestAnimationFrame(tick);
}

dom.restartBtn.addEventListener("click", () => {
  state.sessionId = null;
  state.questions = [];
  state.currentIndex = 0;
  state.evaluations = {};
  dom.uploadForm.reset();
  dom.dropzoneFilename.textContent = "";
  dom.numQuestionsValue.textContent = "6";
  goToScreen("upload");
});

/* ---------------------------------------------------------
   Utility
   --------------------------------------------------------- */
function escapeHtml(str) {
  const div = document.createElement("div");
  div.textContent = String(str ?? "");
  return div.innerHTML;
}
