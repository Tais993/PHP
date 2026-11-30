import {type SubmitEvent, useState} from 'react';
import {Alert, Button, Divider, Group, Popover, Stack, TextInput} from '@mantine/core';
import type {ViewMutationStatus} from '../../providers/boardViewSettings.ts';
import type {BoardViewData} from '../types/BoardViewData.ts';

type ViewOptionsPopoverProps = {
    view: BoardViewData;
    mutationStatus: ViewMutationStatus;
    onSave: (name: string) => Promise<boolean>;
    onDuplicate: (name: string) => Promise<boolean>;
    onRefresh: () => Promise<boolean>;
};

export default function ViewOptionsPopover({
    view,
    mutationStatus,
    onSave,
    onDuplicate,
    onRefresh,
}: Readonly<ViewOptionsPopoverProps>) {
    const [draft, setDraft] = useState<string | null>(null);
    const [saving, setSaving] = useState(false);
    const [duplicating, setDuplicating] = useState(false);
    const [refreshing, setRefreshing] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const trimmedName = draft?.trim() ?? '';
    const changed = trimmedName !== view.name;
    const editingDisabled = saving || duplicating || refreshing || mutationStatus.pending || mutationStatus.needsRefresh;

    function openEditor() {
        setDraft(view.name);
        setError(null);
    }

    function closeEditor() {
        if (!saving && !duplicating && !refreshing) {
            setDraft(null);
            setError(null);
        }
    }

    async function saveDetails(event: SubmitEvent) {
        event.preventDefault();
        if (draft === null || editingDisabled) return;

        if (!trimmedName) {
            setError('Enter a view name.');
            return;
        }

        if (trimmedName.length > 255) {
            setError('View names must be 255 characters or fewer.');
            return;
        }

        if (!changed) return;

        setSaving(true);
        setError(null);

        try {
            if (await onSave(trimmedName)) {
                setDraft(null);
            } else {
                setError('Could not save the view changes. Please try again.');
            }
        } catch (exception) {
            setError(exception instanceof Error ? exception.message : 'Could not save the view changes.');
        } finally {
            setSaving(false);
        }
    }

    async function refreshList() {
        setRefreshing(true);
        setError(null);
        try {
            if (await onRefresh()) {
                setDraft(null);
            } else {
                setError('Could not refresh the board view list. Please try again.');
            }
        } catch (exception) {
            setError(exception instanceof Error ? exception.message : 'Could not refresh the board view list.');
        } finally {
            setRefreshing(false);
        }
    }

    async function duplicateView() {
        if (editingDisabled) return;

        setDuplicating(true);
        setError(null);
        try {
            const prefix = 'Copy of ';
            let sourceName = view.name.slice(0, 255 - prefix.length);
            const lastCodeUnit = sourceName.charCodeAt(sourceName.length - 1);
            if (lastCodeUnit >= 0xD800 && lastCodeUnit <= 0xDBFF) {
                sourceName = sourceName.slice(0, -1);
            }

            if (await onDuplicate(`${prefix}${sourceName}`)) {
                setDraft(null);
            } else {
                setError('Could not duplicate the view. Please try again.');
            }
        } catch (exception) {
            setError(exception instanceof Error ? exception.message : 'Could not duplicate the view.');
        } finally {
            setDuplicating(false);
        }
    }

    return (
        <Popover
            position="bottom-start"
            opened={draft !== null}
            onDismiss={closeEditor}
            trapFocus={!mutationStatus.needsRefresh}
            closeOnClickOutside={!saving && !duplicating && !refreshing}
            closeOnEscape={!saving && !duplicating && !refreshing}
            returnFocus
            shadow="md"
            width={320}
        >
            <Popover.Target>
                <Button
                    variant="subtle"
                    color="gray"
                    size="compact-sm"
                    aria-label={`Options for view ${view.name}`}
                    data-cy="view-options"
                    aria-expanded={draft !== null}
                    disabled={mutationStatus.pending}
                    onClick={() => draft !== null ? closeEditor() : openEditor()}
                >
                    ⋯
                </Button>
            </Popover.Target>
            <Popover.Dropdown maw="calc(100vw - 2rem)">
                {draft !== null && (
                    <Stack component="form" gap="sm" onSubmit={saveDetails}>
                        {(error || mutationStatus.error) && (
                            <Alert color="red" role="alert">{error ?? mutationStatus.error}</Alert>
                        )}
                        <TextInput
                            label="View name"
                            data-cy="edit-view-name"
                            value={draft}
                            maxLength={255}
                            required
                            disabled={editingDisabled}
                            onChange={event => setDraft(event.currentTarget.value)}
                        />
                        <Divider/>
                        <Button
                            type="button"
                            variant="default"
                            data-cy="duplicate-view"
                            loading={duplicating}
                            disabled={editingDisabled}
                            onClick={() => void duplicateView()}
                        >
                            Duplicate view
                        </Button>
                        <Group justify="flex-end">
                            {mutationStatus.needsRefresh && (
                                <Button
                                    type="button"
                                    variant="default"
                                    loading={refreshing}
                                    disabled={mutationStatus.pending || refreshing}
                                    onClick={() => void refreshList()}
                                >
                                    Refresh view list
                                </Button>
                            )}
                            <Button
                                type="button"
                                variant="default"
                                onClick={closeEditor}
                                disabled={saving || duplicating || refreshing}
                            >
                                Cancel
                            </Button>
                            <Button type="submit" data-cy="save-view-name" loading={saving} disabled={editingDisabled || !changed}>
                                Save changes
                            </Button>
                        </Group>
                    </Stack>
                )}
            </Popover.Dropdown>
        </Popover>
    );
}
