import assert from "node:assert/strict";
import test from "node:test";

import {
    findKingSquare,
    getGameStatus,
} from "../../main/resources/static/js/board/domain/game-status.js";
import { createBoardStore } from "../../main/resources/static/js/board/state.js";

function game({
    turn = "w",
    halfmoves = 0,
    checkmate = false,
    stalemate = false,
    repetition = false,
    insufficient = false,
    draw = false,
    check = false,
} = {}) {
    return {
        turn: () => turn,
        fen: () => `8/8/8/8/8/8/8/8 ${turn} - - ${halfmoves} 1`,
        in_checkmate: () => checkmate,
        in_stalemate: () => stalemate,
        in_threefold_repetition: () => repetition,
        insufficient_material: () => insufficient,
        in_draw: () => draw,
        in_check: () => check,
    };
}

test("체크메이트에서 승자를 구분한다", () => {
    assert.deepEqual(getGameStatus(game({ turn: "b", checkmate: true })), {
        type: "checkmate",
        label: "체크메이트 — 백 승리",
        result: "1-0",
        terminal: true,
    });
    assert.equal(
        getGameStatus(game({ turn: "w", checkmate: true })).label,
        "체크메이트 — 흑 승리",
    );
});

test("스테일메이트와 주요 무승부 원인을 구분한다", () => {
    assert.equal(getGameStatus(game({ stalemate: true })).type, "stalemate");
    assert.equal(getGameStatus(game({ repetition: true })).type, "threefold-repetition");
    assert.equal(
        getGameStatus(game({ halfmoves: 100, draw: true })).type,
        "fifty-move-rule",
    );
    assert.equal(
        getGameStatus(game({ insufficient: true, draw: true })).type,
        "insufficient-material",
    );
    assert.equal(getGameStatus(game({ draw: true })).type, "draw");
});

test("진행 중 체크와 PGN 결과를 표시한다", () => {
    assert.deepEqual(getGameStatus(game({ turn: "b", check: true })), {
        type: "check",
        label: "흑 체크",
        result: null,
        terminal: false,
    });
    assert.equal(getGameStatus(game(), "1-0").label, "백 승리 — PGN 결과");
});

test("새 게임 초기화 시 종료 상태를 지운다", () => {
    const store = createBoardStore();
    store.setState({ gameStatus: getGameStatus(game({ stalemate: true })) });
    store.resetGame({ gameId: 2 });
    assert.equal(store.getState().gameStatus, null);
});

test("체크메이트 킹의 칸을 FEN에서 찾는다", () => {
    const fen = "7k/5Q2/6K1/8/8/8/8/8 b - - 0 1";
    assert.equal(findKingSquare(fen, "b"), "h8");
    assert.equal(findKingSquare(fen, "w"), "g6");
});
