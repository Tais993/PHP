import {type ReactNode, useCallback, useMemo, useRef} from 'react';
import type {BoardData} from "../components/types/BoardData.ts";
import type {BoardMember} from '../components/types/BoardMember.ts';
import {type BoardChanges, type BoardMemberChange, BoardsContext, type NewBoard} from './BoardsContext.ts';
import {useAsyncResource} from './useAsyncResource.ts';
import {useAuth} from './AuthContext.ts';

export function BoardsProvider({children}: { readonly children: ReactNode }) {
    const {request, session} = useAuth();
    const accountId = session?.account.id;
    const loadBoards = useCallback(async (signal: AbortSignal): Promise<BoardData[]> => {
        const response = await request('/boards', {signal}, {fallbackMessage: 'Could not load boards'});
        return response.json();
    }, [request]);
    const {data, loading, error, updateData} = useAsyncResource('boards', loadBoards, 'Could not load boards');
    const pendingBoardSaves = useRef(new Set<number>());

    const createBoard = useCallback(async (input: NewBoard): Promise<void> => {
        // Prevent the initial load from overwriting a newly created board.
        if (loading) {
            throw new Error('Wait until boards have finished loading');
        }

        if (error) {
            throw new Error('Reload the boards before creating a board');
        }

        const title = input.title.trim();

        if (!title || title.length > 255) {
            throw new Error('Board title must contain 1–255 characters');
        }

        const response = await request('/boards', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
            },
            body: JSON.stringify({
                ...input,
                title,
            }),
        }, {fallbackMessage: 'Could not create board', parseProblemDetail: true});

        const createdBoard: BoardData = await response.json();

        updateData(current =>
            current.some(board => board.id === createdBoard.id)
                ? current
                : [...current, createdBoard],
        );
    }, [request, loading, error, updateData]);

    const updateBoard = useCallback(async (boardId: number, changes: BoardChanges): Promise<void> => {
        const pending = pendingBoardSaves.current;
        if (pending.has(boardId)) {
            throw new Error('Board settings are already being saved.');
        }

        pending.add(boardId);
        try {
            const response = await request(`/boards/${boardId}`, {
                method: 'PATCH',
                headers: {'Content-Type': 'application/json'},
                body: JSON.stringify(changes),
                signal: AbortSignal.timeout(15_000),
            }, {
                fallbackMessage: 'Could not save board settings.',
                notFoundMessage: 'Board not found.',
                parseProblemDetail: true,
            });
            const savedBoard: BoardData = await response.json();
            updateData(current => current.map(board => board.id === savedBoard.id ? savedBoard : board));
        } finally {
            pending.delete(boardId);
        }
    }, [request, updateData]);

    const loadMembers = useCallback(async (boardId: number, signal: AbortSignal): Promise<BoardMember[]> => {
        const response = await request(`/boards/${boardId}/members`, {signal}, {
            fallbackMessage: 'Could not load collaborators.',
        });
        const members: BoardMember[] = await response.json();
        signal.throwIfAborted();
        const currentMember = members.find(member => member.accountId === accountId);
        if (currentMember) {
            updateData(boards => boards.map(board => board.id === boardId && board.role !== currentMember.role
                ? {...board, role: currentMember.role}
                : board));
        }
        return members;
    }, [request, accountId, updateData]);

    const changeMember = useCallback(async (boardId: number, change: BoardMemberChange) => {
        const path = `/boards/${boardId}/members`;
        const signal = AbortSignal.timeout(15_000);
        const headers = {'Content-Type': 'application/json'};
        const options = {fallbackMessage: 'Could not save collaborator change.', parseProblemDetail: true};

        if (change.kind === 'add') {
            const response = await request(path, {
                method: 'POST', headers, signal,
                body: JSON.stringify({email: change.email, role: change.role}),
            }, options);
            return await response.json() as BoardMember;
        }

        const memberPath = `${path}/${change.accountId}`;
        if (change.kind === 'remove') {
            await request(memberPath, {method: 'DELETE', signal}, options);
            if (change.accountId === accountId) {
                updateData(current => current.filter(board => board.id !== boardId));
            }
        } else {
            await request(memberPath, {
                method: 'PATCH', headers, signal, body: JSON.stringify({role: change.role}),
            }, options);
            if (change.accountId === accountId) {
                updateData(current => current.map(board => board.id === boardId ? {...board, role: change.role} : board));
            }
        }
        return undefined;
    }, [request, accountId, updateData]);

    const value = useMemo(() => ({boards: data ?? [], loading, error, createBoard, updateBoard, loadMembers, changeMember}),
        [data, loading, error, createBoard, updateBoard, loadMembers, changeMember]);

    return (
        <BoardsContext.Provider value={value}>
            {children}
        </BoardsContext.Provider>
    );
}
