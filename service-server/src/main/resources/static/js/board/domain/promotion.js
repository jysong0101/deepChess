export const PROMOTION_PIECES = Object.freeze([
    { value: "q", label: "퀸", symbol: { w: "♕", b: "♛" } },
    { value: "r", label: "룩", symbol: { w: "♖", b: "♜" } },
    { value: "b", label: "비숍", symbol: { w: "♗", b: "♝" } },
    { value: "n", label: "나이트", symbol: { w: "♘", b: "♞" } },
]);

export function getPromotionColor(game, source, target) {
    const piece = game.get(source);
    if (!piece || piece.type !== "p") {
        return null;
    }
    const promotionRank = piece.color === "w" ? "8" : "1";
    if (!target.endsWith(promotionRank)) {
        return null;
    }
    const isLegalTarget = game.moves({ square: source, verbose: true })
        .some((move) => move.to === target);
    return isLegalTarget ? piece.color : null;
}
