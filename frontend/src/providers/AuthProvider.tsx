import {useEffect, useRef, useState} from 'react';
import type {ReactNode} from 'react';
import type {AuthSession} from '../api/auth.ts';
import {ApiResponseError, authenticatedRequest} from '../api/request.ts';
import type {request} from '../api/request.ts';
import {AuthContext} from './AuthContext.ts';

type StoredSession = {
    session: AuthSession;
    expiresAt: number;
};

type ActiveSession = StoredSession & {
    controller: AbortController;
    request: typeof request;
    expire: () => void;
};

const sessionStorageKey = 'php.authSession';

function readStoredSession(): StoredSession | null {
    try {
        const value = sessionStorage.getItem(sessionStorageKey);
        if (!value) return null;

        const stored = JSON.parse(value) as StoredSession | null;
        if (
            stored &&
            Number.isFinite(stored.expiresAt) &&
            stored.expiresAt > Date.now() &&
            typeof stored.session?.accessToken === 'string' &&
            stored.session.accessToken.length > 0 &&
            stored.session.tokenType === 'Bearer' &&
            Number.isFinite(stored.session.expiresInSeconds) &&
            Number.isSafeInteger(stored.session.account?.id) &&
            typeof stored.session.account?.email === 'string'
        ) {
            return stored;
        }
    } catch {
        // Storage may be unavailable or contain invalid JSON.
    }
    return null;
}

function writeStoredSession(stored: StoredSession | null) {
    try {
        if (stored) {
            sessionStorage.setItem(sessionStorageKey, JSON.stringify(stored));
        } else {
            sessionStorage.removeItem(sessionStorageKey);
        }
    } catch {
        // Keep the in-memory session usable when storage is unavailable.
    }
}

const signedOutRequest: typeof request = async () => {
    throw new ApiResponseError('Sign in to continue.', 401);
};

export function AuthProvider({children}: {children: ReactNode}) {
    const [active, setActive] = useState<ActiveSession | null>(() => {
        const stored = readStoredSession();
        return stored ? createActiveSession(stored) : null;
    });
    const currentSession = useRef(active);

    function signOut() {
        currentSession.current?.expire();
        currentSession.current = null;
    }

    function createActiveSession({session, expiresAt}: StoredSession): ActiveSession {
        const controller = new AbortController();

        function expire() {
            if (controller.signal.aborted) return;

            controller.abort();
            writeStoredSession(null);
            setActive(null);
        }

        return {
            session, expiresAt, controller, expire,
            request: authenticatedRequest(session.accessToken, expiresAt, controller.signal, expire),
        };
    }

    function setSession(session: AuthSession) {
        const stored = {session, expiresAt: Date.now() + session.expiresInSeconds * 1000};
        const next = createActiveSession(stored);
        currentSession.current?.controller.abort();
        currentSession.current = next;
        writeStoredSession(stored);
        setActive(next);
    }

    useEffect(() => {
        if (!active) {
            if (!currentSession.current) writeStoredSession(null);
            return;
        }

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
