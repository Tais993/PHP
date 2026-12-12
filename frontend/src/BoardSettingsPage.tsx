import {type SubmitEvent, useContext, useState} from 'react';
import {Alert, Button, Container, Group, Paper, Stack, Text, Textarea, TextInput, Title} from '@mantine/core';
import {Link, useParams} from 'react-router';
import BoardCollaboratorSettings from './components/boards/BoardCollaboratorSettings.tsx';
import BoardStatusSettings from './components/boards/BoardStatusSettings.tsx';
import type {BoardData} from './components/types/BoardData.ts';
import {type BoardChanges, BoardsContext} from './providers/BoardsContext.ts';

type BoardSettingsFormProps = {
    board: BoardData;
    onSave: (changes: BoardChanges) => Promise<void>;
};

function BoardSettingsForm({board, onSave}: Readonly<BoardSettingsFormProps>) {
    const [draft, setDraft] = useState<BoardChanges>({});
    const [saving, setSaving] = useState(false);
    const [saved, setSaved] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const title = draft.title ?? board.title;
    const description = draft.description ?? board.description;
    const updatedTitle = title === board.title ? title : title.trim();
    const titleError = updatedTitle.length === 0 ? 'Enter a board title' : undefined;
    const hasChanges = updatedTitle !== board.title || description !== board.description;

    function edit(changes: BoardChanges) {
        setDraft(current => ({...current, ...changes}));
        setError(null);
        setSaved(false);
    }

    async function submit(event: SubmitEvent<HTMLFormElement>) {
        event.preventDefault();
        if (saving || titleError || !hasChanges) return;

        const changes: BoardChanges = {};
        if (updatedTitle !== board.title) changes.title = updatedTitle;
        if (description !== board.description) changes.description = description;

        setError(null);
        setSaved(false);
        setSaving(true);
        try {
            await onSave(changes);
            setDraft({});
            setSaved(true);
        } catch (exception) {
            setError(exception instanceof Error ? exception.message : 'Could not save board settings.');
        } finally {
            setSaving(false);
        }
    }

    return (
        <Paper withBorder p="lg">
            <form aria-label="Board settings" onSubmit={submit}>
                <Stack>
                    {error && <Alert color="red" role="alert" data-cy="board-settings-error">{error}</Alert>}
                    <TextInput
                        label="Title"
                        name="title"
                        data-cy="board-settings-title"
                        value={title}
                        onChange={event => edit({title: event.currentTarget.value})}
                        required
                        maxLength={255}
                        error={titleError && <span data-cy="board-title-error">{titleError}</span>}
                        disabled={saving}
                    />
                    <Textarea
                        label="Description"
                        name="description"
                        data-cy="board-settings-description"
                        value={description}
                        onChange={event => edit({description: event.currentTarget.value})}
                        minRows={4}
                        maxRows={12}
                        autosize
                        disabled={saving}
                    />
                    <Group justify="space-between">
                        <Text role="status" size="sm" data-cy="board-settings-saved">{saved && 'Board settings saved.'}</Text>
                        <Button type="submit" data-cy="save-board-settings" loading={saving}
                                disabled={saving || Boolean(titleError) || !hasChanges}>
                            Save changes
                        </Button>
                    </Group>
                </Stack>
            </form>
        </Paper>
    );
}

export default function BoardSettingsPage() {
    const {boardId} = useParams();
    const context = useContext(BoardsContext);
    if (!context) {
        throw new Error('BoardSettingsPage must be inside BoardsProvider');
    }

    const id = Number(boardId);
    const validId = boardId !== undefined && /^[1-9]\d*$/.test(boardId) && Number.isSafeInteger(id);
    const {boards, loading, error, updateBoard, loadMembers, changeMember} = context;
    const board = validId ? boards.find(board => board.id === id) : undefined;
    const canEdit = board?.role === 'EDITOR' || board?.role === 'OWNER';

    return (
        <Container size="sm" py="xl">
            <Stack gap="lg">
                <Group justify="space-between">
                    <Title order={1} size="h2">Board settings</Title>
                    {board && (
                        <Button variant="default" component={Link} to={`/boards/${board.id}`} data-cy="back-to-board">
                            Back to board
                        </Button>
                    )}
                </Group>
                {validId && loading && <Text role="status" c="dimmed">Loading board...</Text>}
                {validId && error && <Alert role="alert" color="red">{error}</Alert>}
                {!validId && <Alert role="alert" color="red">Invalid board ID.</Alert>}
                {validId && !loading && !error && !board && <Alert role="alert" color="red">Board not found.</Alert>}
                {board && (
                    <Stack key={board.id} gap="lg">
                        {!canEdit ? (
                            <Paper withBorder p="lg">
                                <Title order={2} size="h3">{board.title}</Title>
                                {board.description && <Text style={{whiteSpace: 'pre-wrap'}}>{board.description}</Text>}
                            </Paper>
                        ) : <BoardSettingsForm board={board} onSave={changes => updateBoard(board.id, changes)}/>}
                        <BoardStatusSettings boardId={board.id} readOnly={!canEdit}/>
                        <BoardCollaboratorSettings boardId={board.id} loadMembers={loadMembers} changeMember={changeMember}/>
                    </Stack>
                )}
            </Stack>
        </Container>
    );
}
