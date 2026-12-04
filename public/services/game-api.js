/** Serializes browser requests to Drillion's authoritative Java game session. */
export class GameApi {
  constructor() {
    this.requestQueue = Promise.resolve();
  }

  getState() {
    return this.enqueue(() => this.requestJson("/api/state"));
  }

  submitAnswer(answer) {
    return this.enqueue(() => this.requestJson("/api/answer", {
      method: "POST",
      body: JSON.stringify({ answer })
    }));
  }

  timeout() {
    return this.enqueue(() => this.requestJson("/api/timeout", {
      method: "POST",
      body: "{}"
    }));
  }

  restart() {
    return this.enqueue(() => this.requestJson("/api/restart", {
      method: "POST",
      body: "{}"
    }));
  }

  enqueue(request) {
    const nextRequest = this.requestQueue.then(request, request);
    this.requestQueue = nextRequest.catch(() => undefined);
    return nextRequest;
  }

  async requestJson(url, options = {}) {
    const response = await fetch(url, {
      ...options,
      headers: { "Content-Type": "application/json", ...(options.headers || {}) }
    });
    const body = await response.json();
    if (!response.ok) throw new Error(body.error || "The request could not be completed.");
    return body;
  }
}
