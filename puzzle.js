

const LEVELS = {
    easy: { maxRun: 3, blocks: 0.30 },
    normal: { maxRun: 4, blocks: 0.24 },
    hard: { maxRun: 6, blocks: 0.18 }
};

const random = n => Math.floor(Math.random() * n);

function findRuns(white, w) {
    const runs = [];

    for (const step of [1, w]) {
        for (let i = 0; i < white.length; i++) {
            if (!white[i] || white[i - step]) continue;

            const run = [];

            for (let j = i; white[j]; j += step) {
                run.push(j);
            }

            runs.push(run);
        }
    }

    return runs;
}

function block(white, w, i) {
    const r = Math.floor(i / w);
    const c = i % w;

    white[i] = false;
    white[(w - r) * w + (w - c)] = false;
}

function repair(white, w, maxRun) {
    let changed = true;

    while (changed) {
        changed = false;

        for (const run of findRuns(white, w)) {
            if (run.length >= 2 && run.length <= maxRun) continue;
            if (!run.every(i => white[i])) continue;

            const at = run.length < 2
                ? 0
                : 2 + random(run.length - 4 > 0 ? run.length - 4 : 1);

            block(white, w, run[at]);
            changed = true;
        }
    }
}

function makeLayout(size, level) {
    const w = size + 1;

    for (;;) {
        const white = new Array(w * w).fill(false);

        for (let r = 1; r < w; r++) {
            for (let c = 1; c < w; c++) {
                white[r * w + c] = true;
            }
        }

        const safe = i => {
            const copy = white.slice();

            block(copy, w, i);

            return findRuns(copy, w).every(run => run.length > 1)
                ? copy
                : null;
        };

        const cut = i => {
            const copy = safe(i);

            if (copy) {
                copy.forEach((v, j) => white[j] = v);
            }
        };

        for (
            let n = Math.round(size * size * level.blocks / 2);
            n > 0;
            n--
        ) {
            cut((1 + random(size)) * w + 1 + random(size));
        }

        for (;;) {
            const long = findRuns(white, w)
                .filter(run => run.length > level.maxRun);

            if (!long.length) break;

            const run = long[random(long.length)];
            const choice = run.filter(safe);

            if (choice.length) {
                cut(choice[random(choice.length)]);
            } else {
                block(
                    white,
                    w,
                    run[2 + random(run.length - 4 > 0 ? run.length - 4 : 1)]
                );

                repair(white, w, size);
            }
        }

        repair(white, w, level.maxRun);

        if (white.filter(Boolean).length >= size * size * 0.3) {
            return white;
        }
    }
}

function shuffledDigits() {
    return [1, 2, 3, 4, 5, 6, 7, 8, 9]
        .map(d => [
            Math.random() ** (1 / (1 + (d - 5) ** 2)),
            d
        ])
        .sort((a, b) => b[0] - a[0])
        .map(pair => pair[1]);
}

function fill(cells, values, runsOf) {
    let budget = 20000;

    const todo = cells.filter(i => !values[i]);

    const place = n => {
        if (n === todo.length) return true;

        const i = todo[n];

        for (const d of shuffledDigits()) {
            if (--budget < 0) return false;

            if (runsOf[i].some(run => run.some(j => values[j] === d))) {
                continue;
            }

            values[i] = d;

            if (place(n + 1)) return true;

            values[i] = 0;
        }

        return false;
    };

    return place(0);
}

const bit = d => 1 << (d - 1);

function narrow(run, sum, domain) {
    const support = run.map(() => 0);
    const memo = new Map();

    const walk = (k, used, total) => {
        if (k === run.length) {
            return total === sum;
        }

        if (memo.has(used * 16 + k)) {
            return memo.get(used * 16 + k);
        }

        let ok = false;

        for (let d = 1; d <= 9 && total + d <= sum; d++) {
            if ((used & bit(d)) || !(domain[run[k]] & bit(d))) {
                continue;
            }

            if (walk(k + 1, used | bit(d), total + d)) {
                support[k] |= bit(d);
                ok = true;
            }
        }

        memo.set(used * 16 + k, ok);

        return ok;
    };

    walk(0, 0, 0);

    return support;
}

function unsolved(cells, runs, runsOf, sums) {
    const domain = [];

    cells.forEach(i => domain[i] = 511);

    const queue = new Set(runs.keys());

    for (const n of queue) {
        queue.delete(n);

        const run = runs[n];

        narrow(run, sums[n], domain).forEach((mask, k) => {
            const i = run[k];

            if (mask === domain[i]) return;

            domain[i] = mask;

            runsOf[i].forEach(other => queue.add(other.id));
        });
    }

    return cells.filter(i => domain[i] & (domain[i] - 1));
}

export function generatePuzzle(size, difficulty) {
    const level = LEVELS[difficulty];
    const w = size + 1;

    for (;;) {
        const white = makeLayout(size, level);
        const values = improve(white, w, size, level);

        if (values) {
            return toGrid(white, values, w);
        }
    }
}

function improve(white, w, size, level) {
    let values = new Array(w * w).fill(0);

    let cells;
    let runs;
    let runsOf;
    let best;
    let stall = 0;

    const analyse = () => {
        cells = [...white.keys()].filter(i => white[i]);
        runs = findRuns(white, w);
        runsOf = [];

        runs.forEach((run, id) => {
            run.id = id;

            run.forEach(i => {
                (runsOf[i] ||= []).push(run);
            });
        });
    };

    const open = () => {
        const sums = runs.map(run =>
            run.reduce((t, i) => t + values[i], 0)
        );

        return unsolved(cells, runs, runsOf, sums);
    };

    analyse();

    if (!fill(cells, values, runsOf)) return null;

    best = open();

    while (best.length) {
        const previous = values.slice();

        best.forEach(i => {
            values[i] = 0;

            const run = runsOf[i][random(2)];

            values[run[random(run.length)]] = 0;
        });

        const next = fill(cells, values, runsOf)
            ? open()
            : null;

        if (next && next.length < best.length) {
            stall = 0;
        } else {
            stall++;
        }

        if (next && next.length <= best.length) {
            best = next;
        } else {
            values = previous;
        }

        if (stall > 12) {
            for (let n = Math.ceil(best.length / 25); n > 0; n--) {
                block(white, w, best[random(best.length)]);
            }

            repair(white, w, level.maxRun);

            values = values.map((v, i) => white[i] ? v : 0);

            analyse();

            if (
                cells.length < size * size * 0.25 ||
                !fill(cells, values, runsOf)
            ) {
                return null;
            }

            best = open();
            stall = 0;
        }
    }

    return values;
}

function toGrid(white, values, w) {
    const sumFrom = (i, step) => {
        let total = 0;

        for (let j = i + step; white[j]; j += step) {
            total += values[j];
        }

        return total || null;
    };

    return Array.from({ length: w }, (_, r) =>
        Array.from({ length: w }, (_, c) => {
            const i = r * w + c;

            if (white[i]) {
                return {
                    type: "white",
                    value: 0,
                    solution: values[i]
                };
            }

            const right = c < w - 1 ? sumFrom(i, 1) : null;
            const down = r < w - 1 ? sumFrom(i, w) : null;

            return right || down
                ? { type: "clue", down, right }
                : { type: "block" };
        })
    );
}
