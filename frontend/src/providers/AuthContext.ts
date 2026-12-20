import {createContext, useContext} from 'react';
import type {request} from '../api/request.ts';
import type {AuthSession} from '../api/auth.ts';

type AuthContextValue = {
    request: typeof request;
    session: AuthSession | null;
    setSession: (session: AuthSession) => void;
    updateSessionEmail: (email: string) => void;
    signOut: () => void;
};

export const AuthContext = createContext<AuthContextValue | null>(null);

export function useAuth(): AuthContextValue {
    const auth = useContext(AuthContext);
    if (!auth) {
        throw new Error('useAuth must be inside AuthProvider');
    }
    return auth;
}
