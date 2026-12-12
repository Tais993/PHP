import {createContext} from 'react';
import type {BoardMember, BoardRole} from '../components/types/BoardMember.ts';
import type {BoardData} from '../components/types/BoardData.ts';

export type NewBoard = {
    title: string;
    description: string;
};

export type BoardChanges = Partial<NewBoard>;

export type BoardMemberChange =
    | {kind: 'add'; email: string; role: BoardRole}
    | {kind: 'role'; accountId: number; role: BoardRole}
    | {kind: 'remove'; accountId: number};

type BoardsContextValue = {
    boards: BoardData[];
    loading: boolean;
    error: string | null;
    createBoard: (input: NewBoard) => Promise<void>;
    loadMembers: (boardId: number, signal: AbortSignal) => Promise<BoardMember[]>;
    changeMember: (boardId: number, change: BoardMemberChange) => Promise<BoardMember | undefined>;
    updateBoard: (boardId: number, changes: BoardChanges) => Promise<void>;
};

export const BoardsContext = createContext<BoardsContextValue | null>(null);
