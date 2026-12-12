import {useContext} from "react";
import {Navigate, useParams} from "react-router";
import {TasksProvider} from "./providers/TasksProvider.tsx";
import BoardLayout from "./components/boards/BoardLayout.tsx";
import {BoardViewsProvider} from "./providers/BoardViewsProvider.tsx";
import {BoardsContext} from "./providers/BoardsContext.ts";

export function BoardIndex() {
    const context = useContext(BoardsContext);
    if (!context || context.loading) {
        return null;
    }

    if (context.error) {
        return <p role="alert">{context.error}</p>;
    }

    const firstBoard = context.boards[0];
    return firstBoard
        ? <Navigate to={`/boards/${firstBoard.id}`} replace />
        : <p>No boards yet.</p>;
}

export default function BoardPage() {
    const {boardId, boardViewId, taskId} = useParams();
    const boards = useContext(BoardsContext);

    if (!boardId || !/^[1-9]\d*$/.test(boardId)) {
        return <p>Invalid board ID.</p>;
    }

    if (boardViewId !== undefined && !/^[1-9]\d*$/.test(boardViewId)) {
        return <p>Invalid board view ID.</p>;
    }

    if (taskId !== undefined && (!/^[1-9]\d*$/.test(taskId) || !Number.isSafeInteger(Number(taskId)))) {
        return <p>Invalid task ID.</p>;
    }

    if (!boards || boards.loading) {
        return null;
    }
    if (boards.error) {
        return <p role="alert">{boards.error}</p>;
    }
    if (!boards.boards.some(board => board.id === Number(boardId))) {
        return <p role="alert">Board not found.</p>;
    }

    const boardPath = boardViewId === undefined ? `/boards/${boardId}` : `/boards/${boardId}/views/${boardViewId}`;

    return (
        <BoardViewsProvider key={boardId} boardId={Number(boardId)}
                            boardViewId={boardViewId === undefined ? undefined : Number(boardViewId)}>
            <TasksProvider key={boardId} boardId={Number(boardId)}>
                <BoardLayout boardId={Number(boardId)} boardPath={boardPath}
                             taskId={taskId === undefined ? undefined : Number(taskId)}/>
            </TasksProvider>
        </BoardViewsProvider>
    );
}
