import assert from 'node:assert/strict';
import {test} from 'node:test';
import {ApiResponseError, authenticatedRequest, request} from '../src/api/request.ts';

const options = {fallbackMessage: 'Request failed.', parseProblemDetail: true};

test('sends the bearer token while preserving caller headers and public requests', async t => {
    const fetch = t.mock.method(globalThis, 'fetch', async (_url: string, _init: RequestInit) => new Response(null, {status: 204}));
    const headers = new Headers({'Content-Type': 'application/json'});
    const send = authenticatedRequest('test-token', Infinity, new AbortController().signal, assert.fail);

    await send('/tasks', {method: 'POST', headers, body: '{}'}, options);
    await request('/auth/login', {method: 'POST', headers}, options);

    const [, protectedInit] = fetch.mock.calls[0].arguments;
    const [, publicInit] = fetch.mock.calls[1].arguments;
    assert.equal(new Headers(protectedInit.headers).get('Authorization'), 'Bearer test-token');
    assert.equal(new Headers(protectedInit.headers).get('Content-Type'), 'application/json');
    assert.equal(protectedInit.body, '{}');
    assert.ok(!new Headers(publicInit.headers).has('Authorization'));
});

test('ends a session on 401 while preserving the API problem detail', async t => {
    t.mock.method(globalThis, 'fetch', async () => Response.json({detail: 'Token expired.'}, {status: 401}));
    const expire = t.mock.fn();
    const send = authenticatedRequest('test-token', Infinity, new AbortController().signal, expire);

    await assert.rejects(send('/boards', {}, options), {name: 'ApiResponseError', status: 401, message: 'Token expired.'});
    assert.equal(expire.mock.callCount(), 1);
});

test('preserves the not-found message without ending the session', async t => {
    t.mock.method(globalThis, 'fetch', async () => Response.json({detail: 'Missing resource.'}, {status: 404}));
    const send = authenticatedRequest('test-token', Infinity, new AbortController().signal, assert.fail);

    await assert.rejects(send('/boards/123', {}, {...options, notFoundMessage: 'Board not found.'}),
        {name: 'ApiResponseError', status: 404, message: 'Board not found.'});
});

test('does not send requests with an expired or ended session', async t => {
    const fetch = t.mock.method(globalThis, 'fetch');
    const expire = t.mock.fn();
    const session = new AbortController();
    const expired = authenticatedRequest('test-token', 0, session.signal, expire);
    const ended = authenticatedRequest('test-token', Infinity, session.signal, assert.fail);

    await assert.rejects(expired('/boards', {}, options), (error: unknown) =>
        error instanceof ApiResponseError && error.status === 401);
    assert.equal(expire.mock.callCount(), 1);

    session.abort();
    await assert.rejects(ended('/boards', {}, options), {name: 'AbortError'});
    assert.equal(fetch.mock.callCount(), 0);
});
