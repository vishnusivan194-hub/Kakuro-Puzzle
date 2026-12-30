// Creates test input with the real generator. The "solution" property is removed.
import { generatePuzzle } from "../../js/puzzle.js";

const clean = grid => grid.map(row => row.map(({ type, down, right }) =>
    type === "clue" ? { type, down, right } : { type }));
const out = (name, expect, grid) => console.log(JSON.stringify({ name, expect, grid }));

for (const size of [6, 10, 16, 20, 30]) {
    for (const level of ["easy", "normal", "hard"]) {
        out(`${size} ${level}`, true, clean(generatePuzzle(size, level)));
    }
}

// Unsolvable: change one clue so across and down totals no longer match
const broken = clean(generatePuzzle(6, "normal"));
const clue = broken.flat().find(c => c.type === "clue" && c.right);
clue.right += clue.right > 10 ? -1 : 1;
out("unsolvable", false, broken);
