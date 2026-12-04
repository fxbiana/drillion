import { GameApi } from "./services/game-api.js";
import { GameFlowController } from "./game-flow-controller.js";
import { GameViewport } from "./components/game-viewport.js";

const viewport = new GameViewport(document.querySelector("#game-viewport"));
const gameFlow = new GameFlowController(new GameApi(), viewport);

gameFlow.start();
window.addEventListener("pagehide", () => gameFlow.destroy(), { once: true });
