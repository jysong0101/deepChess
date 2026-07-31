import assert from "node:assert/strict";
import test from "node:test";

import { renderExplanation } from "../../main/resources/static/js/board/ui/explanation-view.js";

const MOCK_EXPLANATION = {
    summary: "요약",
    whyBest: ["이유"],
    mainLine: "수순",
    concepts: ["개념"],
    difficulty: "beginner",
    cached: false,
};

class FakeElement {
    constructor(tagName = "div") {
        this.tagName = tagName;
        this.children = [];
        this.textContent = "";
        this.className = "";
        this.disabled = false;
        this.classList = {
            toggle: (name, active) => {
                this.isError = name === "is-error" && active;
            },
        };
    }

    append(...children) {
        this.children.push(...children);
    }

    replaceChildren(...children) {
        this.children = children;
    }
}

global.document = {
    createElement: (tagName) => new FakeElement(tagName),
};

function createElements() {
    return {
        button: new FakeElement("button"),
        status: new FakeElement(),
        result: new FakeElement(),
    };
}

const analyzedNode = { dbId: 3, engineScore: "0.4", analysisDetail: "{}" };

test("분석 상태에 따라 버튼 활성화와 loading 문구를 렌더링한다", () => {
    const unavailable = createElements();
    renderExplanation(unavailable, {
        node: { dbId: 3, engineScore: "analyzing", analysisDetail: null },
    });
    assert.equal(unavailable.button.disabled, true);

    const available = createElements();
    renderExplanation(available, { node: analyzedNode });
    assert.equal(available.button.disabled, false);

    renderExplanation(available, {
        node: analyzedNode,
        explanation: { status: "loading" },
    });
    assert.equal(available.button.disabled, true);
    assert.equal(available.button.textContent, "해설 생성 중…");
});

test("성공 시 다섯 개 구조화된 해설 영역을 렌더링한다", () => {
    const elements = createElements();
    renderExplanation(elements, {
        node: analyzedNode,
        explanation: { status: "success", data: MOCK_EXPLANATION },
    });

    assert.equal(elements.result.children.length, 5);
    assert.deepEqual(
        elements.result.children.map((section) => section.children[0].textContent),
        ["핵심 요약", "이 수가 좋은 이유", "예상 수순 해설", "관련 개념", "설명 수준"],
    );
});

test("실패 시 오류 메시지와 재시도 가능한 버튼을 렌더링한다", () => {
    const elements = createElements();
    renderExplanation(elements, {
        node: analyzedNode,
        explanation: { status: "error", error: "mock 오류" },
    });

    assert.equal(elements.button.disabled, false);
    assert.equal(elements.status.isError, true);
    assert.match(elements.status.textContent, /mock 오류/);
});
