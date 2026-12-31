import {type SubmitEvent, useEffect, useState} from 'react';
import {Alert, Button, Container, Group, Loader, Paper, Stack, Text, TextInput, Title} from '@mantine/core';
import {Link, useLocation, useNavigate} from 'react-router';
import {type AccountProfile, getAccount, startGitHubLink, unlinkGitHub, updateAccount} from './api/account.ts';
import {accountNameRequirements, validateAccountName} from './components/auth/validateCredentials.ts';
import {useAuth} from './providers/AuthContext.ts';

type PendingAction = 'email' | 'name' | 'link' | 'unlink';
type GitHubFeedback = {message: string; error?: boolean};

const linkErrors: Readonly<Record<string, string>> = {
    github_cancelled: 'GitHub linking was cancelled.',
    github_identity_conflict: 'This GitHub identity is already linked to an account.',
    github_link_expired: 'This GitHub link request expired. Start linking again.',
    github_unavailable: 'GitHub linking is unavailable.',
    github_failed: 'Could not link GitHub. Try again.',
};

function linkFeedback(hash: string): GitHubFeedback | null {
    const result = new URLSearchParams(hash.slice(1));
    const error = result.get('error');
    if (error) {
        return {message: Object.hasOwn(linkErrors, error) ? linkErrors[error] : linkErrors.github_failed, error: true};
    }
    return result.get('github') === 'linked' ? {message: 'GitHub linked.'} : null;
}

function validateEmail(email: string, form: HTMLFormElement): string | undefined {
    if (!email) return 'Email is required';
    if (email.length > 254) return 'Email cannot exceed 254 characters';
    if (!form.checkValidity()) return 'Email must be a valid email address';
}

export default function AccountSettingsPage() {
    const {request, updateSessionEmail} = useAuth();
    const {hash, pathname, search, state} = useLocation();
    const navigate = useNavigate();
    const [profile, setProfile] = useState<AccountProfile | null>(null);
    const [loadError, setLoadError] = useState('');
    const [loadAttempt, setLoadAttempt] = useState(0);
    const [draft, setDraft] = useState('');
    const [nameDraft, setNameDraft] = useState('');
    const [nameError, setNameError] = useState('');
    const [nameSaved, setNameSaved] = useState(false);
    const [emailError, setEmailError] = useState('');
    const [emailSaved, setEmailSaved] = useState(false);
    const [pending, setPending] = useState<PendingAction | null>(null);
    const [githubFeedback, setGithubFeedback] = useState<GitHubFeedback | null>(() => linkFeedback(hash));
    const boardPath = typeof state?.boardPath === 'string' && /^\/boards\/\d+$/.test(state.boardPath)
        ? state.boardPath : '/boards';

    useEffect(() => {
        const controller = new AbortController();
        getAccount(request, controller.signal).then(result => {
            if (controller.signal.aborted) return;
            setProfile(result);
            setDraft(result.email);
            setNameDraft(result.name);
        }).catch(error => {
            if (!controller.signal.aborted) {
                setLoadError(error instanceof Error ? error.message : 'Could not load account settings.');
            }
        });
        return () => controller.abort();
    }, [request, loadAttempt]);

    useEffect(() => {
        if (linkFeedback(hash)) {
            void navigate(pathname + search, {replace: true, state});
        }
    }, [hash, navigate, pathname, search, state]);

    async function saveEmail(event: SubmitEvent<HTMLFormElement>) {
        event.preventDefault();
        if (pending || !profile) return;

        const email = draft.trim().toLowerCase();
        setEmailSaved(false);
        const validationError = validateEmail(email, event.currentTarget);
        if (validationError) {
            setEmailError(validationError);
            return;
        }
        if (email === profile.email) return;

        setEmailError('');
        setPending('email');
        try {
            const updated = await updateAccount(request, {email});
            setProfile(updated);
            setDraft(updated.email);
            updateSessionEmail(updated.email);
            setEmailSaved(true);
        } catch (error) {
            setEmailError(error instanceof Error ? error.message : 'Could not save your email.');
        } finally {
            setPending(null);
        }
    }

    async function saveName(event: SubmitEvent<HTMLFormElement>) {
        event.preventDefault();
        if (pending || !profile || nameDraft === profile.name) return;

        const validationError = validateAccountName(nameDraft);
        setNameSaved(false);
        setNameError(validationError ?? '');
        if (validationError) return;

        setPending('name');
        try {
            const updated = await updateAccount(request, {name: nameDraft});
            setProfile(updated);
            setNameDraft(updated.name);
            setNameSaved(true);
        } catch (error) {
            setNameError(error instanceof Error ? error.message : 'Could not save your handle.');
        } finally {
            setPending(null);
        }
    }

    async function manageGitHub(action: 'link' | 'unlink') {
        if (pending || !profile) return;

        setGithubFeedback(null);
        setPending(action);
        try {
            if (action === 'link') {
                window.location.assign(await startGitHubLink(request));
                return;
            }
            await unlinkGitHub(request);
            setProfile({...profile, githubConnected: false, githubLogin: null});
            setGithubFeedback({message: 'GitHub unlinked.'});
        } catch (error) {
            setGithubFeedback({
                message: error instanceof Error ? error.message : 'Could not update your GitHub connection.',
                error: true,
            });
            setPending(null);
            return;
        }
        setPending(null);
    }

    function renderContent() {
        if (loadError) {
            return (
                <Alert color="red" role="alert">
                    <Stack align="flex-start">
                        <Text>{loadError}</Text>
                        <Button variant="light" onClick={() => {
                            setLoadError('');
                            setLoadAttempt(attempt => attempt + 1);
                        }}>Retry</Button>
                    </Stack>
                </Alert>
            );
        }
        if (!profile) {
            return <Loader aria-label="Loading account settings" />;
        }

        return (
            <>
                <Paper withBorder p={{base: 'md', sm: 'lg'}}>
                    <form aria-label="Email settings" onSubmit={saveEmail} noValidate>
                        <Stack>
                            <Title order={2} size="h3">Email</Title>
                            <TextInput
                                label="Email address"
                                type="email"
                                name="email"
                                autoComplete="email"
                                required
                                value={draft}
                                error={emailError || undefined}
                                disabled={pending !== null}
                                onChange={event => {
                                    setDraft(event.currentTarget.value);
                                    setEmailError('');
                                    setEmailSaved(false);
                                }}
                            />
                            <Group justify="space-between">
                                <Button type="submit" loading={pending === 'email'}
                                        disabled={pending !== null || draft.trim().toLowerCase() === profile.email}>
                                    Save changes
                                </Button>
                                {emailSaved && <Text role="status" size="sm">Email saved.</Text>}
                            </Group>
                        </Stack>
                    </form>
                </Paper>
                <Paper withBorder p={{base: 'md', sm: 'lg'}}>
                    <form aria-label="Account handle settings" onSubmit={saveName} noValidate>
                        <Stack>
                            <Title order={2} size="h3">Account handle</Title>
                            <TextInput
                                label="Handle"
                                name="name"
                                autoComplete="username"
                                autoCapitalize="none"
                                spellCheck={false}
                                description={accountNameRequirements}
                                required
                                value={nameDraft}
                                error={nameError || undefined}
                                disabled={pending !== null}
                                onChange={event => {
                                    setNameDraft(event.currentTarget.value);
                                    setNameError('');
                                    setNameSaved(false);
                                }}
                            />
                            <Group justify="space-between">
                                <Button type="submit" loading={pending === 'name'}
                                        disabled={pending !== null || nameDraft === profile.name}>
                                    Save handle
                                </Button>
                                {nameSaved && <Text role="status" size="sm">Handle saved.</Text>}
                            </Group>
                        </Stack>
                    </form>
                </Paper>
                <GitHubConnection
                    githubConnected={profile.githubConnected}
                    githubLogin={profile.githubLogin}
                    feedback={githubFeedback}
                    pending={pending}
                    onAction={manageGitHub}
                />
            </>
        );
    }

    return (
        <Container size="sm" py={{base: 'md', sm: 'xl'}}>
            <Stack gap="lg">
                <Group justify="space-between">
                    <Title order={1}>Account Settings</Title>
                    <Button component={Link} to={boardPath} variant="subtle">Back to board</Button>
                </Group>
                {renderContent()}
            </Stack>
        </Container>
    );
}

type GitHubConnectionProps = Readonly<{
    githubConnected: boolean;
    githubLogin: string | null;
    feedback: GitHubFeedback | null;
    pending: PendingAction | null;
    onAction: (action: 'link' | 'unlink') => Promise<void>;
}>;

function GitHubConnection({githubConnected, githubLogin, feedback, pending, onAction}: GitHubConnectionProps) {
    const connectedLabel = githubLogin ? `Connected as @${githubLogin}` : 'Connected';

    return (
        <Paper withBorder p={{base: 'md', sm: 'lg'}}>
            <Stack align="flex-start">
                <Title order={2} size="h3">GitHub connection</Title>
                <Text>{githubConnected ? connectedLabel : 'Not connected'}</Text>
                {feedback && (
                    <Alert color={feedback.error ? 'red' : 'green'} role={feedback.error ? 'alert' : 'status'}>
                        {feedback.message}
                    </Alert>
                )}
                {githubConnected ? (
                    <Button color="red" variant="light" loading={pending === 'unlink'}
                            disabled={pending !== null} onClick={() => void onAction('unlink')}>
                        Unlink GitHub
                    </Button>
                ) : (
                    <Button loading={pending === 'link'} disabled={pending !== null}
                            onClick={() => void onAction('link')}>
                        Link GitHub
                    </Button>
                )}
            </Stack>
        </Paper>
    );
}
