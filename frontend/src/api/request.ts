import {apiUrl} from '../config.ts';

export type RequestOptions = {
    fallbackMessage: string;
    parseProblemDetail?: boolean;
    notFoundMessage?: string;
};

export class ApiResponseError extends Error {
    readonly status: number;
    readonly field?: string;

    constructor(message: string, status: number, field?: string) {
        super(message);
        this.name = 'ApiResponseError';
        this.status = status;
        this.field = field;
    }
}

export async function request(
    path: string,
    init: RequestInit,
    options: RequestOptions,
): Promise<Response> {
    const response = await fetch(apiUrl(path), init);

    if (response.ok) {
        return response;
    }

    let message = response.status === 404 && options.notFoundMessage
        ? options.notFoundMessage
        : options.fallbackMessage;

    let field: string | undefined;
    if (options.parseProblemDetail && !(response.status === 404 && options.notFoundMessage)) {
        const problem: unknown = await response.json().catch(() => null);
        if (typeof problem === 'object' && problem !== null) {
            if ('detail' in problem && typeof problem.detail === 'string' && problem.detail) {
                message = problem.detail;
            }
            if ('field' in problem && typeof problem.field === 'string') {
                field = problem.field;
            }
        }
    }

    throw new ApiResponseError(message, response.status, field);
}

export function authenticatedRequest(
    accessToken: string,
    expiresAt: number,
    sessionSignal: AbortSignal,
    expireSession: () => void,
): typeof request {
    return async (path, init, options) => {
        sessionSignal.throwIfAborted();
        if (Date.now() >= expiresAt) {
            expireSession();
            throw new ApiResponseError('Your session has expired. Sign in again.', 401);
        }

        const headers = new Headers(init.headers);
        headers.set('Authorization', `Bearer ${accessToken}`);
        const signal = init.signal ? AbortSignal.any([init.signal, sessionSignal]) : sessionSignal;

        try {
            return await request(path, {...init, headers, signal}, options);
        } catch (error) {
            if (error instanceof ApiResponseError && error.status === 401) {
                expireSession();
            }
            throw error;
        }
    };
}
