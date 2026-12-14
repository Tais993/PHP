import assert from 'node:assert/strict';
import {test} from 'node:test';
import {safeReturnPath} from '../src/components/auth/gitHubSignIn.ts';

test('preserves the path, query and fragment of a board destination', () => {
    const path = '/boards/7/settings?source=github#settings';
    assert.equal(safeReturnPath(path), path);
});

test('falls back to the home page for destinations outside the app', () => {
    for (const path of ['https://example.com', '//example.com', '/\\example.com', '/\t/example.com', null]) {
        assert.equal(safeReturnPath(path), '/');
    }
});
