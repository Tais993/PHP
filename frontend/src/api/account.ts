import {apiUrl} from '../config.ts';
import type {request} from './request.ts';

export type AccountProfile = {
    email: string;
    githubConnected: boolean;
    githubLogin: string | null;
};

export async function getAccount(send: typeof request, signal: AbortSignal): Promise<AccountProfile> {
    const response = await send('account', {signal}, {fallbackMessage: 'Could not load account settings.'});
    return response.json();
}

export async function updateAccountEmail(send: typeof request, email: string): Promise<AccountProfile> {
    const response = await send('account', {
        method: 'PATCH',
        headers: {'Content-Type': 'application/json'},
        body: JSON.stringify({email}),
    }, {fallbackMessage: 'Could not save your email.', parseProblemDetail: true});
    return response.json();
}

export async function startGitHubLink(send: typeof request): Promise<URL> {
    const response = await send('account/github/link', {method: 'POST', credentials: 'include'}, {
        fallbackMessage: 'Could not start GitHub linking.',
        parseProblemDetail: true,
    });
    const {authorizationUrl}: {authorizationUrl: string} = await response.json();
    const api = new URL(apiUrl('account'), window.location.origin);
    const destination = new URL(authorizationUrl, api);
    if (destination.origin !== api.origin) {
        throw new Error('Could not start GitHub linking.');
    }
    return destination;
}

export async function unlinkGitHub(send: typeof request): Promise<void> {
    await send('account/github', {method: 'DELETE'}, {
        fallbackMessage: 'Could not unlink GitHub.',
        parseProblemDetail: true,
    });
}
