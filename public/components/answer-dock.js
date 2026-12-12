/** Owns answer entry, countdown display, and submission event handling. */
export class AnswerDock {
  constructor(form, input, submitButton, timerElement, messageElement) {
    this.form = form;
    this.input = input;
    this.submitButton = submitButton;
    this.timerElement = timerElement;
    this.messageElement = messageElement;
    this.suggestionPanel = form.querySelector("#answer-suggestion");
    this.suggestionLabel = form.querySelector("#suggested-answer");
    this.submitHandler = null;
    this.active = false;
    this.onSubmitEvent = (event) => {
      event.preventDefault();
      if (!this.active) return;
      const answer = this.input.value.trim();
      if (answer) this.submitHandler?.(answer);
    };
    this.form.addEventListener("submit", this.onSubmitEvent);
    this.onInput = () => this.clearSuggestion();
    this.input.addEventListener("input", this.onInput);
  }

  onSubmit(handler) {
    this.submitHandler = handler;
    return () => { this.submitHandler = null; };
  }

  setActive(active) {
    this.active = active;
    this.form.classList.toggle("is-active", active);
    this.clearSuggestion();
    this.input.disabled = !active;
    this.submitButton.disabled = !active;
    if (active) this.input.focus({ preventScroll: true });
  }

  showSuggestion(original, answer) {
    this.input.value = answer;
    this.suggestionPanel.hidden = false;
    this.suggestionLabel.textContent = `“${original}” → corrects to “${answer}”`;
  }

  clearSuggestion() {
    this.suggestionPanel.hidden = true;
    this.suggestionLabel.textContent = "";
  }

  setCountdown(seconds) {
    this.timerElement.textContent = String(seconds);
    this.timerElement.classList.toggle("is-urgent", seconds <= 5);
  }

  clearInput() { this.input.value = ""; }
  showMessage(message) { this.messageElement.textContent = message; }
  clearMessage() { this.messageElement.textContent = ""; }

  destroy() {
    this.form.removeEventListener("submit", this.onSubmitEvent);
    this.input.removeEventListener("input", this.onInput);
    this.submitHandler = null;
  }
}
