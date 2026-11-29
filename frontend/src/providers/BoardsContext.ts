import {createContext} from 'react';
import type {BoardData} from '../components/types/BoardData.ts';

export type NewBoard = {
    title: string;
    description: string;
};

export type BoardChanges = Partial<NewBoard>;

type BoardsContextValue = {
    boards: BoardData[];
    loading: boolean;
    error: string | null;
    createBoard: (input: NewBoard) => Promise<void>;
    updateBoard: (boardId: number, changes: BoardChanges) => Promise<void>;
};

export const BoardsContext = createContext<BoardsContextValue | null>(null);
