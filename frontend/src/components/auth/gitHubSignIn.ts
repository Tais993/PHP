const storageKey = 'php.githubSignIn';
const attemptLifetime = 5 * 60 * 1000;

export function safeReturnPath(value: unknown): string {
    if (typeof value !== 'string' || !/^\/(?![\\/])/.test(value) || /[\t\n\r]/.test(value)) {
        return '/';
    }

    return value;
}

export function rememberGitHubSignIn(returnTo: string, registering: boolean) {
    sessionStorage.setItem(storageKey, JSON.stringify({
        returnTo,
        registering,
        expiresAt: Date.now() + attemptLifetime,
    }));
}

export function takeGitHubSignIn() {
    try {
        const stored = sessionStorage.getItem(storageKey);
        sessionStorage.removeItem(storageKey);
        if (!stored) return null;

        const attempt: unknown = JSON.parse(stored);
        if (typeof attempt !== 'object' || attempt === null || !('expiresAt' in attempt)
            || typeof attempt.expiresAt !== 'number' || !Number.isFinite(attempt.expiresAt)
            || attempt.expiresAt <= Date.now()) {
            return null;
        }

        return {
            returnTo: safeReturnPath('returnTo' in attempt ? attempt.returnTo : undefined),
            registering: 'registering' in attempt && attempt.registering === true,
        };
    } catch {
        return null;
    }
}
