import assert from "node:assert/strict";
import test from "node:test";

import { createToast } from "../../main/resources/static/js/board/ui/toast.js";

function createHarness() {
    const calls = [];
    const timers = new Map();
    let timerId = 0;
    const toast = createToast({
        show: (message) => calls.push(["show", message]),
        startHiding: () => calls.push(["startHiding"]),
        hide: () => calls.push(["hide"]),
    }, {
        duration: 4000,
        exitDuration: 180,
        setTimer(callback, delay) {
            timerId += 1;
            timers.set(timerId, { callback, delay });
            return timerId;
        },
        clearTimer(id) {
            timers.delete(id);
        },
    });
    return { toast, calls, timers };
}

test("토스트는 메시지를 표시하고 잠시 후 자연스럽게 닫힌다", () => {
    const { toast, calls, timers } = createHarness();

    toast.show("보관함에 저장되었습니다.");
    assert.deepEqual(calls, [["show", "보관함에 저장되었습니다."]]);
    assert.deepEqual([...timers.values()].map(({ delay }) => delay), [4000]);

    [...timers.values()][0].callback();
    assert.deepEqual(calls.at(-1), ["startHiding"]);
    assert.ok([...timers.values()].some(({ delay }) => delay === 180));

    [...timers.values()].find(({ delay }) => delay === 180).callback();
    assert.deepEqual(calls.at(-1), ["hide"]);
});

test("연속 알림은 기존 타이머를 취소하고 노출 시간을 다시 계산한다", () => {
    const { toast, calls, timers } = createHarness();

    toast.show("첫 번째");
    toast.show("두 번째");

    assert.deepEqual(calls, [["show", "첫 번째"], ["show", "두 번째"]]);
    assert.equal(timers.size, 1);
});

test("닫기 버튼은 대기 중인 타이머를 취소하고 즉시 닫는다", () => {
    const { toast, calls, timers } = createHarness();

    toast.show("저장 완료");
    toast.hide();

    assert.deepEqual(calls.at(-1), ["hide"]);
    assert.equal(timers.size, 0);
});
