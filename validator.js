
export function getRuns(puzzle) {
    const runs = [];

    puzzle.forEach((row, r) => {
        row.forEach((cell, c) => {
            if (cell.type !== "clue") return;

            for (const [target, dr, dc] of [
                [cell.right, 0, 1],
                [cell.down, 1, 0]
            ]) {
                if (!target) continue;

                const cells = [];

                for (
                    let y = r + dr, x = c + dc;
                    puzzle[y]?.[x]?.type === "white";
                    y += dr, x += dc
                ) {
                    cells.push({
                        row: y,
                        col: x
                    });
                }

                runs.push({
                    target,
                    cells
                });
            }
        });
    });

    return runs;
}

export function validateRun(values, target) {
    const filled = values.filter(v => v !== 0);

    if (new Set(filled).size !== filled.length) {
        return false;
    }

    const sum = filled.reduce(
        (total, v) => total + v,
        0
    );

    return filled.length === values.length
        ? sum === target
        : sum < target;
}

export function checkPuzzle(puzzle) {
    const invalid = new Set();

    for (const run of getRuns(puzzle)) {
        const values = run.cells.map(
            p => puzzle[p.row][p.col].value
        );

        if (!validateRun(values, run.target)) {
            run.cells.forEach(p => {
                invalid.add(`${p.row},${p.col}`);
            });
        }
    }

    const empty = puzzle.flat().filter(
        c => c.type === "white" && !c.value
    ).length;

    return {
        invalid,
        empty,
        solved: empty === 0 && invalid.size === 0
    };
}

