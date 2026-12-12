import {type SubmitEvent, useCallback, useState} from 'react';
import {Alert, Button, Group, Modal, NativeSelect, Paper, Stack, Text, TextInput, Title} from '@mantine/core';
import {ApiResponseError} from '../../api/request.ts';
import {useAuth} from '../../providers/AuthContext.ts';
import type {BoardMemberChange} from '../../providers/BoardsContext.ts';
import {useAsyncResource} from '../../providers/useAsyncResource.ts';
import type {BoardMember, BoardRole} from '../types/BoardMember.ts';

const roleLabels = {VIEWER: 'Viewer', EDITOR: 'Editor', OWNER: 'Owner'} satisfies Record<BoardRole, string>;
const roleOptions = Object.entries(roleLabels).map(([value, label]) => ({value, label}));

type Props = {
    boardId: number;
    loadMembers: (boardId: number, signal: AbortSignal) => Promise<BoardMember[]>;
    changeMember: (boardId: number, change: BoardMemberChange) => Promise<BoardMember | undefined>;
};

export default function BoardCollaboratorSettings({boardId, loadMembers, changeMember}: Readonly<Props>) {
    const {session} = useAuth();
    const [email, setEmail] = useState('');
    const [role, setRole] = useState<BoardRole>('VIEWER');
    const [pending, setPending] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const [removing, setRemoving] = useState<BoardMember | null>(null);
    const load = useCallback((signal: AbortSignal) => loadMembers(boardId, signal), [boardId, loadMembers]);
    const {data: members, loading, error: loadError, updateData, refresh} = useAsyncResource(
        String(boardId), load, 'Could not load collaborators.',
    );
    const currentMember = members?.find(member => member.accountId === session?.account.id);
    const canManage = currentMember?.role === 'OWNER';
    const ownerCount = members?.filter(member => member.role === 'OWNER').length;
    const busy = pending || loading || loadError !== null;

    async function save(change: BoardMemberChange) {
        if (busy || !canManage) return;
        setPending(true);
        setError(null);
        try {
            const added = await changeMember(boardId, change);
            if (change.kind === 'add' && added) {
                updateData(current => [...current, added]);
                setEmail('');
                setRole('VIEWER');
            } else if (change.kind === 'role') {
                updateData(current => current.map(member =>
                    member.accountId === change.accountId ? {...member, role: change.role} : member));
                refresh();
            } else if (change.kind === 'remove') {
                updateData(current => current.filter(member => member.accountId !== change.accountId));
                setRemoving(null);
                if (change.accountId !== session?.account.id) refresh();
            }
        } catch (exception) {
            if (exception instanceof ApiResponseError) {
                setError(exception.message);
                if (exception.status === 403 || exception.status === 409 || exception.status >= 500 ||
                    (exception.status === 404 && change.kind !== 'add')) {
                    setRemoving(null);
                    refresh();
                }
            } else {
                setError('Could not confirm the collaborator change. Check the refreshed list before trying again.');
                setRemoving(null);
                refresh();
            }
        } finally {
            setPending(false);
        }
    }

    function add(event: SubmitEvent<HTMLFormElement>) {
        event.preventDefault();
        if (email.trim()) void save({kind: 'add', email: email.trim(), role});
    }

    return (
        <Paper component="section" aria-labelledby="collaborators-heading" withBorder p="lg">
            <Stack>
                <Title id="collaborators-heading" order={2} size="h3">Collaborators</Title>
                {loading && (
                    <Text role="status" c="dimmed">
                        {members ? 'Refreshing collaborators...' : 'Loading collaborators...'}
                    </Text>
                )}
                {loadError && (
                    <Group justify="space-between">
                        <Alert color="red" role="alert">{loadError}</Alert>
                        <Button variant="default" onClick={refresh}>Retry</Button>
                    </Group>
                )}
                {error && !removing && <Alert color="red" role="alert">{error}</Alert>}
                {members?.length === 0 && <Text c="dimmed">No collaborators yet.</Text>}
                {members && members.length > 0 && (
                    <Stack component="ul" gap="xs" p={0} m={0} style={{listStyle: 'none'}}>
                        {members.map(member => {
                            const finalOwner = member.role === 'OWNER' && ownerCount === 1;
                            return (
                                <Group component="li" key={member.accountId} justify="space-between">
                                    <Text style={{overflowWrap: 'anywhere'}}>
                                        {member.email}{member === currentMember && ' (you)'}
                                    </Text>
                                    {canManage && !finalOwner ? (
                                        <Group gap="xs">
                                            <NativeSelect
                                                aria-label={`Role for ${member.email}`}
                                                data={roleOptions}
                                                value={member.role}
                                                disabled={busy}
                                                onChange={event => void save({
                                                    kind: 'role',
                                                    accountId: member.accountId,
                                                    role: event.currentTarget.value as BoardRole,
                                                })}
                                            />
                                            <Button variant="subtle" color="red" disabled={busy}
                                                    aria-label={`Remove ${member.email}`}
                                                    onClick={() => {
                                                        setError(null);
                                                        setRemoving(member);
                                                    }}>
                                                Remove
                                            </Button>
                                        </Group>
                                    ) : <Text size="sm">{roleLabels[member.role]}</Text>}
                                </Group>
                            );
                        })}
                    </Stack>
                )}
                {canManage && (
                    <form aria-label="Add collaborator" onSubmit={add}>
                        <Group align="end">
                            <TextInput label="Account email" type="email" required maxLength={254} value={email}
                                       disabled={busy} onChange={event => setEmail(event.currentTarget.value)}/>
                            <NativeSelect label="Role" data={roleOptions} value={role} disabled={busy}
                                          onChange={event => setRole(event.currentTarget.value as BoardRole)}/>
                            <Button type="submit" disabled={busy || !email.trim()}>Add collaborator</Button>
                        </Group>
                    </form>
                )}
                <Modal opened={removing !== null} onClose={() => setRemoving(null)} title="Remove collaborator" centered
                       closeOnClickOutside={!pending} closeOnEscape={!pending} withCloseButton={!pending}>
                    {removing && (
                        <Stack>
                            {error && <Alert role="alert" color="red">{error}</Alert>}
                            <Text>Remove access for {removing.email}?</Text>
                            <Group justify="flex-end">
                                <Button variant="default" disabled={pending} onClick={() => setRemoving(null)}>Cancel</Button>
                                <Button color="red" loading={pending} disabled={busy}
                                        onClick={() => void save({kind: 'remove', accountId: removing.accountId})}>
                                    Remove access
                                </Button>
                            </Group>
                        </Stack>
                    )}
                </Modal>
            </Stack>
        </Paper>
    );
}
