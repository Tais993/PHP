import {useEffect, useRef, useState} from 'react';
import type {SubmitEvent} from 'react';
import {Alert, Anchor, Button, Container, Paper, PasswordInput, Stack, TextInput, Title} from '@mantine/core';
import {Link, useLocation, useNavigate} from 'react-router';
import {gitHubAuthorizationUrl, login, register} from '../../api/auth.ts';
import type {AuthCredentials} from '../../api/auth.ts';
import {ApiResponseError} from '../../api/request.ts';
import {useAuth} from '../../providers/AuthContext.ts';
import {rememberGitHubSignIn, safeReturnPath} from './gitHubSignIn.ts';
import {accountNameRequirements, validateAccountName, validateCredentials} from './validateCredentials.ts';

function readFormText(form: FormData, field: string): string {
    const value = form.get(field);
    return typeof value === 'string' ? value : '';
}

export default function AuthForm({registering}: {registering: boolean}) {
    const title = registering ? 'Create account' : 'Sign in';
    const {session: currentSession, setSession} = useAuth();
    const navigate = useNavigate();
    const {state} = useLocation();
    const returnTo = safeReturnPath(state?.returnTo);
    const [errors, setErrors] = useState<ReturnType<typeof validateCredentials>>({});
    const [nameError, setNameError] = useState<string>();
    const [requestError, setRequestError] = useState<string | null>(
        typeof state?.gitHubError === 'string' ? state.gitHubError : null,
    );
    const [submitting, setSubmitting] = useState(false);
    const [redirecting, setRedirecting] = useState(false);
    const pending = useRef<AbortController | null>(null);

    useEffect(() => {
        function restoreForm(event: PageTransitionEvent) {
            if (event.persisted) setRedirecting(false);
        }

        window.addEventListener('pageshow', restoreForm);
        return () => {
            pending.current?.abort();
            window.removeEventListener('pageshow', restoreForm);
        };
    }, []);

    function signInWithGitHub() {
        try {
            rememberGitHubSignIn(returnTo, registering);
            setRedirecting(true);
            window.location.assign(gitHubAuthorizationUrl());
        } catch {
            setRedirecting(false);
            setRequestError('Enable browser storage to sign in with GitHub, or use email and password.');
        }
    }

    function showSubmitError(error: unknown) {
        if (registering && error instanceof ApiResponseError && error.field === 'name') {
            setNameError(error.message);
            return;
        }
        setRequestError(error instanceof ApiResponseError ? error.message : 'Could not reach the server. Try again.');
    }

    async function submit(event: SubmitEvent<HTMLFormElement>) {
        event.preventDefault();
        if (pending.current || redirecting) {
            return;
        }

        const form = new FormData(event.currentTarget);
        const credentials: AuthCredentials = {
            email: readFormText(form, 'email').trim(),
            password: readFormText(form, 'password'),
        };
        const name = readFormText(form, 'name');
        const handleError = registering ? validateAccountName(name) : undefined;
        setNameError(handleError);
        const validation = validateCredentials(credentials, registering);
        setErrors(validation);
        setRequestError(null);
        if (handleError || validation.email || validation.password) {
            return;
        }

        const controller = new AbortController();
        pending.current = controller;
        setSubmitting(true);
        try {
            const session = registering
                ? await register({...credentials, name}, controller.signal)
                : await login(credentials, controller.signal);
            if (!controller.signal.aborted) {
                setSession(session);
                void navigate(returnTo, {replace: true});
            }
        } catch (error) {
            if (!controller.signal.aborted) {
                showSubmitError(error);
            }
        } finally {
            pending.current = null;
            if (!controller.signal.aborted) {
                setSubmitting(false);
            }
        }
    }

    return (
        <Container component="main" size={420} py="xl">
            <Paper withBorder p="xl" radius="md">
                <form onSubmit={submit}>
                    <Stack>
                        <Title order={1} size="h2">{title}</Title>
                        {requestError && <Alert color="red" role="alert" data-cy="auth-request-error">{requestError}</Alert>}
                        <TextInput
                            label="Email"
                            name="email"
                            type="email"
                            autoComplete="email"
                            withAsterisk
                            error={errors.email}
                            errorProps={{'data-cy': 'auth-email-error'}}
                            data-cy="auth-email"
                        />
                        {registering && (
                            <TextInput
                                label="Account handle"
                                name="name"
                                autoComplete="username"
                                autoCapitalize="none"
                                spellCheck={false}
                                description={accountNameRequirements}
                                withAsterisk
                                error={nameError}
                                onChange={() => setNameError(undefined)}
                                errorProps={{'data-cy': 'auth-name-error'}}
                                data-cy="auth-name"
                            />
                        )}
                        <PasswordInput
                            label="Password"
                            name="password"
                            autoComplete={registering ? 'new-password' : 'current-password'}
                            withAsterisk
                            error={errors.password}
                            errorProps={{'data-cy': 'auth-password-error'}}
                            data-cy="auth-password"
                        />
                        <Button type="submit" loading={submitting} disabled={redirecting} data-cy="auth-submit">{title}</Button>
                        <Button
                            type="button"
                            variant="default"
                            onClick={signInWithGitHub}
                            loading={redirecting}
                            disabled={submitting}
                            data-cy="github-sign-in"
                        >
                            Continue with GitHub
                        </Button>
                        <Anchor component={Link} to={registering ? '/login' : '/register'} state={{returnTo}} data-cy="auth-switch-mode">
                            {registering ? 'Sign in' : 'Create account'}
                        </Anchor>
                        {currentSession && (
                            <Anchor component={Link} to={returnTo} data-cy="auth-back-to-board">Back to board</Anchor>
                        )}
                    </Stack>
                </form>
            </Paper>
        </Container>
    );
}
