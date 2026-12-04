const dueDateFormatter = new Intl.DateTimeFormat('en-GB', {
    dateStyle: 'medium',
    timeZone: 'UTC',
});

export function formatDueDate(dueDate: string | null) {
    if (!dueDate) return 'Not set';

    // Parse and format in UTC to preserve the API's calendar date.
    const date = new Date(`${dueDate}Z`);
    return Number.isNaN(date.getTime()) ? dueDate : dueDateFormatter.format(date);
}
