// Draws the four boxes, asks the Java backend to solve, and replays its steps
const SOLVERS = [
    { id: "forward", name: "Constraint-Guided Backtracking", about: "Forward checking and sum pruning" },
    { id: "mrv", name: "MRV + Degree Backtracking", about: "Most restricted cell first" },
    { id: "parallel", name: "Parallel Heuristic-Guided Branch and Bound", about: "MRV, degree and best-first on several threads" },
    { id: "mitm", name: "Meet-in-the-Middle Branch and Bound", about: "Solves two halves, then matches them" }
];

const $ = id => document.getElementById(id);
let puzzle = null, result = null, position = 0, timer = null, elements = [], latest = 0, algorithm = "";

export function setPuzzle(next) {
    puzzle = next;
    result = null;
    pause();
    $("player").hidden = true;
    drawBoxes();
}

function drawBoxes() {
    $("solvers").innerHTML = "";
    SOLVERS.forEach((solver, k) => {
        const box = document.createElement("button");
        box.className = "box";
        box.innerHTML = `<strong>${solver.name}</strong><span>${solver.about}</span><em>Click to visualise</em>`;
        box.onclick = () => open(k, box);
        $("solvers").appendChild(box);
    });
}

// Only types and clues are sent: never the solution or the player's digits
const cleanGrid = grid => grid.map(row => row.map(({ type, down, right }) =>
    type === "clue" ? { type, down, right } : { type }));

async function open(k, box) {
    if (!puzzle) return;
    pause();
    result = null;
    $("player").hidden = true;
    const current = puzzle, request = ++latest;
    document.querySelectorAll(".box").forEach(b => b.classList.toggle("active", b === box));
    const note = box.querySelector("em");
    note.textContent = "Solving in Java…";

    let data;
    try {
        const response = await fetch("/api/solve", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ algorithm: SOLVERS[k].id, grid: cleanGrid(current) })
        });
        data = await response.json();
        if (!response.ok) throw new Error(data.error);
    } catch (error) {
        note.textContent = `Failed: ${error.message}. Is the Java server running?`;
        return;
    }
    if (current !== puzzle || request !== latest) return;    // an old reply

    result = data;
    algorithm = SOLVERS[k].id;
    note.textContent = data.solved ? `${data.stats["Time (ms)"]} ms · click to run again`
        : data.stopped ? "Stopped at the search limit" : "No solution exists";
    $("player").hidden = false;
    $("solver-name").textContent = SOLVERS[k].name;
    $("summary").textContent = data.totalSteps > data.steps.length
        ? `The replay is shortened to ${data.steps.length.toLocaleString()} of ${data.totalSteps.toLocaleString()} steps.` : "";
    drawBoard();
    $("scrub").max = result.steps.length;
    show(0);
    play();
}

// Follow the parent links to rebuild the board at one step
function valuesOf(node) {
    const values = new Array(result.cells.length).fill(0);
    while (node >= 0) {
        const [parent, cell, value] = result.nodes[node];
        values[cell] = value;
        node = parent;
    }
    return values;
}

function drawBoard() {
    const board = $("trace-board");
    board.innerHTML = "";
    board.style.gridTemplateColumns = `repeat(${puzzle.length}, var(--size))`;
    board.style.setProperty("--size", `${puzzle.length > 17 ? 22 : puzzle.length > 11 ? 30 : 44}px`);

    const white = new Map();
    puzzle.forEach((row, r) => row.forEach((cell, c) => {
        const el = document.createElement("div");
        el.className = `cell ${cell.type}`;
        if (cell.type === "clue") {
            el.classList.add("split");
            el.innerHTML = `<span class="down">${cell.down ?? ""}</span><span class="right">${cell.right ?? ""}</span>`;
        }
        if (cell.type === "white") white.set(`${r},${c}`, el);
        board.appendChild(el);
    }));
    elements = result.cells.map(([row, col]) => white.get(`${row},${col}`));
}

function show(n) {
    if (!result) return;
    position = Math.max(0, Math.min(n, result.steps.length));
    // each step is [type, node, cell, digit, explanation]
    const [type, node = -1, cell, , text, counts, thread] = result.steps[position - 1] || [];
    const atEnd = position === result.steps.length;
    $("stats").innerHTML = Object.entries(result.stats).map(([name, value]) => {
        const i = result.counterNames.indexOf(name);
        let shown = i < 0 || atEnd ? value : counts ? counts[i] : 0;
        if (name === "Backtracks" && algorithm === "parallel") shown = "n/a";
        return `<div><b>${shown.toLocaleString()}</b>${name}</div>`;
    }).join("");
    drawDetail(thread);
    const values = valuesOf(node);
    elements.forEach((el, i) => {
        el.textContent = values[i] || "";
        const focus = cell === i;
        el.classList.toggle("selected", focus);
        el.classList.toggle("invalid", focus && ["reject", "undo", "prune", "fail", "mismatch"].includes(type));
        const group = result.groups?.[i];
        el.style.boxShadow = group === undefined ? "" : `inset 0 -4px 0 ${group ? "#e0a030" : "#3a8fd9"}`;
        el.classList.toggle("done", type === "solved");
    });
    $("step-text").textContent = text || "Empty board. Press Play.";
    $("step-count").textContent = `Step ${position} of ${result.steps.length}`;
    $("scrub").value = position;
}

// Thread lanes or the two partial-assignment tables, built only from executed steps
function drawDetail(current) {
    const seen = result.steps.slice(0, position);
    let lines = [];
    if (algorithm === "parallel") {
        const lanes = {};
        seen.forEach(([type, , , , , , thread]) => {
            const lane = lanes[thread] ||= { node: 0, place: 0, prune: 0 };
            if (type in lane) lane[type]++;
        });
        lines = Object.entries(lanes).map(([name, l]) =>
            `${name === current ? "▶ " : ""}${name}: ${l.node} nodes, ${l.place} explored, ${l.prune} pruned`);
    } else if (algorithm === "mitm") {
        for (const [type, label] of [["partialA", "Group A (blue)"], ["partialB", "Group B (orange)"], ["match", "Matching"]]) {
            const found = seen.filter(s => s[0] === type || type === "match" && s[0] === "mismatch").slice(-4);
            if (found.length) lines.push(label, ...found.map(s => s[4]));
        }
    }
    $("detail").textContent = lines.join("\n");
}

function pause() {
    clearInterval(timer);
    timer = null;
    $("play-pause").textContent = "Play";
}

function play() {
    if (!result) return;
    pause();
    if (position >= result.steps.length) show(0);
    $("play-pause").textContent = "Pause";
    timer = setInterval(() => {
        const speed = Number($("speed").value);        // 1 to 10
        show(position + (speed <= 5 ? 1 : 4 ** (speed - 5)));
        if (position >= result.steps.length) pause();
    }, 100);
}

$("play-pause").onclick = () => timer ? pause() : play();
$("prev").onclick = () => { pause(); show(position - 1); };
$("next").onclick = () => { pause(); show(position + 1); };
$("restart").onclick = () => { pause(); show(0); };
$("end").onclick = () => { pause(); show(result.steps.length); };
$("scrub").oninput = () => { pause(); show(Number($("scrub").value)); };
