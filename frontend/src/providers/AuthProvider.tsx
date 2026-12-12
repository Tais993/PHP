import {useEffect, useRef, useState} from 'react';
import type {ReactNode} from 'react';
import type {AuthSession} from '../api/auth.ts';
import {ApiResponseError, authenticatedRequest} from '../api/request.ts';
import type {request} from '../api/request.ts';
import {AuthContext} from './AuthContext.ts';

type ActiveSession = {
    session: AuthSession;
    expiresAt: number;
    controller: AbortController;
    request: typeof request;
    expire: () => void;
};

const signedOutRequest: typeof request = async () => {
    throw new ApiResponseError('Sign in to continue.', 401);
};

export function AuthProvider({children}: {children: ReactNode}) {
    const [active, setActive] = useState<ActiveSession | null>(null);
    const currentSession = useRef<ActiveSession | null>(null);

    function signOut() {
        const previous = currentSession.current;
        currentSession.current = null;
        previous?.controller.abort();
        setActive(null);
    }

    function setSession(session: AuthSession) {
        const controller = new AbortController();
        const expiresAt = Date.now() + session.expiresInSeconds * 1000;

        function expire() {
            if (currentSession.current?.controller === controller) {
                signOut();
            }
        }

        const next: ActiveSession = {
            session, expiresAt, controller, expire,
            request: authenticatedRequest(session.accessToken, expiresAt, controller.signal, expire),
        };
        currentSession.current?.controller.abort();
        currentSession.current = next;
        setActive(next);
    }

    useEffect(() => {
        if (!active) return;

        const {expiresAt, expire} = active;
        let timer: ReturnType<typeof setTimeout>;
        function scheduleExpiry() {
            const remaining = expiresAt - Date.now();
            if (remaining <= 0) {
                expire();
                return;
            }
            timer = setTimeout(scheduleExpiry, Math.min(remaining, 2_147_483_647));
        }
        scheduleExpiry();
        return () => clearTimeout(timer);
    }, [active]);

    return (
        <AuthContext.Provider value={{
            session: active?.session ?? null,
            request: active?.request ?? signedOutRequest,
            setSession,
            signOut,
        }}>
            {children}
        </AuthContext.Provider>
    );
}
