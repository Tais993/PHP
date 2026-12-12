import {Button, Divider, Group, ScrollArea} from "@mantine/core";
import {type DragEvent, useContext, useState} from "react";
import {BoardsContext} from "../../providers/BoardsContext.ts";
import {BoardViewsContext} from "../../providers/BoardViewsContext.ts";
import {TasksContext} from "../../providers/TasksContext.ts";
import {Link} from "react-router";
import AddViewButton from "../buttons/AddViewButton.tsx";
import ViewOptionsPopover from "./ViewOptionsPopover.tsx";
import {useHorizontalReordering} from "../../hooks/useHorizontalReordering.ts";

const viewDragType = 'application/x-board-view-id';

export default function BoardTopBar({canEdit}: Readonly<{canEdit: boolean}>) {
    const boardsContext = useContext(BoardsContext);
    const boardViewsContext = useContext(BoardViewsContext);
    const tasksContext = useContext(TasksContext);
    const [dropError, setDropError] = useState<{ boardId: number; message: string } | null>(null);

    if (!boardsContext) {
        throw new Error('TopBar must be inside BoardsProvider');
    }

    if (!tasksContext) {
        throw new Error('TopBar must be inside TasksProvider');
    }

    if (!boardViewsContext) {
        throw new Error('TopBar must be inside BoardViewsProvider');
    }

    const {boards, loading: boardsLoading, error: boardsError} = boardsContext;
    
    const {
        boardViews,
        loading: boardViewsLoading,
        error: boardViewsError,
        renameView,
        reorderViews,
        duplicateView,
        viewMutationStatus,
        refreshBoardViews,
    } = boardViewsContext;

    const canReorder = canEdit && boardViews.length > 1 && !boardViewsLoading && !boardViewsError
        && !viewMutationStatus.pending && !viewMutationStatus.needsRefresh;
    const drag = useHorizontalReordering(boardViews.map(({id}) => id), viewDragType, reorderViews, !canReorder);

    async function dropView(event: DragEvent<HTMLElement>, viewId: number, boardId: number) {
        try {
            await drag.drop(event, viewId);
        } catch (error) {
            setDropError({boardId, message: error instanceof Error ? error.message : 'Could not reorder board views.'});
        }
    }

    return (
        <ScrollArea type="auto">
            <Group
                h={55}
                px="md"
                gap="xs"
                wrap="nowrap"
                style={{width: 'max-content'}}
            >
                <Group>
                    {boardsLoading && <span>Loading boards...</span>}
                    {boardsError && <span>{boardsError}</span>}

                    {boards.map(board => (
                        <Button
                            key={board.id}
                            data-cy="board-link"
                            data-board-id={board.id}
                            variant="subtle"
                            color="gray"
                            component={Link}
                            to={`/boards/${board.id}`}
                        >
                            {board.title}
                        </Button>
                    ))}
                </Group>

                <Divider orientation="vertical" my="sm"/>

                <Group>
                    {boardViewsLoading && <span>Loading boards...</span>}
                    {boardViewsError && <span>{boardViewsError}</span>}
                    {(viewMutationStatus.error || (dropError?.boardId === boardViews[0]?.boardId && dropError?.message)) && (
                        <span role="alert" data-cy="view-list-error">{viewMutationStatus.error ?? dropError?.message}</span>
                    )}
                    {viewMutationStatus.needsRefresh && (
                        <Button
                            variant="default"
                            data-cy="refresh-view-list"
                            loading={viewMutationStatus.pending}
                            disabled={viewMutationStatus.pending}
                            onClick={() => void refreshBoardViews()}
                        >
                            Refresh view list
                        </Button>
                    )}

                    {boardViews.map(boardView => (
                        <Group
                            key={boardView.id}
                            data-cy="view-tab"
                            data-view-id={boardView.id}
                            gap={0}
                            wrap="nowrap"
                            onDragOver={event => drag.dragOver(event, boardView.id)}
                            onDragLeave={event => drag.dragLeave(event, boardView.id)}
                            onDrop={event => void dropView(event, boardView.id, boardView.boardId)}
                            style={{
                                opacity: drag.draggedId === boardView.id ? 0.5 : 1,
                                boxShadow: drag.dropTarget?.id === boardView.id
                                    ? `inset ${drag.dropTarget.side === 'before' ? '2px' : '-2px'} 0 var(--mantine-color-blue-6)`
                                    : undefined,
                            }}
                        >
                            <Button
                                data-cy="view-link"
                                variant="subtle"
                                color="gray"
                                component={Link}
                                draggable={canReorder}
                                onDragStart={event => {
                                    setDropError(null);
                                    drag.startDrag(event, boardView.id);
                                }}
                                onDragEnd={drag.endDrag}
                                style={canReorder ? {cursor: 'grab', userSelect: 'none'} : undefined}
                                to={`/boards/${boardView.boardId}/views/${boardView.id}`}
                            >
                                {boardView.name}
                            </Button>
                            {canEdit && <ViewOptionsPopover
                                view={boardView}
                                mutationStatus={viewMutationStatus}
                                onSave={name => renameView(boardView.id, name)}
                                onDuplicate={name => duplicateView(boardView.id, name)}
                                onRefresh={refreshBoardViews}
                            />}
                        </Group>
                    ))}
                </Group>

                <Divider orientation="vertical" my="sm"/>

                {canEdit && <AddViewButton/>}
            </Group>

            <Divider/>

        </ScrollArea>
    );
}
