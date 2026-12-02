const form = document.querySelector("#answer-form");
const answerInput = document.querySelector("#answer-input");
const submitButton = document.querySelector("#submit-button");
const restartButton = document.querySelector("#restart-button");
const feedback = document.querySelector("#feedback");

async function requestJson(url, options = {}) {
  const response = await fetch(url, {
    ...options,
    headers: { "Content-Type": "application/json", ...(options.headers || {}) }
  });
  const body = await response.json();
  if (!response.ok) {
    throw new Error(body.error || "The request could not be completed.");
  }
  return body;
}

function render(state) {
  document.querySelector("#question-text").textContent = state.currentQuestion.text;
  document.querySelector("#round-label").textContent = state.complete
    ? "DIVE COMPLETE"
    : `ROUND ${state.roundNumber} OF 7`;
  document.querySelector("#depth-value").textContent = `${state.drillingDepthMeters} m`;
  document.querySelector("#depth-number").textContent = state.drillingDepthMeters;
  document.querySelector("#history-count").textContent = `${state.roundsCompleted} / 7`;

  const progress = state.roundsCompleted / 7 * 100;
  document.querySelector("#progress-fill").style.width = `${progress}%`;
  const progressBar = document.querySelector("#progress-bar");
  progressBar.setAttribute("aria-valuenow", state.roundsCompleted);
  document.querySelector("#drill").style.setProperty(
    "--drill-offset",
    `${Math.min(200, state.roundsCompleted / 7 * 200)}px`
  );

  const historyList = document.querySelector("#history-list");
  historyList.replaceChildren();
  if (state.answerHistory.length === 0) {
    const emptyItem = document.createElement("li");
    emptyItem.className = "history-empty";
    emptyItem.textContent = "Your correct answers will appear here.";
    historyList.append(emptyItem);
  } else {
    state.answerHistory.forEach((record, index) => {
      const item = document.createElement("li");
      item.className = "history-item";

      const round = document.createElement("span");
      round.className = "history-round";
      round.textContent = `R${index + 1}`;

      const answer = document.createElement("span");
      answer.className = "history-answer";
      answer.textContent = record.answerText;

      const points = document.createElement("span");
      points.className = "history-points";
      points.textContent = `+${record.pointsEarned} m`;

      item.append(round, answer, points);
      historyList.append(item);
    });
  }

  answerInput.disabled = state.complete;
  submitButton.disabled = state.complete;
  if (state.complete) {
    feedback.textContent = `You drilled ${state.drillingDepthMeters} m. Dive complete.`;
    feedback.classList.remove("is-wrong");
  }
}

function showError(message) {
  feedback.textContent = message;
  feedback.classList.add("is-wrong");
}

form.addEventListener("submit", async (event) => {
  event.preventDefault();
  const answer = answerInput.value.trim();
  if (!answer) return;

  submitButton.disabled = true;
  feedback.textContent = "";
  feedback.classList.remove("is-wrong");
  try {
    const result = await requestJson("/api/answer", {
      method: "POST",
      body: JSON.stringify({ answer })
    });
    render(result);
    if (result.correct) {
      feedback.textContent = result.complete
        ? `+${result.pointsEarned} m · Dive complete.`
        : `Correct · +${result.pointsEarned} m`;
      answerInput.value = "";
    } else {
      feedback.textContent = "That answer is not in this question's answer bank. Try another.";
      feedback.classList.add("is-wrong");
    }
  } catch (error) {
    showError(error.message);
  } finally {
    if (!answerInput.disabled) submitButton.disabled = false;
    answerInput.focus();
  }
});

restartButton.addEventListener("click", async () => {
  restartButton.disabled = true;
  try {
    const state = await requestJson("/api/restart", { method: "POST", body: "{}" });
    render(state);
    feedback.textContent = "New dive started.";
    feedback.classList.remove("is-wrong");
    answerInput.value = "";
    answerInput.focus();
  } catch (error) {
    showError(error.message);
  } finally {
    restartButton.disabled = false;
  }
});

requestJson("/api/state")
  .then(render)
  .then(() => answerInput.focus())
  .catch((error) => {
    document.querySelector("#question-text").textContent = "Drillion could not load.";
    showError(error.message);
  });
