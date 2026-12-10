import {type ReactNode, useCallback, useMemo, useRef} from 'react';
import type {BoardData} from "../components/types/BoardData.ts";
import {request} from '../api/request.ts';
import {type BoardChanges, BoardsContext, type NewBoard} from './BoardsContext.ts';
import {useAsyncResource} from './useAsyncResource.ts';
import {useAuth} from './AuthContext.ts';

export function BoardsProvider({children}: { readonly children: ReactNode }) {
    const {session} = useAuth();
    const loadBoards = useCallback(async (signal: AbortSignal): Promise<BoardData[]> => {
        const response = await request('/boards', {signal}, {fallbackMessage: 'Could not load boards'});
        return response.json();
    }, []);
    const {data, loading, error, updateData} = useAsyncResource('boards', loadBoards, 'Could not load boards');
    const pendingBoardSaves = useRef(new Set<number>());

    const createBoard = useCallback(async (input: NewBoard): Promise<void> => {
        if (!session) {
            throw new Error('Sign in to create a board.');
        }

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
                Authorization: `Bearer ${session.accessToken}`,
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
    }, [session, loading, error, updateData]);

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
    }, [updateData]);

    const value = useMemo(() => ({boards: data ?? [], loading, error, createBoard, updateBoard}),
        [data, loading, error, createBoard, updateBoard]);

    return (
        <BoardsContext.Provider value={value}>
            {children}
        </BoardsContext.Provider>
    );
}
