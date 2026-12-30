import assert from 'node:assert/strict';
import {test} from 'node:test';
import {validateAccountName, validateCredentials} from '../src/components/auth/validateCredentials.ts';

test('requires email and password', () => {
    assert.deepEqual(validateCredentials({email: ' ', password: ' '}, false), {
        email: 'Email is required',
        password: 'Password is required',
    });
});

test('applies the minimum password length only to registration', () => {
    const credentials = {email: 'ada@example.com', password: 'short'};
    assert.deepEqual(validateCredentials(credentials, true), {
        password: 'Password must be at least 8 characters',
    });
    assert.deepEqual(validateCredentials(credentials, false), {});
});

test('limits email and password length', () => {
    assert.deepEqual(validateCredentials({email: 'x'.repeat(255), password: 'x'.repeat(1025)}, true), {
        email: 'Email cannot exceed 254 characters',
        password: 'Password cannot exceed 1024 characters',
    });
});

test('validates trimmed email length without trimming the password', () => {
    const email = ` ${'a'.repeat(242)}@example.com `;
    assert.deepEqual(validateCredentials({email, password: '  secret  '}, true), {});
});

test('validates account handles without trimming or changing case', () => {
    for (const name of ['ada', 'Ada', 'ADA', 'a-0', 'a'.repeat(32)]) {
        assert.equal(validateAccountName(name), undefined);
    }
    for (const name of ['', 'ab', ' ada ', 'ad_a', 'áda', 'ada\n', 'a'.repeat(33)]) {
        assert.ok(validateAccountName(name), JSON.stringify(name));
    }
});
