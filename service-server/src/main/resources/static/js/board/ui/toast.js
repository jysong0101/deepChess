export function createToast(render, {
    duration = 4000,
    exitDuration = 180,
    setTimer = setTimeout,
    clearTimer = clearTimeout,
} = {}) {
    let autoHideTimer = null;
    let finishHideTimer = null;

    function clearTimers() {
        if (autoHideTimer !== null) {
            clearTimer(autoHideTimer);
            autoHideTimer = null;
        }
        if (finishHideTimer !== null) {
            clearTimer(finishHideTimer);
            finishHideTimer = null;
        }
    }

    function hide() {
        clearTimers();
        render.hide();
    }

    function startHiding() {
        autoHideTimer = null;
        render.startHiding();
        finishHideTimer = setTimer(() => {
            finishHideTimer = null;
            render.hide();
        }, exitDuration);
    }

    function show(message) {
        clearTimers();
        render.show(message);
        autoHideTimer = setTimer(startHiding, duration);
    }

    return { show, hide };
}
