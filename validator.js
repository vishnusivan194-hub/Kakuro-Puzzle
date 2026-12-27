
import { puzzle } from "../puzzle.js";

export function validateRun(values, target) {

    const filledValues = values.filter(value => value !== 0);

    const uniqueValues = new Set(filledValues);

    if (uniqueValues.size !== filledValues.length) {
        return {
            valid: false,
            complete: false,
            message: "Duplicate number"
        };
    }

    const sum = filledValues.reduce((total, value) => total + value, 0);

    if (sum > target) {
        return {
            valid: false,
            complete: false,
            message: "Sum exceeded"
        };
    }

    if (filledValues.length === values.length) {

        if (sum === target) {
            return {
                valid: true,
                complete: true,
                message: "Correct"
            };
        }

        return {
            valid: false,
            complete: true,
            message: "Incorrect sum"
        };

    }

    return {
        valid: true,
        complete: false,
        message: "Incomplete"
    };

}

export function getRun(row, col, direction) {

    const values = [];
    const cells = [];

    let r = row;
    let c = col;
    let clue = null;

    if (direction === "horizontal") {

        while (c > 0 && puzzle[r][c - 1].type === "white") {
            c--;
        }

        if (c > 0 && puzzle[r][c - 1].type === "clue") {
            clue = puzzle[r][c - 1].right;
        }

        while (c < puzzle[r].length && puzzle[r][c].type === "white") {
            values.push(puzzle[r][c].value);
            cells.push({ row: r, col: c });
            c++;
        }

    } else {

        while (r > 0 && puzzle[r - 1][c].type === "white") {
            r--;
        }

        if (r > 0 && puzzle[r - 1][c].type === "clue") {
            clue = puzzle[r - 1][c].down;
        }

        while (r < puzzle.length && puzzle[r][c].type === "white") {
            values.push(puzzle[r][c].value);
            cells.push({ row: r, col: c });
            r++;
        }

    }

    return { values, clue, cells };

}

export function validateCell(row, col) {

    const horizontal = getRun(row, col, "horizontal");
    const vertical = getRun(row, col, "vertical");

    const hResult = validateRun(horizontal.values, horizontal.clue);
    const vResult = validateRun(vertical.values, vertical.clue);

    return hResult.valid && vResult.valid;

}
