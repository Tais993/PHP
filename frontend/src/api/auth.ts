import {request} from './request.ts';

export type AuthCredentials = {
    email: string;
    password: string;
};

export type AuthSession = {
    account: {id: number; email: string};
    accessToken: string;
    tokenType: 'Bearer';
    expiresInSeconds: number;
};

async function authenticate(
    path: string,
    credentials: AuthCredentials,
    fallbackMessage: string,
    signal: AbortSignal,
): Promise<AuthSession> {
    const response = await request(path, {
        method: 'POST',
        headers: {'Content-Type': 'application/json'},
        body: JSON.stringify(credentials),
        signal,
    }, {fallbackMessage, parseProblemDetail: true});
    return response.json();
}

export function login(credentials: AuthCredentials, signal: AbortSignal): Promise<AuthSession> {
    return authenticate('auth/login', credentials, 'Could not sign in.', signal);
}

export function register(credentials: AuthCredentials, signal: AbortSignal): Promise<AuthSession> {
    return authenticate('auth/register', credentials, 'Could not create an account.', signal);
}
