export type BoardRole = 'VIEWER' | 'EDITOR' | 'OWNER';

export type BoardMember = {
    accountId: number;
    email: string;
    role: BoardRole;
};
