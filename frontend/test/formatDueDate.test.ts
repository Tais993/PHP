import assert from 'node:assert/strict';
import {test} from 'node:test';
import {formatDueDate} from '../src/components/formatDueDate.ts';

test('formats a task due date with a month name and no time', () => {
    assert.equal(formatDueDate('2026-12-01T14:30:45'), '1 Dec 2026');
});

test('preserves the calendar date for a due date close to midnight', () => {
    assert.equal(formatDueDate('2026-03-29T23:59:59.123456'), '29 Mar 2026');
});

test('displays an unset due date as Not set', () => {
    assert.equal(formatDueDate(null), 'Not set');
});
