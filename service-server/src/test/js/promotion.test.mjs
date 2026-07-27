import assert from "node:assert/strict";
import test from "node:test";

import {
    getPromotionColor,
    PROMOTION_PIECES,
} from "../../main/resources/static/js/board/domain/promotion.js";

function gameWith(piece, legalTargets) {
    return {
        get: () => piece,
        moves: () => legalTargets.map((to) => ({ to })),
    };
}

test("퀸, 룩, 비숍, 나이트 선택지를 제공한다", () => {
    assert.deepEqual(PROMOTION_PIECES.map((piece) => piece.value), ["q", "r", "b", "n"]);
});

test("백과 흑 폰의 합법적인 프로모션을 감지한다", () => {
    assert.equal(
        getPromotionColor(gameWith({ type: "p", color: "w" }, ["a8"]), "a7", "a8"),
        "w",
    );
    assert.equal(
        getPromotionColor(gameWith({ type: "p", color: "b" }, ["h1"]), "h2", "h1"),
        "b",
    );
});

test("불법 목적지와 폰이 아닌 기물은 프로모션으로 처리하지 않는다", () => {
    assert.equal(
        getPromotionColor(gameWith({ type: "p", color: "w" }, ["a8"]), "a7", "b8"),
        null,
    );
    assert.equal(
        getPromotionColor(gameWith({ type: "r", color: "w" }, ["a8"]), "a7", "a8"),
        null,
    );
});
