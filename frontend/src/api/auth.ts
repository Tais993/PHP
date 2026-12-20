import {apiUrl, config} from '../config.ts';
import {request} from './request.ts';

export type AuthCredentials = {
    email: string;
    password: string;
};

export type RegistrationCredentials = AuthCredentials & {name: string};

export type AuthSession = {
    account: {id: number; email: string};
    accessToken: string;
    tokenType: 'Bearer';
    expiresInSeconds: number;
};

async function authenticate(
    path: string,
    body: AuthCredentials | RegistrationCredentials | {ticket: string},
    fallbackMessage: string,
    signal?: AbortSignal,
): Promise<AuthSession> {
    const response = await request(path, {
        method: 'POST',
        headers: {'Content-Type': 'application/json'},
        body: JSON.stringify(body),
        signal,
    }, {fallbackMessage, parseProblemDetail: true});
    return response.json();
}

export function login(credentials: AuthCredentials, signal: AbortSignal): Promise<AuthSession> {
    return authenticate('auth/login', credentials, 'Could not sign in.', signal);
}

export function register(credentials: RegistrationCredentials, signal: AbortSignal): Promise<AuthSession> {
    return authenticate('auth/register', credentials, 'Could not create an account.', signal);
}

export function gitHubAuthorizationUrl(): string {
    return apiUrl(`${config.gitHubAuthorizationBasePath}/github`);
}

export function exchangeGitHubTicket(ticket: string): Promise<AuthSession> {
    return authenticate('auth/github/exchange', {ticket}, 'Could not complete GitHub sign-in. Try again.');
}
