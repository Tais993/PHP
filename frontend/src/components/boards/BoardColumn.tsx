import {Divider, Group, Paper, Stack, Text, Title} from '@mantine/core';
import type {DragEvent} from 'react';
import {TaskList} from '../TaskList.tsx';
import AddTaskButton from '../buttons/AddTaskButton.tsx';
import type {TaskViewData} from '../types/TaskViewData.ts';
import type {useHorizontalReordering} from '../../hooks/useHorizontalReordering.ts';

type BoardColumnProps = {
    group: TaskViewData['groups'][string];
    canEdit: boolean;
    canReorderStatuses: boolean;
    statusDrag: ReturnType<typeof useHorizontalReordering>;
    draggedTaskId: number | null;
    onDragEnter: (statusId: number | null) => void;
    onDragOver: (event: DragEvent<HTMLElement>, statusId: number | null) => void;
    onDragLeave: (event: DragEvent<HTMLElement>) => void;
    onDrop: (event: DragEvent<HTMLElement>, statusId: number | null) => Promise<void>;
    onTaskDragStart: (taskId: number) => void;
    onTaskDragEnd: () => void;
    onOpenTask: (taskId: number) => void;
};

export default function BoardColumn({
                                        group: { id, name, items },
                                        canEdit,
                                        canReorderStatuses,
                                        statusDrag,
                                        draggedTaskId,
                                        onDragEnter,
                                        onDragOver,
                                        onDragLeave,
                                        onDrop,
                                        onTaskDragStart,
                                        onTaskDragEnd,
                                        onOpenTask,
                                    }: Readonly<BoardColumnProps>) {
    const canDragStatus = id !== null && canReorderStatuses;
    const statusDropTarget = statusDrag.dropTarget?.id === id ? statusDrag.dropTarget : null;
    const statusDropShadowOffset = statusDropTarget?.side === 'before' ? '2px' : '-2px';

    return (
        <Paper
            component="section"
            aria-label={name}
            data-cy="status-column"
            data-status-id={id ?? 'unassigned'}
            withBorder
            radius="sm"
            bg="gray.0"
            onDragEnter={canEdit ? () => onDragEnter(id) : undefined}
            onDragOver={event => {
                if (!canEdit) return;
                if (statusDrag.draggedId === null) onDragOver(event, id);
                else if (id !== null) statusDrag.dragOver(event, id);
            }}
            onDragLeave={event => {
                if (!canEdit) return;
                if (statusDrag.draggedId === null) onDragLeave(event);
                else if (id !== null) statusDrag.dragLeave(event, id);
            }}
            onDrop={event => {
                if (!canEdit) return;
                if (statusDrag.draggedId === null) void onDrop(event, id);
                else if (id !== null) void statusDrag.drop(event, id);
            }}
            style={{
                flex: '1 0 300px',
                minWidth: 300,
                minHeight: 610,
                display: 'flex',
                flexDirection: 'column',
                opacity: id !== null && statusDrag.draggedId === id ? 0.5 : 1,
                boxShadow: statusDropTarget
                    ? `inset ${statusDropShadowOffset} 0 var(--mantine-color-blue-6)`
                    : undefined,
            }}
        >
            <Group
                justify="space-between"
                p="sm"
                data-cy="status-column-header"
                draggable={canDragStatus}
                onDragStart={canDragStatus ? event => statusDrag.startDrag(event, id) : undefined}
                onDragEnd={statusDrag.endDrag}
                style={canDragStatus ? {cursor: 'grab', userSelect: 'none'} : undefined}
            >
                <Title order={2} size="md" fw={600} data-cy="status-column-name">{name}</Title>
                <Text size="sm" c="dimmed">{items.length}</Text>
            </Group>

            <Divider />

            <Stack gap="sm" p="xs" style={{ flex: 1 }}>
                <TaskList
                    tasks={items}
                    draggedTaskId={draggedTaskId}
                    onDragStart={canEdit ? onTaskDragStart : undefined}
                    onDragEnd={canEdit ? onTaskDragEnd : undefined}
                    onOpenTask={onOpenTask}
                />
                {canEdit && <AddTaskButton
                    statusId={id}
                    fullWidth
                    mt="auto"
                    dataCy={{trigger: 'add-column-task', title: 'task-title', submit: 'create-task'}}
                />}
            </Stack>
        </Paper>
    );
}
