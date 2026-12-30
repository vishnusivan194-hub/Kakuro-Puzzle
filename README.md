# Kakuro-Puzzle

An interactive, web-based Kakuro puzzle game built using HTML, CSS, and JavaScript. Challenge your logical thinking and mathematical skills by solving number-based crossword puzzles.

🎮 About the Project

Kakuro is a logic-based number puzzle that combines elements of Sudoku and crossword puzzles. The objective is to fill empty cells with digits from 1 to 9 while satisfying the sum clues provided in each row and column.

Each digit must be unique within its respective clue sequence.

The Kakuro solver implements four different algorithmic strategies, consisting of two Backtracking approaches and two Branch and Bound approaches. The first is **Constraint-Guided Backtracking with Forward Checking and Sum Pruning**, which updates candidate domains after every assignment and eliminates branches that cannot satisfy the required clue sums. The second is **MRV + Degree Heuristic Backtracking**, which prioritizes the most constrained cells by selecting those with the fewest valid candidates and using the Degree Heuristic to break ties. The third is **Parallel Heuristic-Guided Branch and Bound**, which distributes independent search branches across multiple worker threads and uses feasibility bounds to eliminate invalid possibilities. The fourth is **Meet-in-the-Middle Branch and Bound**, which divides the puzzle into two groups, explores their partial assignments independently and combines compatible results using hash-table matching. These four strategies provide different approaches to reducing the search space and are compared based on execution time, nodes explored, backtracking, pruning and overall solving performance.

✨ Features

Interactive Kakuro puzzle interface.

Clean and user-friendly design.

Number-based logical challenges.

Input validation for puzzle cells.

Responsive layout.

Built with vanilla JavaScript without external frameworks.

🛠️ Technologies Used

HTML5 – Structure of the application.

CSS3 – Styling and responsive UI.

JavaScript – Puzzle logic and interactivity.

## 📂 Project Structure

```text
KAKURO/
│
├── index.html
├── style.css
├── package.json
├── README.md
│
├── js/
│   ├── main.js
│   ├── puzzle.js
│   ├── analysis.js
│   ├── worker.js
│   │
│   └── game/
│       └── validator.js
│
└── backend/
    │
    │
    ├── src/
    │   └── kakuro/
    │       ├── Server.java
    │       ├── Puzzle.java
    │       ├── Json.java
    │       ├── Solver.java
    │       │
    │       ├── ForwardCheckingSolver.java
    │       ├── MrvDegreeSolver.java
    │       ├── ParallelBnbSolver.java
    │       └── MitmSolver.java
    │
    └── test/
        ├── make-puzzles.mjs
        ├── SolverTest.java
        └── TestAccess.java
```

### File Organization

- **index.html** – Main entry point of the application.
- **style.css** – Handles styling, layout, and responsive design.
- **js/main.js** – Handles application initialization and main functionality.
- **js/puzzle.js** – Manages puzzle generation, puzzle data, and related logic.
- **js/game/validator.js** – Handles input validation and checks Kakuro game rules.
- **README.md** – Project documentation and setup instructions.
