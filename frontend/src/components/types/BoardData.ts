import type {BoardRole} from './BoardMember.ts';

export type BoardData = {
    id: number
    title: string
    description: string
    role: BoardRole
}
