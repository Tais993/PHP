import {useContext} from 'react';
import {Alert, Box, Button, Group, ScrollArea, Text, Title} from '@mantine/core';
import {Link, useLocation, useNavigate} from 'react-router';
import {BoardsContext} from '../../providers/BoardsContext.ts';
import {TasksContext} from '../../providers/TasksContext.ts';
import AddTaskButton from '../buttons/AddTaskButton.tsx';
import TaskDetailPanel from '../TaskDetailPanel.tsx';
import {BoardViewsContext} from '../../providers/BoardViewsContext.ts';
import BoardColumn from './BoardColumn.tsx';
import BoardTopBar from './BoardTopBar.tsx';
import BoardViewControls from './BoardViewControls.tsx';
import {useBoardDragAndDrop} from '../../hooks/useBoardDragAndDrop.ts';
import {useHorizontalReordering} from '../../hooks/useHorizontalReordering.ts';

const statusDragType = 'application/x-board-status-id';

type BoardLayoutProps = {
    boardId: number;
    boardPath: string;
    taskId?: number;
};

export default function BoardLayout({ boardId, boardPath, taskId }: Readonly<BoardLayoutProps>) {
    const boardsContext = useContext(BoardsContext);
    const boardViewsContext = useContext(BoardViewsContext);
    const tasksContext = useContext(TasksContext);
    const navigate = useNavigate();
    const { state } = useLocation();

    if (!boardsContext) {
        throw new Error('TopBar must be inside BoardsProvider');
    }

    if (!tasksContext) {
        throw new Error('TopBar must be inside TasksProvider');
    }

    if (!boardViewsContext) {
        throw new Error('TopBar must be inside BoardViewsProvider');
    }

    const {
        tasks, loading: tasksLoading, error: tasksError, moveTask,
        reorderStatuses, statusOrderPending, statusOrderError,
    } = tasksContext;
    const { selectedView, settingsStatus, saveFilterRules, saveSorting, reloadViewSettings } = boardViewsContext;
    const board = boardsContext.boards.find(board => board.id === boardId);
    const canEdit = board?.role === 'EDITOR' || board?.role === 'OWNER';
    const taskCount = tasks && Object.values(tasks.groups).reduce((count, group) => count + group.items.length, 0);

    const {
        draggedTaskId,
        displayedGroups,
        handleDragEnter,
        handleDragOver,
        handleDragLeave,
        handleDrop,
        handleTaskDragStart,
        handleTaskDragEnd,
    } = useBoardDragAndDrop({
        groupsRecord: tasks?.groups,
        moveTask,
    });

    const statusIds = displayedGroups.flatMap(({id}) => id === null ? [] : [id]);
    const canReorderStatuses = canEdit && statusIds.length > 1 && !tasksLoading && !tasksError && !statusOrderPending;
    const statusDrag = useHorizontalReordering(statusIds, statusDragType, reorderStatuses, !canReorderStatuses);

    function openTask(id: number) {
        void navigate(`${boardPath}/tasks/${id}`, { state: { taskOpenedFrom: boardPath } });
    }

    function closeTask() {
        if (state?.taskOpenedFrom === boardPath) {
            void navigate(-1);
        } else {
            void navigate(boardPath, { replace: true });
        }
    }

    return (
        <>
            <header>
                <BoardTopBar canEdit={canEdit}/>
            </header>

            <Box aria-label="Tasks" p="lg">
                <Group justify="space-between" my="lg">
                    <Box>
                        <Title order={1} size="h2" data-cy="view-heading">{selectedView?.name}</Title>
                        {taskCount !== null && (
                            <Text size="sm" c="dimmed" mt={4}>
                                {taskCount} {taskCount === 1 ? 'task' : 'tasks'}{board && ` in ${board.title}`}
                            </Text>
                        )}
                    </Box>
                    <Group gap="sm">
                        {board && (
                            <Button variant="default" component={Link} to={`/boards/${board.id}/settings`} data-cy="board-settings-link">
                                Board settings
                            </Button>
                        )}
                        {canEdit && <AddTaskButton
                            label="New task"
                            dataCy={{trigger: 'add-task', title: 'task-title', submit: 'create-task'}}
                        />}
                    </Group>
                </Group>

                {selectedView && canEdit && (
                    <BoardViewControls
                        key={selectedView.id}
                        settingsStatus={settingsStatus}
                        onReload={() => reloadViewSettings(selectedView.id)}
                        filter={{
                            rules: selectedView.filterRules,
                            groups: tasks?.groups,
                            onSave: rules => saveFilterRules(selectedView.id, rules),
                        }}
                        sort={{
                            sorting: selectedView,
                            onSave: sorting => saveSorting(selectedView.id, sorting),
                        }}
                    />
                )}

                {tasksLoading && <Text c="dimmed" role="status" data-cy="tasks-loading">Loading tasks...</Text>}
                {tasksError && <Alert color="red" role="alert">{tasksError}</Alert>}
                {statusOrderPending && <Text c="dimmed" role="status" data-cy="status-order-saving">Saving status column order...</Text>}
                {statusOrderError && <Alert color="red" role="alert" data-cy="status-order-error">{statusOrderError}</Alert>}
                {taskCount === 0 && Boolean(selectedView?.filterRules.length) && (
                    <Text c="dimmed" role="status" mb="sm">No tasks match these filters.</Text>
                )}

                <ScrollArea type="auto" offsetScrollbars>
                    <Box style={{ display: 'flex', alignItems: 'stretch', gap: 16 }}>
                        {displayedGroups.map(group => (
                            <BoardColumn
                                key={group.id ?? 'unassigned'}
                                group={group}
                                canEdit={canEdit}
                                canReorderStatuses={canReorderStatuses}
                                statusDrag={statusDrag}
                                draggedTaskId={draggedTaskId}
                                onDragEnter={handleDragEnter}
                                onDragOver={handleDragOver}
                                onDragLeave={handleDragLeave}
                                onDrop={handleDrop}
                                onTaskDragStart={handleTaskDragStart}
                                onTaskDragEnd={handleTaskDragEnd}
                                onOpenTask={openTask}
                            />
                        ))}
                    </Box>
                </ScrollArea>
            </Box>

            <TaskDetailPanel readOnly={!canEdit} boardId={boardId} taskId={taskId} onClose={closeTask} />
        </>
    );
}
