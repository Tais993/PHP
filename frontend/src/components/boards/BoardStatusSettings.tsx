import {useAuth} from '../../providers/AuthContext.ts';
import {type SubmitEvent, useCallback, useState} from 'react';
import {ActionIcon, Alert, Button, Group, Modal, Paper, Stack, Text, TextInput, Title} from '@mantine/core';
import {ApiResponseError} from '../../api/request.ts';
import {useAsyncResource} from '../../providers/useAsyncResource.ts';
import type {TaskDataStatus} from '../types/TaskDataStatus.ts';

type StatusAction =
    | { kind: 'add' }
    | { kind: 'rename' | 'delete'; status: TaskDataStatus };

function orderStatuses(statuses: TaskDataStatus[]) {
    return [...statuses].sort((a, b) => a.position - b.position || a.id - b.id);
}

export default function BoardStatusSettings({boardId, readOnly}: Readonly<{boardId: number; readOnly: boolean}>) {
    const [reloadCount, setReloadCount] = useState(0);
    const [pending, setPending] = useState(false);
    const [action, setAction] = useState<StatusAction | null>(null);
    const [name, setName] = useState('');
    const [error, setError] = useState<string | null>(null);
    const {request} = useAuth();
    const loadStatuses = useCallback(async (signal: AbortSignal) => {
        const response = await request(`/boards/${boardId}/status`, {cache: 'no-store', signal}, {
            fallbackMessage: 'Could not load statuses.',
        });
        return orderStatuses(await response.json() as TaskDataStatus[]);
    }, [boardId, request]);
    const {data: statuses, loading, error: loadError, updateData} = useAsyncResource(
        `${boardId}:${reloadCount}`, loadStatuses, 'Could not load statuses.',
    );

    const trimmedName = name.trim();
    const nameTaken = statuses?.some(status => status.name === trimmedName
        && (action?.kind !== 'rename' || status.id !== action.status.id));
    const unchanged = action?.kind === 'rename' && trimmedName === action.status.name;
    const canSaveName = trimmedName.length > 0 && !nameTaken && !unchanged;
    const busy = pending || loading;

    function open(nextAction: StatusAction) {
        setName(nextAction.kind === 'rename' ? nextAction.status.name : '');
        setError(null);
        setAction(nextAction);
    }

    function close() {
        if (pending) return;
        setError(null);
        setAction(null);
    }

    async function save(change: (current: TaskDataStatus[], signal: AbortSignal) => Promise<TaskDataStatus[]>) {
        if (!statuses || busy) return;
        setError(null);
        setPending(true);
        try {
            const updated = await change(statuses, AbortSignal.timeout(15_000));
            updateData(() => orderStatuses(updated));
            setAction(null);
        } catch (exception) {
            if (exception instanceof ApiResponseError && exception.status < 500) {
                setError(exception.message);
                if (!action || exception.status === 404) setReloadCount(current => current + 1);
            } else {
                setAction(null);
                setError('Could not confirm the status change. Check the refreshed list before trying again.');
                setReloadCount(current => current + 1);
            }
        } finally {
            setPending(false);
        }
    }

    async function submit(event: SubmitEvent<HTMLFormElement>) {
        event.preventDefault();
        if (!action || (action.kind !== 'delete' && !canSaveName)) return;

        await save(async (current, signal) => {
            if (action.kind === 'delete') {
                await request(`/board-status/${action.status.id}`, {method: 'DELETE', signal}, {
                    fallbackMessage: 'Could not delete status.',
                    parseProblemDetail: true,
                });
                return current.filter(status => status.id !== action.status.id);
            }

            const adding = action.kind === 'add';
            const response = await request(adding ? '/board-status' : `/board-status/${action.status.id}`, {
                method: adding ? 'POST' : 'PATCH',
                headers: {'Content-Type': 'application/json'},
                body: JSON.stringify(adding ? {
                    boardId,
                    name: trimmedName,
                    position: Math.min((current.at(-1)?.position ?? -1) + 1, 2_147_483_647),
                } : {title: trimmedName}),
                signal,
            }, {
                fallbackMessage: adding ? 'Could not add status.' : 'Could not rename status.',
                parseProblemDetail: true,
            });
            const saved: TaskDataStatus = await response.json();
            return adding ? [...current, saved] : current.map(status => status.id === saved.id ? saved : status);
        });
    }

    function move(index: number, offset: number) {
        void save(async (current, signal) => {
            const statusIds = current.map(status => status.id);
            const [id] = statusIds.splice(index, 1);
            statusIds.splice(index + offset, 0, id);
            const response = await request(`/boards/${boardId}/status-order`, {
                method: 'PUT',
                headers: {'Content-Type': 'application/json'},
                body: JSON.stringify({statusIds}),
                signal,
            }, {
                fallbackMessage: 'Could not reorder statuses.',
                parseProblemDetail: true,
            });
            return response.json();
        });
    }

    const deleting = action?.kind === 'delete';
    const actionLabel = deleting ? 'Delete status' : action?.kind === 'rename' ? 'Rename status' : 'Add status';

    return (
        <Paper component="section" aria-labelledby="board-status-heading" withBorder p="lg">
            <Stack>
                <Group justify="space-between">
                    <Title id="board-status-heading" order={2} size="h3">Statuses</Title>
                    {!readOnly && <Button variant="default" data-cy="add-status" disabled={busy || !statuses} onClick={() => open({kind: 'add'})}>
                        Add status
                    </Button>}
                </Group>
                {loading && <Text role="status" c="dimmed" data-cy="statuses-loading">Loading statuses...</Text>}
                {pending && <Text role="status" c="dimmed">Saving status change...</Text>}
                {loadError && (
                    <Group justify="space-between">
                        <Alert role="alert" color="red" data-cy="statuses-load-error">{loadError}</Alert>
                        <Button variant="default" data-cy="retry-statuses" onClick={() => setReloadCount(current => current + 1)}>Retry</Button>
                    </Group>
                )}
                {!action && error && <Alert role="alert" color="red" data-cy="status-change-error">{error}</Alert>}
                {statuses?.length === 0 && <Text c="dimmed" data-cy="statuses-empty">No statuses yet.</Text>}
                {statuses && statuses.length > 0 && (
                    <Stack component="ol" aria-label="Status order" gap="xs" p={0} m={0} style={{listStyle: 'none'}}>
                        {statuses.map((status, index) => (
                            <Group component="li" key={status.id} data-cy="status-row" data-status-id={status.id}
                                   justify="space-between" gap="xs">
                                <Text data-cy="status-row-name" style={{overflowWrap: 'anywhere'}}>{status.name}</Text>
                                {!readOnly && <Group gap={4} wrap="nowrap">
                                    <ActionIcon variant="default" aria-label={`Move ${status.name} up`}
                                                data-cy="move-status-up"
                                                disabled={busy || index === 0}
                                                onClick={() => move(index, -1)}>↑</ActionIcon>
                                    <ActionIcon variant="default" aria-label={`Move ${status.name} down`}
                                                data-cy="move-status-down"
                                                disabled={busy || index === statuses.length - 1}
                                                onClick={() => move(index, 1)}>↓</ActionIcon>
                                    <Button variant="subtle" size="compact-sm" aria-label={`Rename ${status.name}`} data-cy="rename-status"
                                            disabled={busy}
                                            onClick={() => open({kind: 'rename', status})}>Rename</Button>
                                    <Button variant="subtle" color="red" size="compact-sm"
                                            aria-label={`Delete ${status.name}`} data-cy="delete-status"
                                            disabled={busy}
                                            onClick={() => open({kind: 'delete', status})}>Delete</Button>
                                </Group>}
                            </Group>
                        ))}
                    </Stack>
                )}
                <Modal opened={!readOnly && action !== null} onClose={close} title={actionLabel} centered
                       closeOnClickOutside={!pending} closeOnEscape={!pending} withCloseButton={!pending}>
                    <form onSubmit={submit} data-cy="status-form">
                        <Stack>
                            {error && <Alert role="alert" color="red" data-cy="status-form-error">{error}</Alert>}
                            {deleting ? (
                                <Text data-cy="delete-status-warning">Delete “{action.status.name}”? Tasks with this status will become
                                    unassigned.</Text>
                            ) : (
                                <TextInput label="Status name" name="statusName" data-cy="status-name" value={name} required
                                           maxLength={255} disabled={pending} data-autofocus
                                           onChange={event => setName(event.currentTarget.value)}
                                           error={nameTaken && <span data-cy="status-name-error">A status with this name already exists.</span>}/>
                            )}
                            <Group justify="flex-end">
                                <Button variant="default" data-cy="cancel-status-change" onClick={close} disabled={pending}
                                        data-autofocus={deleting || undefined}>Cancel</Button>
                                <Button type="submit" data-cy="save-status-change" color={deleting ? 'red' : undefined} loading={pending}
                                        disabled={busy || !statuses || (!deleting && !canSaveName)}>{actionLabel}</Button>
                            </Group>
                        </Stack>
                    </form>
                </Modal>
            </Stack>
        </Paper>
    );
}
