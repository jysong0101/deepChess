import assert from "node:assert/strict";
import test from "node:test";

import {
    createExplanationService,
    isExplanationAvailable,
} from "../../main/resources/static/js/board/services/explanation-service.js";

const tick = () => new Promise((resolve) => setImmediate(resolve));
const MOCK_EXPLANATION = {
    summary: "요약",
    whyBest: ["이유"],
    mainLine: "수순",
    concepts: ["개념"],
    difficulty: "beginner",
    cached: false,
};

function createHarness({ nodes, currentNodeId, requestExplanation }) {
    const state = {
        gameId: 7,
        nodes,
        currentNodeId,
        explanationsByPositionId: {},
    };
    const renders = [];
    const service = createExplanationService({
        requestExplanation,
        getState: () => state,
        setExplanation(positionId, patch) {
            state.explanationsByPositionId[positionId] = {
                ...state.explanationsByPositionId[positionId],
                ...patch,
            };
        },
        render: (value) => renders.push(value),
    });
    return { state, renders, service };
}

test("분석이 없거나 DB ID가 없는 노드는 AI 해설을 요청할 수 없다", () => {
    assert.equal(isExplanationAvailable({ dbId: null, analysisDetail: "{}" }), false);
    assert.equal(isExplanationAvailable({
        dbId: 1,
        engineScore: "analyzing",
        analysisDetail: null,
    }), false);
});

test("저장된 Stockfish 분석이 있는 노드는 AI 해설을 요청할 수 있다", () => {
    assert.equal(isExplanationAvailable({
        dbId: 1,
        engineScore: "0.3",
        analysisDetail: "{}",
    }), true);
});

test("요청 중 loading 상태를 표시하고 mock 성공 결과를 저장한다", async () => {
    let resolveRequest;
    const harness = createHarness({
        currentNodeId: "a",
        nodes: { a: { dbId: 11, engineScore: "0.3", analysisDetail: "{}" } },
        requestExplanation: () => new Promise((resolve) => {
            resolveRequest = resolve;
        }),
    });

    const request = harness.service.requestCurrent();
    assert.equal(harness.state.explanationsByPositionId[11].status, "loading");
    assert.equal(harness.renders.at(-1).explanation.status, "loading");

    resolveRequest(MOCK_EXPLANATION);
    assert.equal(await request, true);
    assert.equal(harness.state.explanationsByPositionId[11].status, "success");
    assert.equal(harness.renders.at(-1).explanation.data.summary, MOCK_EXPLANATION.summary);
});

test("mock 실패 시 오류 상태를 저장하고 재시도할 수 있다", async () => {
    let attempts = 0;
    const harness = createHarness({
        currentNodeId: "a",
        nodes: { a: { dbId: 11, engineScore: "0.3", analysisDetail: "{}" } },
        requestExplanation: async () => {
            attempts += 1;
            if (attempts === 1) {
                throw new Error("해설 실패");
            }
            return MOCK_EXPLANATION;
        },
    });

    assert.equal(await harness.service.requestCurrent(), false);
    assert.equal(harness.state.explanationsByPositionId[11].status, "error");
    assert.equal(harness.state.explanationsByPositionId[11].error, "해설 실패");
    assert.equal(await harness.service.requestCurrent(), true);
});

test("요청 도중 이동하면 이전 응답을 현재 포지션에 렌더링하지 않는다", async () => {
    let resolveRequest;
    const harness = createHarness({
        currentNodeId: "a",
        nodes: {
            a: { dbId: 11, engineScore: "0.3", analysisDetail: "{}" },
            b: { dbId: 22, engineScore: "0.1", analysisDetail: "{}" },
        },
        requestExplanation: () => new Promise((resolve) => {
            resolveRequest = resolve;
        }),
    });

    const request = harness.service.requestCurrent();
    harness.state.currentNodeId = "b";
    harness.service.renderCurrent();
    resolveRequest(MOCK_EXPLANATION);
    await request;
    await tick();

    assert.equal(harness.state.explanationsByPositionId[11].status, "success");
    assert.equal(harness.state.explanationsByPositionId[22], undefined);
    assert.equal(harness.renders.at(-1).node.dbId, 22);
    assert.equal(harness.renders.at(-1).explanation, undefined);
});
