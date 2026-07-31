import assert from "node:assert/strict";
import test from "node:test";

import {
    ExplanationApiError,
    requestExplanation,
} from "../../main/resources/static/js/board/api/explanation-api.js";

test("gameId와 positionId는 경로로, 수준과 언어만 JSON 본문으로 전달한다", async (context) => {
    const originalFetch = globalThis.fetch;
    context.after(() => {
        globalThis.fetch = originalFetch;
    });

    let request;
    globalThis.fetch = async (url, options) => {
        request = { url, options };
        return new Response(JSON.stringify({ summary: "해설" }), {
            status: 200,
            headers: { "Content-Type": "application/json" },
        });
    };

    await requestExplanation({
        gameId: "game/1",
        positionId: "position/2",
        level: "beginner",
        language: "ko",
    });

    assert.equal(
        request.url,
        "/api/games/game%2F1/positions/position%2F2/explanation",
    );
    assert.equal(request.options.method, "POST");
    assert.equal(request.options.credentials, "same-origin");
    assert.deepEqual(JSON.parse(request.options.body), {
        level: "beginner",
        language: "ko",
    });
    assert.equal("fen" in JSON.parse(request.options.body), false);
});

for (const [status, expected] of [
    [401, /로그인/],
    [403, /권한/],
    [409, /Stockfish/],
    [500, /서버/],
]) {
    test(`${status} 응답을 사용자용 오류로 변환한다`, async (context) => {
        const originalFetch = globalThis.fetch;
        context.after(() => {
            globalThis.fetch = originalFetch;
        });
        globalThis.fetch = async () => new Response(null, { status });

        await assert.rejects(
            requestExplanation({ gameId: 1, positionId: 2 }),
            (error) => error instanceof ExplanationApiError
                && error.status === status
                && expected.test(error.message),
        );
    });
}

test("서버 오류 코드와 메시지를 보존한다", async (context) => {
    const originalFetch = globalThis.fetch;
    context.after(() => {
        globalThis.fetch = originalFetch;
    });
    globalThis.fetch = async () => new Response(
        JSON.stringify({
            code: "ANALYSIS_NOT_READY",
            message: "분석 대기 중",
        }),
        {
            status: 409,
            headers: { "Content-Type": "application/json" },
        },
    );

    await assert.rejects(
        requestExplanation({ gameId: 1, positionId: 2 }),
        (error) => error.code === "ANALYSIS_NOT_READY"
            && error.message === "분석 대기 중",
    );
});
