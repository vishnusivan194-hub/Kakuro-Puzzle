

import { checkPuzzle } from "./game/validator.js";

const $ = id => document.getElementById(id);

const board = $("board");

const SIZES = [6, 10, 16, 20, 30];
const DIFFICULTIES = ["easy", "normal", "hard"];

let level = {
    size: 6,
    difficulty: "easy"
};

let puzzle = null;
let selected = null;
let noteMode = false;

let undoStack = [];
let redoStack = [];

let seconds = 0;
let clock = null;

let worker = null;

const label = ({ size, difficulty }) =>
    `${size}x${size} ${difficulty[0].toUpperCase() + difficulty.slice(1)} Kakuro`;

function showTime() {
    const two = n => String(n).padStart(2, "0");

    $("timer").textContent =
        `${two(Math.floor(seconds / 60))}:${two(seconds % 60)}`;
}

function startClock() {
    clearInterval(clock);

    clock = setInterval(() => {
        seconds++;
        showTime();
    }, 1000);
}

function setBusy(busy) {
    document.querySelectorAll(".play button").forEach(button => {
        button.disabled = busy;
    });
}

function newPuzzle() {
    worker?.terminate();

    clearInterval(clock);

    puzzle = null;
    selected = null;

    board.innerHTML = "";

    seconds = 0;
    showTime();

    setBusy(true);

    $("title").textContent = label(level);
    $("message").textContent = "Generating puzzle…";

    worker = new Worker(
        new URL("./worker.js", import.meta.url),
        { type: "module" }
    );

    worker.onmessage = ({ data }) => {
        puzzle = data;

        undoStack = [];
        redoStack = [];

        setBusy(false);

        $("message").textContent = "";

        renderBoard();
        startClock();
    };

    worker.onerror = () => {
        $("message").textContent =
            "Could not generate. Open the project through a local server.";
    };

    worker.postMessage(level);
}

function renderBoard() {
    board.innerHTML = "";

    board.style.gridTemplateColumns =
        `repeat(${puzzle.length}, var(--size))`;

    const room = board.parentElement.parentElement.clientWidth - 30;

    const size = Math.max(
        30,
        Math.min(56, Math.floor(room / puzzle.length) - 2)
    );

    board.style.setProperty("--size", `${size}px`);

    puzzle.forEach((row, r) => {
        row.forEach((cell, c) => {

            const el = document.createElement(
                cell.type === "white" ? "button" : "div"
            );

            el.className = `cell ${cell.type}`;

            if (cell.type === "clue") {
                el.classList.add("split");

                el.innerHTML = `
                    <span class="down">${cell.down ?? ""}</span>
                    <span class="right">${cell.right ?? ""}</span>
                `;
            }

            if (cell.type === "white") {
                el.dataset.pos = `${r},${c}`;

                el.onclick = () => select(r, c);

                cell.el = el;

                drawCell(cell);
            }

            board.appendChild(el);

        });
    });
}

function drawCell(cell) {
    cell.el.textContent = cell.value || "";

    if (!cell.value && cell.notes?.length) {
        cell.el.innerHTML = `
            <span class="note">
                ${[1, 2, 3, 4, 5, 6, 7, 8, 9]
                    .map(d => `<span>${cell.notes.includes(d) ? d : ""}</span>`)
                    .join("")}
            </span>
        `;
    }
}

function select(row, col) {
    if (selected) {
        puzzle[selected.row][selected.col].el.classList.remove("selected");
    }

    selected = { row, col };

    const el = puzzle[row][col].el;

    el.classList.add("selected");
    el.focus();
}

function clearMarks() {
    board.querySelectorAll(".invalid").forEach(el => {
        el.classList.remove("invalid");
    });

    $("message").textContent = "";
}

const snapshot = cell => ({
    value: cell.value,
    notes: [...(cell.notes || [])]
});

function apply(row, col, state) {
    const cell = puzzle[row][col];

    Object.assign(cell, {
        value: state.value,
        notes: [...state.notes]
    });

    drawCell(cell);
    clearMarks();
}

function change(row, col, next) {
    undoStack.push({
        row,
        col,
        before: snapshot(puzzle[row][col]),
        after: next
    });

    redoStack = [];

    apply(row, col, next);
}

function enter(digit) {
    if (!puzzle || !selected) return;

    const { row, col } = selected;

    const now = snapshot(puzzle[row][col]);

    if (digit === 0) {
        change(row, col, {
            value: 0,
            notes: []
        });
    }

    else if (noteMode) {
        const notes = now.notes.includes(digit)
            ? now.notes.filter(d => d !== digit)
            : [...now.notes, digit];

        change(row, col, {
            value: 0,
            notes
        });
    }

    else {
        change(row, col, {
            value: digit,
            notes: now.notes
        });
    }

    if (checkPuzzle(puzzle).solved) {
        finish("Solved! Well done.");
    }
}

function finish(text) {
    clearInterval(clock);
    $("message").textContent = text;
}

function step(from, to, key) {
    const move = from.pop();

    if (!move) return;

    to.push(move);

    apply(move.row, move.col, move[key]);

    select(move.row, move.col);
}

$("undo").onclick = () => {
    step(undoStack, redoStack, "before");
};

$("redo").onclick = () => {
    step(redoStack, undoStack, "after");
};

$("erase").onclick = () => {
    enter(0);
};

$("notes").onclick = () => {
    noteMode = !noteMode;

    $("notes").setAttribute("aria-pressed", noteMode);
};

$("check").onclick = () => {
    clearMarks();

    const { invalid, empty, solved } = checkPuzzle(puzzle);

    invalid.forEach(pos => {
        board.querySelector(`[data-pos="${pos}"]`)
            .classList.add("invalid");
    });

    if (solved) {
        finish("Correct! Puzzle solved.");
    }

    else if (invalid.size) {
        $("message").textContent = "Red runs break a rule.";
    }

    else {
        $("message").textContent =
            `No mistakes by the rules so far. ${empty} cells left.`;
    }
};

$("hint").onclick = () => {
    const wrong = cell =>
        cell.type === "white" && cell.value !== cell.solution;

    let target = selected &&
        wrong(puzzle[selected.row][selected.col])
        ? selected
        : null;

    puzzle.forEach((row, r) => {
        row.forEach((cell, c) => {
            if (!target && wrong(cell)) {
                target = { row: r, col: c };
            }
        });
    });

    if (!target) return;

    select(target.row, target.col);

    change(target.row, target.col, {
        value: puzzle[target.row][target.col].solution,
        notes: []
    });

    if (checkPuzzle(puzzle).solved) {
        finish("Solved with hints.");
    }
};

$("solution").onclick = () => {
    puzzle.flat()
        .filter(cell => cell.type === "white")
        .forEach(cell => {
            cell.value = cell.solution;
            drawCell(cell);
        });

    undoStack = [];
    redoStack = [];

    clearMarks();

    finish("Solution shown.");
};

$("reset").onclick = () => {
    puzzle.flat()
        .filter(cell => cell.type === "white")
        .forEach(cell => {
            cell.value = 0;
            cell.notes = [];

            drawCell(cell);
        });

    undoStack = [];
    redoStack = [];

    seconds = 0;
    showTime();

    startClock();
    clearMarks();
};

$("newgame").onclick = newPuzzle;

for (let d = 1; d <= 9; d++) {
    const button = document.createElement("button");

    button.textContent = d;
    button.onclick = () => enter(d);

    $("pad").appendChild(button);
}

for (const size of SIZES) {
    for (const difficulty of DIFFICULTIES) {

        const button = document.createElement("button");

        button.textContent = label({ size, difficulty });

        if (
            size === level.size &&
            difficulty === level.difficulty
        ) {
            button.className = "current";
        }

        button.onclick = () => {
            document.querySelector("#levels .current")
                ?.classList.remove("current");

            button.className = "current";

            level = { size, difficulty };

            newPuzzle();
        };

        const item = document.createElement("li");

        item.appendChild(button);

        $("levels").appendChild(item);
    }
}

document.addEventListener("keydown", event => {
    if (!puzzle || !selected || event.ctrlKey || event.metaKey) {
        return;
    }

    if (/^[1-9]$/.test(event.key)) {
        enter(Number(event.key));
    }

    else if (
        event.key === "Backspace" ||
        event.key === "Delete"
    ) {
        enter(0);
    }

    else {
        const move = {
            ArrowUp: [-1, 0],
            ArrowDown: [1, 0],
            ArrowLeft: [0, -1],
            ArrowRight: [0, 1]
        }[event.key];

        if (!move) return;

        event.preventDefault();

        let { row, col } = selected;

        do {
            row += move[0];
            col += move[1];
        } while (
            puzzle[row]?.[col] &&
            puzzle[row][col].type !== "white"
        );

        if (puzzle[row]?.[col]) {
            select(row, col);
        }
    }
});

newPuzzle();

