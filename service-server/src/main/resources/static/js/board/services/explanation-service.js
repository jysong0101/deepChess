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
    requestExplanation,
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
