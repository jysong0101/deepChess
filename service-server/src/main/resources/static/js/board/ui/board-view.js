export function clearLegalMoves(boardElement) {
    boardElement.querySelectorAll(".square-55d63.legal-move")
        .forEach((square) => square.classList.remove("legal-move"));
}

export function showLegalMoves(boardElement, moves) {
    moves.forEach((move) => {
        boardElement.querySelector(`.square-${move.to}`)
            ?.classList.add("legal-move");
    });
}

export function renderCheckmateMarker(boardElement, square) {
    boardElement.querySelectorAll(".checkmate-marker")
        .forEach((marker) => marker.remove());
    if (!square) {
        return;
    }

    const marker = document.createElement("span");
    marker.className = "checkmate-marker";
    marker.textContent = "#";
    marker.setAttribute("aria-label", "체크메이트");
    boardElement.querySelector(`.square-${square}`)?.append(marker);
}
