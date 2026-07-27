function call(game, method) {
    return typeof game[method] === "function" && game[method]();
}

function halfmoveClock(game) {
    return Number.parseInt(game.fen().split(" ")[4], 10);
}

function terminal(type, label, result = "1/2-1/2") {
    return { type, label, result, terminal: true };
}

export function findKingSquare(fen, color) {
    const target = color === "w" ? "K" : "k";
    const ranks = fen.split(" ")[0].split("/");
    for (let rankIndex = 0; rankIndex < ranks.length; rankIndex += 1) {
        let fileIndex = 0;
        for (const token of ranks[rankIndex]) {
            if (/\d/.test(token)) {
                fileIndex += Number.parseInt(token, 10);
            } else {
                if (token === target) {
                    return `${String.fromCharCode(97 + fileIndex)}${8 - rankIndex}`;
                }
                fileIndex += 1;
            }
        }
    }
    return null;
}

export function getGameStatus(game, pgnResult = null) {
    if (call(game, "in_checkmate")) {
        const whiteWon = game.turn() === "b";
        return terminal(
            "checkmate",
            `체크메이트 — ${whiteWon ? "백" : "흑"} 승리`,
            whiteWon ? "1-0" : "0-1",
        );
    }
    if (call(game, "in_stalemate")) {
        return terminal("stalemate", "무승부 — 스테일메이트");
    }
    if (call(game, "in_threefold_repetition")) {
        return terminal("threefold-repetition", "무승부 — 3회 동형 반복");
    }
    if (halfmoveClock(game) >= 100 && call(game, "in_draw")) {
        return terminal("fifty-move-rule", "무승부 — 50수 규칙");
    }
    if (call(game, "insufficient_material")) {
        return terminal("insufficient-material", "무승부 — 기물 부족");
    }
    if (call(game, "in_draw")) {
        return terminal("draw", "무승부 — 기타 무승부");
    }
    if (pgnResult && pgnResult !== "*") {
        const labels = {
            "1-0": "백 승리 — PGN 결과",
            "0-1": "흑 승리 — PGN 결과",
            "1/2-1/2": "무승부 — PGN 결과",
        };
        if (labels[pgnResult]) {
            return terminal("pgn-result", labels[pgnResult], pgnResult);
        }
    }
    if (call(game, "in_check")) {
        return {
            type: "check",
            label: `${game.turn() === "w" ? "백" : "흑"} 체크`,
            result: null,
            terminal: false,
        };
    }
    return { type: "active", label: "게임 진행 중", result: null, terminal: false };
}
