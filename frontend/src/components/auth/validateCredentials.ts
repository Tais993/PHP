import type {AuthCredentials} from '../../api/auth.ts';

export const accountNameRequirements = '3–32 ASCII letters, digits, or hyphens';

export function validateCredentials({email, password}: AuthCredentials, registering: boolean) {
    const errors: Partial<Record<keyof AuthCredentials, string>> = {};

    if (!email.trim()) {
        errors.email = 'Email is required';
    } else if (email.trim().length > 254) {
        errors.email = 'Email cannot exceed 254 characters';
    }

    if (!password.trim()) {
        errors.password = 'Password is required';
    } else if (password.length > 1024) {
        errors.password = 'Password cannot exceed 1024 characters';
    } else if (registering && password.length < 8) {
        errors.password = 'Password must be at least 8 characters';
    }

    return errors;
}

export function validateAccountName(name: string): string | undefined {
    if (!name) return 'Handle is required';
    if (name.length < 3 || name.length > 32 || /[^A-Za-z0-9-]/.test(name)) {
        return `Handle must be ${accountNameRequirements}`;
    }
}
