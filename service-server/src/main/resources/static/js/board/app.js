import { analyzePosition } from "./api/analysis-api.js";
import { requestExplanation } from "./api/explanation-api.js";
import {
    createGame,
    fetchGameTree,
    importGame,
    saveGame,
} from "./api/game-api.js";
import { SNAPBACK, STANDARD_INITIAL_FEN } from "./constants.js";
import { buildImportPayload, detectImportType, extractGameResult } from "./domain/game-import.js";
import { findKingSquare, getGameStatus } from "./domain/game-status.js";
import { addNodeToTree, buildTreeFromApi, createGameNode } from "./domain/game-tree.js";
import { getPromotionColor, PROMOTION_PIECES } from "./domain/promotion.js";
import {
    findLastMainLineNodeId,
    findNextNodeId,
    findPreviousNodeId,
} from "./domain/navigation.js";
import { createAnalysisQueue } from "./services/analysis-queue.js";
import {
    createExplanationService,
} from "./services/explanation-service.js";
import { createBoardStore } from "./state.js";
import { renderEvaluation, renderRecommendations } from "./ui/analysis-view.js";
import { renderExplanation } from "./ui/explanation-view.js";
import {
    clearLegalMoves,
    renderCheckmateMarker,
    showLegalMoves,
} from "./ui/board-view.js";
import { createSaveDialog } from "./ui/save-dialog.js";
import {
    renderGameResult,
    renderResultMessage,
    renderSaveButton,
    setVisible,
} from "./ui/controls-view.js";
import { renderActiveMove, renderMoveTree } from "./ui/move-tree-view.js";
import { createToast } from "./ui/toast.js";

function parseNodeId(rawId) {
    return Number.isNaN(Number(rawId)) ? rawId : Number(rawId);
}

export function createBoardApp({
    ChessConstructor = window.Chess,
    ChessboardFactory = window.Chessboard,
    explanationRequest = requestExplanation,
} = {}) {
    const elements = {
        board: document.querySelector("#myBoard"),
        history: document.querySelector("#historyList"),
        evalFill: document.querySelector("#evalFill"),
        evalText: document.querySelector("#evalText"),
        recommendations: document.querySelector("#topMovesList"),
        explanationButton: document.querySelector("#explanationButton"),
        explanationStatus: document.querySelector("#explanationStatus"),
        explanationResult: document.querySelector("#explanationResult"),
        newGameButton: document.querySelector("#newGameBtn"),
        importSection: document.querySelector("#importSection"),
        importInput: document.querySelector("#importData"),
        importButton: document.querySelector("#importBtn"),
        result: document.querySelector("#result"),
        gameResult: document.querySelector("#gameResult"),
        saveButton: document.querySelector("#permanentSaveBtn"),
        firstButton: document.querySelector("#moveFirstBtn"),
        previousButton: document.querySelector("#movePrevBtn"),
        nextButton: document.querySelector("#moveNextBtn"),
        lastButton: document.querySelector("#moveLastBtn"),
        flipButton: document.querySelector("#flipBoardBtn"),
        saveModal: document.querySelector("#saveGameModal"),
        saveTitleInput: document.querySelector("#saveGameTitle"),
        saveModalError: document.querySelector("#saveGameModalError"),
        cancelSaveButton: document.querySelector("#cancelSaveGameButton"),
        confirmSaveButton: document.querySelector("#confirmSaveGameButton"),
        promotionModal: document.querySelector("#promotionModal"),
        promotionChoices: document.querySelector("#promotionChoices"),
        cancelPromotionButton: document.querySelector("#cancelPromotionButton"),
        saveToast: document.querySelector("#saveToast"),
        saveToastMessage: document.querySelector("#saveToastMessage"),
        closeSaveToastButton: document.querySelector("#closeSaveToastButton"),
    };

    const store = createBoardStore();
    const game = new ChessConstructor();
    let board;
    let pendingPromotion = null;
    let promotionReturnFocus = null;
    let loadedMainLineEndNodeId = null;
    let loadedGameResult = null;
    let navigationAnimating = false;

    const explanationService = createExplanationService({
        requestExplanation: explanationRequest,
        getState: store.getState,
        setExplanation: store.setExplanation,
        render: (viewState) => renderExplanation({
            button: elements.explanationButton,
            status: elements.explanationStatus,
            result: elements.explanationResult,
        }, viewState),
    });

    const saveToast = createToast({
        show(message) {
            elements.saveToastMessage.textContent = message;
            elements.saveToast.classList.remove("is-leaving");
            elements.saveToast.hidden = false;
        },
        startHiding() {
            elements.saveToast.classList.add("is-leaving");
        },
        hide() {
            elements.saveToast.hidden = true;
            elements.saveToast.classList.remove("is-leaving");
        },
    });

    const publishGameStatus = (status) => {
        store.setState({ gameStatus: status });
        renderGameResult(elements.gameResult, status);
    };

    const evaluateGameStatus = (targetGame = game, pgnResult = null) => {
        const status = getGameStatus(targetGame, pgnResult);
        publishGameStatus(status);
        const kingSquare = status.type === "checkmate"
            ? findKingSquare(targetGame.fen(), targetGame.turn())
            : null;
        renderCheckmateMarker(elements.board, kingSquare);
        return status;
    };

    const saveDialog = createSaveDialog({
        saveRequest: saveGame,
        render: {
            open(defaultTitle) {
                elements.saveTitleInput.value = defaultTitle;
                elements.saveModalError.textContent = "";
                elements.saveModal.hidden = false;
                elements.saveTitleInput.select();
            },
            close() {
                elements.saveModal.hidden = true;
                elements.saveButton.focus();
            },
            setSaving(saving) {
                elements.saveTitleInput.disabled = saving;
                elements.cancelSaveButton.disabled = saving;
                elements.confirmSaveButton.disabled = saving;
                elements.confirmSaveButton.textContent = saving ? "저장 중..." : "보관함에 저장";
                store.setState({ saveStatus: saving ? "saving" : "ready" });
                renderSaveButton(elements.saveButton, saving ? "saving" : "ready");
            },
            setError(message) {
                elements.saveModalError.textContent = message;
            },
            focusInput() {
                elements.saveTitleInput.focus();
            },
        },
        onSaved(response) {
            saveToast.show(response.message);
            store.setState({ saveStatus: "saved" });
            renderSaveButton(elements.saveButton, "saved");
        },
    });

    const renderCurrentNode = (shouldScroll = false) => {
        const state = store.getState();
        renderActiveMove(elements.history, state.currentNodeId, shouldScroll);
        const node = state.currentNodeId ? state.nodes[state.currentNodeId] : null;
        renderEvaluation(
            { fill: elements.evalFill, text: elements.evalText },
            node?.engineScore ?? "0.0",
        );
        renderRecommendations(elements.recommendations, node?.analysisDetail ?? null);
        explanationService.renderCurrent();
    };

    const renderNavigatedPosition = (fen) => {
        if (board.fen() === fen.split(" ")[0]) {
            navigationAnimating = false;
            board.position(fen, false);
            return;
        }
        if (navigationAnimating) {
            window.jQuery(elements.board)
                .find(".piece-417db")
                .stop(true, true);
            navigationAnimating = false;
            board.position(fen, false);
            return;
        }
        navigationAnimating = true;
        board.position(fen, true);
    };

    const queue = createAnalysisQueue({
        analyzePosition,
        getState: store.getState,
        updateNode: store.updateNode,
        onQueueChanged: store.setQueueState,
        onAnalysisSucceeded(task) {
            if (store.getState().currentNodeId === task.nodeId) {
                renderCurrentNode();
            }
        },
        onAnalysisFailed(task, error) {
            console.error(`노드 ${task.nodeId} 분석 실패, 재시도합니다.`, error);
        },
    });

    const navigateToNode = (nodeId, shouldScroll = false) => {
        if (nodeId === null || nodeId === undefined) {
            store.setCurrentNode(null);
            game.load(store.getState().initialFen);
            renderNavigatedPosition(store.getState().initialFen);
            evaluateGameStatus();
            renderCurrentNode(shouldScroll);
            return;
        }

        const node = store.getState().nodes[nodeId];
        if (!node) {
            return;
        }
        store.setCurrentNode(nodeId);
        game.load(node.fen);
        renderNavigatedPosition(node.fen);
        evaluateGameStatus(
            game,
            nodeId === loadedMainLineEndNodeId ? loadedGameResult : null,
        );
        renderCurrentNode(shouldScroll);
    };

    const moveFirst = () => navigateToNode(null, true);
    const movePrevious = () => {
        const state = store.getState();
        if (!state.currentNodeId) {
            return;
        }
        navigateToNode(findPreviousNodeId(state.nodes, state.currentNodeId), true);
    };
    const moveNext = () => {
        const state = store.getState();
        const nextId = findNextNodeId(state.nodes, state.rootNodeId, state.currentNodeId);
        if (nextId !== null) {
            navigateToNode(nextId, true);
        }
    };
    const moveLast = () => {
        const state = store.getState();
        const lastId = findLastMainLineNodeId(
            state.nodes,
            state.rootNodeId,
            state.currentNodeId,
        );
        if (lastId !== null) {
            navigateToNode(lastId, true);
        }
    };

    const renderTree = () => {
        const state = store.getState();
        renderMoveTree(elements.history, state.nodes, state.rootNodeId);
        renderCurrentNode(true);
    };

    const handleDragStart = (source) => {
        if (pendingPromotion || store.getState().gameStatus?.terminal || game.game_over()) {
            return false;
        }
        const moves = game.moves({ square: source, verbose: true });
        if (moves.length === 0) {
            return false;
        }
        showLegalMoves(elements.board, moves);
        return undefined;
    };

    const commitMove = (source, target, promotion, syncBoard = false) => {
        const state = store.getState();
        const move = game.move({ from: source, to: target, promotion });
        if (move === null) {
            return false;
        }

        const node = createGameNode({
            id: store.nextTempNodeId(),
            fen: game.fen(),
            moveSan: move.san,
            parentId: state.currentNodeId,
        });
        const result = addNodeToTree(state.nodes, state.rootNodeId, node);
        store.addTreeNode(result);

        if (!result.added) {
            loadedGameResult = null;
            evaluateGameStatus();
            renderCurrentNode(true);
            if (syncBoard) {
                board.position(game.fen(), false);
            }
            return true;
        }

        renderTree();
        loadedGameResult = null;
        evaluateGameStatus();
        if (syncBoard) {
            board.position(game.fen(), false);
        }
        queue.enqueue({
            nodeId: node.id,
            fen: node.fen,
            moveSan: node.moveSan,
            parentId: node.parentId,
        });
        queue.start();
        return true;
    };

    const closePromotion = () => {
        pendingPromotion = null;
        elements.promotionModal.hidden = true;
        board.position(game.fen(), false);
        promotionReturnFocus?.focus?.();
        promotionReturnFocus = null;
    };

    const cancelPromotion = () => {
        closePromotion();
    };

    const choosePromotion = (piece) => {
        if (!pendingPromotion) {
            return;
        }
        const { source, target } = pendingPromotion;
        pendingPromotion = null;
        elements.promotionModal.hidden = true;
        commitMove(source, target, piece, true);
        promotionReturnFocus = null;
    };

    const openPromotion = (source, target, color) => {
        pendingPromotion = { source, target };
        promotionReturnFocus = document.activeElement;
        elements.promotionChoices.replaceChildren(...PROMOTION_PIECES.map((piece) => {
            const button = document.createElement("button");
            button.type = "button";
            button.className = "promotion-choice";
            button.dataset.piece = piece.value;
            button.setAttribute("aria-label", `${piece.label}(으)로 프로모션`);

            const symbol = document.createElement("span");
            symbol.className = "promotion-symbol";
            symbol.setAttribute("aria-hidden", "true");
            symbol.textContent = piece.symbol[color];

            const label = document.createElement("span");
            label.textContent = piece.label;
            button.append(symbol, label);
            button.addEventListener("click", () => choosePromotion(piece.value));
            return button;
        }));
        elements.promotionModal.hidden = false;
        elements.promotionChoices.querySelector("button")?.focus();
    };

    const handleDrop = (source, target) => {
        clearLegalMoves(elements.board);
        const state = store.getState();
        if (!state.gameId || state.gameStatus?.terminal) {
            return SNAPBACK;
        }

        const promotionColor = getPromotionColor(game, source, target);
        if (promotionColor) {
            openPromotion(source, target, promotionColor);
            return SNAPBACK;
        }

        if (!commitMove(source, target, undefined)) {
            return SNAPBACK;
        }
        return undefined;
    };

    const initializeBoard = () => {
        board = ChessboardFactory("myBoard", {
            draggable: true,
            position: "start",
            pieceTheme: "https://chessboardjs.com/img/chesspieces/wikipedia/{piece}.png",
            onDragStart: handleDragStart,
            onDrop: handleDrop,
            onSnapEnd: () => board.position(game.fen()),
            onSnapbackEnd: () => clearLegalMoves(elements.board),
            onMoveEnd: () => {
                navigationAnimating = false;
            },
        });
        window.addEventListener("resize", () => board.resize());
    };

    const loadTree = async (pgnResult = null) => {
        const { gameId } = store.getState();
        if (!gameId) {
            return;
        }
        const treeData = await fetchGameTree(gameId);
        const tree = buildTreeFromApi(treeData);
        queue.clear();
        store.replaceTree(tree);
        renderTree();
        loadedMainLineEndNodeId = findLastMainLineNodeId(tree.nodes, tree.rootNodeId);
        loadedGameResult = pgnResult;
        moveFirst();
        queue.enqueueAll(tree.analysisTasks);
        queue.start();
    };

    const handleNewGame = async () => {
        try {
            const response = await createGame();
            queue.clear();
            store.resetGame({ gameId: response.gameId });
            loadedMainLineEndNodeId = null;
            loadedGameResult = null;
            game.reset();
            board.start();
            elements.history.replaceChildren();
            renderGameResult(elements.gameResult, null);
            renderCheckmateMarker(elements.board, null);
            renderEvaluation(
                { fill: elements.evalFill, text: elements.evalText },
                "0.0",
            );
            explanationService.renderCurrent();
            store.setState({ saveStatus: "ready" });
            renderSaveButton(elements.saveButton, "ready");
        } catch (error) {
            store.setState({ lastError: error });
            renderResultMessage(elements.result, error.message);
        }
    };

    const handleImport = async () => {
        const input = elements.importInput.value.trim();
        if (!input) {
            return;
        }

        const type = detectImportType(input);
        const loaded = type === "fen" ? game.load(input) : game.load_pgn(input);
        if (!loaded) {
            window.alert("유효하지 않은 형식입니다.");
            return;
        }

        const importedResult = type === "pgn" ? extractGameResult(input) : null;
        const payload = buildImportPayload({
            input,
            type,
            history: game.history({ verbose: true }),
            createChessGame: (fen) => new ChessConstructor(fen),
        });

        try {
            queue.clear();
            const response = await importGame(payload);
            store.resetGame({
                gameId: response.gameId,
                initialFen: payload.initialFen,
            });
            board.position(game.fen());
            renderResultMessage(elements.result, "✅ DB 연동 및 분석 시작!", "success");
            store.setState({ saveStatus: "ready" });
            renderSaveButton(elements.saveButton, "ready");
            await loadTree(importedResult);
        } catch (error) {
            store.setState({ lastError: error });
            renderResultMessage(elements.result, error.message);
        }
    };

    const handleSave = () => {
        const { gameId } = store.getState();
        if (!gameId) {
            return;
        }
        saveDialog.open(gameId);
    };

    const bindEvents = () => {
        elements.firstButton.addEventListener("click", moveFirst);
        elements.previousButton.addEventListener("click", movePrevious);
        elements.nextButton.addEventListener("click", moveNext);
        elements.lastButton.addEventListener("click", moveLast);
        elements.flipButton.addEventListener("click", () => board.flip());
        elements.newGameButton.addEventListener("click", handleNewGame);
        elements.importButton.addEventListener("click", handleImport);
        elements.saveButton.addEventListener("click", handleSave);
        elements.explanationButton.addEventListener(
            "click",
            explanationService.requestCurrent,
        );
        elements.cancelSaveButton.addEventListener("click", saveDialog.cancel);
        elements.confirmSaveButton.addEventListener("click", () =>
            saveDialog.confirm(elements.saveTitleInput.value));
        elements.saveTitleInput.addEventListener("keydown", (event) => {
            if (event.key === "Enter") {
                event.preventDefault();
                saveDialog.confirm(elements.saveTitleInput.value);
            } else if (event.key === "Escape") {
                event.preventDefault();
                saveDialog.cancel();
            }
        });
        elements.saveModal.addEventListener("click", (event) => {
            if (event.target === elements.saveModal) {
                saveDialog.cancel();
            }
        });
        elements.saveModal.addEventListener("keydown", (event) => {
            if (event.key === "Escape") {
                event.preventDefault();
                saveDialog.cancel();
                return;
            }
            if (event.key !== "Tab") {
                return;
            }
            const focusable = [
                elements.saveTitleInput,
                elements.cancelSaveButton,
                elements.confirmSaveButton,
            ].filter((element) => !element.disabled);
            const first = focusable[0];
            const last = focusable.at(-1);
            if (event.shiftKey && document.activeElement === first) {
                event.preventDefault();
                last.focus();
            } else if (!event.shiftKey && document.activeElement === last) {
                event.preventDefault();
                first.focus();
            }
        });
        elements.cancelPromotionButton.addEventListener("click", cancelPromotion);
        elements.closeSaveToastButton.addEventListener("click", saveToast.hide);
        elements.promotionModal.addEventListener("click", (event) => {
            if (event.target === elements.promotionModal) {
                cancelPromotion();
            }
        });
        elements.promotionModal.addEventListener("keydown", (event) => {
            if (event.key === "Escape") {
                event.preventDefault();
                cancelPromotion();
                return;
            }
            if (event.key !== "Tab") {
                return;
            }
            const focusable = [
                ...elements.promotionChoices.querySelectorAll("button"),
                elements.cancelPromotionButton,
            ];
            const first = focusable[0];
            const last = focusable.at(-1);
            if (event.shiftKey && document.activeElement === first) {
                event.preventDefault();
                last.focus();
            } else if (!event.shiftKey && document.activeElement === last) {
                event.preventDefault();
                first.focus();
            }
        });
        elements.history.addEventListener("click", (event) => {
            const move = event.target.closest(".move-clickable");
            if (move) {
                navigateToNode(parseNodeId(move.dataset.id));
            }
        });
        document.addEventListener("keydown", (event) => {
            if (!elements.promotionModal.hidden || !elements.saveModal.hidden) {
                return;
            }
            if (document.activeElement?.matches("input, textarea")) {
                return;
            }
            const handlers = {
                ArrowLeft: movePrevious,
                ArrowRight: moveNext,
                ArrowUp: moveFirst,
                ArrowDown: moveLast,
            };
            handlers[event.key]?.();
        });
    };

    const start = async () => {
        initializeBoard();
        bindEvents();
        explanationService.renderCurrent();

        const gameId = new URLSearchParams(window.location.search).get("gameId");
        if (gameId) {
            store.resetGame({ gameId });
            store.setState({ mode: "saved", saveStatus: "hidden" });
            setVisible(elements.newGameButton, false);
            setVisible(elements.importSection, false);
            renderSaveButton(elements.saveButton, "hidden");
            renderResultMessage(elements.result, "🗄️ 보관함 기보를 불러왔습니다.", "library");
            try {
                await loadTree();
            } catch (error) {
                store.setState({ lastError: error });
                renderResultMessage(elements.result, error.message);
            }
            return;
        }

        const mode = window.localStorage.getItem("mode");
        store.setState({ mode: mode ?? "new" });
        if (mode === "import") {
            setVisible(elements.newGameButton, false);
            setVisible(elements.importSection, true);
        } else {
            setVisible(elements.importSection, false);
            setVisible(elements.newGameButton, true);
            await handleNewGame();
        }
        window.localStorage.removeItem("mode");
    };

    return { start };
}
