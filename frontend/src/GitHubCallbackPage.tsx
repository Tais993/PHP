import {useEffect, useRef} from 'react';
import {Container, Loader, Stack, Text} from '@mantine/core';
import {useNavigate} from 'react-router';
import {exchangeGitHubTicket} from './api/auth.ts';
import type {AuthSession} from './api/auth.ts';
import {ApiResponseError} from './api/request.ts';
import {takeGitHubSignIn} from './components/auth/gitHubSignIn.ts';
import {useAuth} from './providers/AuthContext.ts';

const errorMessages = new Map([
    ['github_cancelled', 'GitHub sign-in was cancelled. Try again or use email and password.'],
    ['github_unavailable', 'GitHub sign-in is unavailable. Use email and password or try again later.'],
    ['github_email_required', 'Verify your primary email address on GitHub, then try again.'],
    ['github_email_conflict', 'An account already uses this email. Sign in with the method you used to create it.'],
]);

type CallbackResult = {
    returnTo: string;
    registering: boolean;
} & ({session: AuthSession} | {gitHubError: string});

async function completeSignIn(): Promise<CallbackResult> {
    const fragment = new URLSearchParams(window.location.hash.slice(1));
    window.history.replaceState(window.history.state, '', window.location.pathname);
    const attempt = takeGitHubSignIn();
    if (!attempt) {
        return {returnTo: '/', registering: false, gitHubError: 'Start GitHub sign-in again from this tab.'};
    }

    const ticket = fragment.get('ticket');
    const error = fragment.get('error');
    if (error || !ticket || !/^[A-Za-z0-9_-]{43}$/.test(ticket)) {
        return {...attempt, gitHubError: errorMessages.get(error ?? '') ?? 'Could not complete GitHub sign-in. Try again.'};
    }

    try {
        return {...attempt, session: await exchangeGitHubTicket(ticket)};
    } catch (error_) {
        return {
            ...attempt,
            gitHubError: error_ instanceof ApiResponseError
                ? error_.message
                : 'Could not reach the server. Start GitHub sign-in again.',
        };
    }
}

export default function GitHubCallbackPage() {
    const {setSession} = useAuth();
    const navigate = useNavigate();
    const completion = useRef<Promise<CallbackResult> | null>(null);

    useEffect(() => {
        let mounted = true;
        // Share the exchange across effect setups because the ticket is single-use.
        completion.current ??= completeSignIn();
        void completion.current.then(result => {
            if (!mounted) return;

            if ('session' in result) {
                setSession(result.session);
                void navigate(result.returnTo, {replace: true});
            } else {
                void navigate(result.registering ? '/register' : '/login', {
                    replace: true,
                    state: {returnTo: result.returnTo, gitHubError: result.gitHubError},
                });
            }
        });
        return () => { mounted = false; };
    }, [navigate, setSession]);

    return (
        <Container component="main" size={420} py="xl">
            <Stack align="center" role="status">
                <Loader size="sm"/>
                <Text>Completing GitHub sign-in…</Text>
            </Stack>
        </Container>
    );
}
