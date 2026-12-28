import { generatePuzzle } from "./puzzle.js";

self.onmessage = ({ data }) => {
    self.postMessage(generatePuzzle(data.size, data.difficulty));
};
