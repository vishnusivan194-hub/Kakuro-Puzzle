
import { puzzle } from "./puzzle.js";
import { getRun, validateRun, validateCell } from "./game/validator.js";

const board = document.getElementById("board");

let selectedCell = null;

function renderBoard() {

    board.innerHTML = "";

    puzzle.forEach((row, rowIndex) => {

        row.forEach((cell, colIndex) => {

            const div = document.createElement("div");

            div.classList.add("cell");

            div.dataset.row = rowIndex;
            div.dataset.col = colIndex;

            if (cell.type === "block") {

                div.classList.add("block-cell");

            }

            else if (cell.type === "clue") {

                div.classList.add("clue-cell");

                if (cell.down != null) {

                    const down = document.createElement("span");

                    down.classList.add("clue-down");
                    down.textContent = cell.down;

                    div.appendChild(down);

                }

                if (cell.right != null) {

                    const right = document.createElement("span");

                    right.classList.add("clue-right");
                    right.textContent = cell.right;

                    div.appendChild(right);

                }

            }

            else if (cell.type === "white") {

                div.classList.add("white-cell");

                div.textContent = cell.value || "";

                div.addEventListener("click", () => {
                    selectCell(div);
                });

            }

            board.appendChild(div);

        });

    });

}

function selectCell(cell) {

    if (selectedCell !== null) {
        selectedCell.classList.remove("selected");
    }

    selectedCell = cell;

    selectedCell.classList.add("selected");

}

function updateValidation(row, col) {

    const horizontal = getRun(row, col, "horizontal");
    const vertical = getRun(row, col, "vertical");

    const affectedCells = [
        ...horizontal.cells,
        ...vertical.cells
    ];

    affectedCells.forEach(position => {

        const cellElement = board.querySelector(
            `[data-row="${position.row}"][data-col="${position.col}"]`
        );

        const valid = validateCell(position.row, position.col);

        if (!valid) {
            cellElement.classList.add("invalid");
        } else {
            cellElement.classList.remove("invalid");
        }

    });

}

document.addEventListener("keydown", (event) => {

    if (selectedCell === null) {
        return;
    }

    if (event.target.tagName === "SELECT") {
        return;
    }

    const row = Number(selectedCell.dataset.row);
    const col = Number(selectedCell.dataset.col);

    const cell = puzzle[row][col];

    if (/^[1-9]$/.test(event.key)) {

        cell.value = Number(event.key);

        selectedCell.textContent = cell.value;

        updateValidation(row, col);

    }

    else if (event.key === "Backspace" || event.key === "Delete") {

        cell.value = 0;

        selectedCell.textContent = "";

        updateValidation(row, col);

    }

});

renderBoard();

console.log("Kakuro application started!");
