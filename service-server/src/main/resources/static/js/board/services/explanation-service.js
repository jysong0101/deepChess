export const MOCK_EXPLANATION = Object.freeze({
    summary: "현재 포지션에서 백은 중앙 통제와 기물 활동성을 동시에 개선합니다.",
    whyBest: [
        "상대 기물의 활동 범위를 제한합니다.",
        "다음 수에 더 강한 전술적 위협을 준비합니다.",
    ],
    mainLine: "최선의 대응이 이어져도 백은 주도권을 유지합니다.",
    concepts: ["중앙 통제", "기물 활동성"],
    difficulty: "beginner",
    cached: false,
});

export function requestMockExplanation(
    _request,
    { delay = 450, schedule = setTimeout } = {},
) {
    return new Promise((resolve) => {
        schedule(() => resolve({
            ...MOCK_EXPLANATION,
            whyBest: [...MOCK_EXPLANATION.whyBest],
            concepts: [...MOCK_EXPLANATION.concepts],
        }), delay);
    });
}

export function isExplanationAvailable(node) {
    return Boolean(
        node?.dbId
        && node.engineScore
        && node.engineScore !== "analyzing"
        && node.analysisDetail
        && node.analysisDetail !== "analyzing",
    );
}

export function createExplanationService({
    requestExplanation = requestMockExplanation,
    getState,
    setExplanation,
    render,
}) {
    const renderCurrent = () => {
        const state = getState();
        const node = state.currentNodeId === null
            ? null
            : state.nodes[state.currentNodeId];
        const explanation = node?.dbId
            ? state.explanationsByPositionId[node.dbId]
            : null;
        render({ node, explanation });
    };

    const requestCurrent = async () => {
        const state = getState();
        const node = state.currentNodeId === null
            ? null
            : state.nodes[state.currentNodeId];
        if (!isExplanationAvailable(node)) {
            renderCurrent();
            return false;
        }

        const positionId = node.dbId;
        const existing = state.explanationsByPositionId[positionId];
        if (existing?.status === "loading") {
            return false;
        }

        setExplanation(positionId, {
            status: "loading",
            data: null,
            error: null,
        });
        renderCurrent();

        try {
            const data = await requestExplanation({
                gameId: state.gameId,
                positionId,
                level: "beginner",
                language: "ko",
            });
            setExplanation(positionId, { status: "success", data, error: null });
            renderCurrent();
            return true;
        } catch (error) {
            setExplanation(positionId, {
                status: "error",
                data: null,
                error: error?.message || "AI 해설을 불러오지 못했습니다.",
            });
            renderCurrent();
            return false;
        }
    };

    return { renderCurrent, requestCurrent };
}
