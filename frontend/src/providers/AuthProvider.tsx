import {useState} from 'react';
import type {ReactNode} from 'react';
import type {AuthSession} from '../api/auth.ts';
import {AuthContext} from './AuthContext.ts';

export function AuthProvider({children}: {children: ReactNode}) {
    const [session, setSession] = useState<AuthSession | null>(null);

    function signOut() {
        setSession(null);
    }

    return (
        <AuthContext.Provider value={{session, setSession, signOut}}>
            {children}
        </AuthContext.Provider>
    );
}
