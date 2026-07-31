const ERROR_MESSAGES = {
    401: "로그인 후 AI 해설을 이용할 수 있습니다.",
    403: "이 포지션의 AI 해설을 요청할 권한이 없습니다.",
    409: "Stockfish 분석이 완료된 후 AI 해설을 요청할 수 있습니다.",
    500: "AI 해설 서버에 문제가 발생했습니다. 잠시 후 다시 시도해 주세요.",
};

export class ExplanationApiError extends Error {
    constructor(message, { status, code = null } = {}) {
        super(message);
        this.name = "ExplanationApiError";
        this.status = status;
        this.code = code;
    }
}

export async function requestExplanation({
    gameId,
    positionId,
    level = "beginner",
    language = "ko",
}) {
    const response = await fetch(
        `/api/games/${encodeURIComponent(gameId)}/positions/`
            + `${encodeURIComponent(positionId)}/explanation`,
        {
            method: "POST",
            credentials: "same-origin",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ level, language }),
        },
    );

    if (!response.ok) {
        let payload = null;
        try {
            if (response.headers.get("content-type")?.includes("application/json")) {
                payload = await response.json();
            }
        } catch {
            // 해석할 수 없는 오류 본문은 상태별 기본 메시지로 처리한다.
        }
        throw new ExplanationApiError(
            payload?.message
                || payload?.detail
                || ERROR_MESSAGES[response.status]
                || `AI 해설 요청에 실패했습니다. (${response.status})`,
            { status: response.status, code: payload?.code },
        );
    }

    return response.json();
}
