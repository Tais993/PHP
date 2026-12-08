import type {AuthCredentials} from '../../api/auth.ts';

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
