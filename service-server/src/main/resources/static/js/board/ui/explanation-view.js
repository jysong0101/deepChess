const DIFFICULTY_LABELS = {
    beginner: "초급",
    intermediate: "중급",
    advanced: "고급",
};

function createSection(title, content) {
    const section = document.createElement("section");
    section.className = "explanation-section";

    const heading = document.createElement("h5");
    heading.textContent = title;
    section.append(heading, content);
    return section;
}

function createParagraph(text) {
    const paragraph = document.createElement("p");
    paragraph.textContent = text;
    return paragraph;
}

function createList(items, className = "") {
    const list = document.createElement("ul");
    list.className = className;
    items.forEach((item) => {
        const listItem = document.createElement("li");
        listItem.textContent = item;
        list.append(listItem);
    });
    return list;
}

function renderSuccess(container, data) {
    const concepts = createList(data.concepts, "explanation-concepts");
    container.replaceChildren(
        createSection("핵심 요약", createParagraph(data.summary)),
        createSection("이 수가 좋은 이유", createList(data.whyBest)),
        createSection("예상 수순 해설", createParagraph(data.mainLine)),
        createSection("관련 개념", concepts),
        createSection(
            "설명 수준",
            createParagraph(DIFFICULTY_LABELS[data.difficulty] ?? data.difficulty),
        ),
    );
}

export function renderExplanation({ button, status, result }, { node, explanation }) {
    const available = Boolean(
        node?.dbId
        && node.engineScore
        && node.engineScore !== "analyzing"
        && node.analysisDetail
        && node.analysisDetail !== "analyzing",
    );
    const explanationStatus = explanation?.status ?? "idle";
    const loading = explanationStatus === "loading";

    button.disabled = !available || loading;
    button.textContent = loading ? "해설 생성 중…" : "AI 해설 보기";
    status.classList.toggle("is-error", explanationStatus === "error");

    if (!available) {
        status.textContent = node?.dbId
            ? "Stockfish 분석이 완료된 후 이용할 수 있습니다."
            : "저장된 포지션에서 이용할 수 있습니다.";
        result.replaceChildren();
        return;
    }
    if (loading) {
        status.textContent = "AI가 분석 결과를 해설하고 있습니다.";
        result.replaceChildren();
        return;
    }
    if (explanationStatus === "error") {
        status.textContent = `${explanation.error} 다시 시도해 주세요.`;
        result.replaceChildren();
        return;
    }
    if (explanationStatus === "success") {
        status.textContent = explanation.data.cached
            ? "저장된 AI 해설입니다."
            : "AI 해설이 준비되었습니다.";
        renderSuccess(result, explanation.data);
        return;
    }

    status.textContent = "AI 해설 보기를 눌러 현재 분석을 쉽게 이해해 보세요.";
    result.replaceChildren();
}
