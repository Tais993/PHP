import {createBoard, createTask, deleteBoardWithTasks} from '../support/board-fixtures.js';

const titleInput = 'input[name="title"]';
const descriptionInput = 'textarea[name="description"]';
const statusList = 'ol[aria-label="Status order"]';
const statusName = 'input[name="statusName"]';
const dialog = '[role="dialog"]';
const defaults = ['Backlog', 'To Do', 'In Progress', 'Done'];

function expectStatusOrder(names) {
    cy.get(statusList).find('li').should(rows => {
        expect([...rows].map(row => row.querySelector('p').textContent)).to.deep.equal(names);
    });
}

describe('Board settings', () => {
    let board;

    beforeEach(() => {
        board = undefined;
        return createBoard().then(createdBoard => {
            board = createdBoard;
        });
    });

    afterEach(() => {
        if (board) return deleteBoardWithTasks(board.id);
    });

    function saveButton() {
        return cy.contains('button', 'Save changes');
    }

    function visitSettings() {
        cy.visit(`/boards/${board.id}/settings`);
    }

    it('edits board details, updates navigation, and keeps the changes after reload', () => {
        const updatedTitle = 'Renamed board';
        const description = 'Planning notes for this board.';
        cy.intercept('PATCH', `**/boards/${board.id}`).as('saveBoard');
        cy.visit(`/boards/${board.id}`);
        cy.contains('a', 'Board settings').click();
        cy.location('pathname').should('eq', `/boards/${board.id}/settings`);
        cy.get(titleInput).should('have.value', board.title);
        cy.get(descriptionInput).should('have.value', '');
        saveButton().should('be.disabled');

        cy.get(titleInput).clear().type(updatedTitle);
        cy.get(descriptionInput).type(description);
        saveButton().click();
        cy.wait('@saveBoard').then(({request, response}) => {
            expect(request.body).to.deep.equal({title: updatedTitle, description});
            expect(response.statusCode).to.equal(200);
        });
        cy.contains('[role="status"]', 'Board settings saved.').should('be.visible');

        cy.contains('a', 'Back to board').click();
        cy.contains('[data-cy="board-link"]', updatedTitle).should('be.visible');
        cy.contains('a', 'Board settings').click();
        cy.reload();
        cy.get(titleInput).should('have.value', updatedTitle);
        cy.get(descriptionInput).should('have.value', description).clear();
        saveButton().click();
        cy.wait('@saveBoard').its('request.body').should('deep.equal', {description: ''});
        cy.contains('[role="status"]', 'Board settings saved.').should('be.visible');
        cy.reload();
        cy.get(descriptionInput).should('have.value', '');
    });

    it('shows a failed save and keeps the draft available for retry', () => {
        cy.intercept({method: 'PATCH', url: `**/boards/${board.id}`, times: 1}, {
            statusCode: 400,
            body: {detail: 'The board title was rejected.'},
        }).as('rejectedSave');
        cy.visit(`/boards/${board.id}/settings`);

        cy.get(titleInput).clear().type(' ');
        cy.contains('Enter a board title').should('be.visible');
        saveButton().should('be.disabled');

        cy.get(titleInput).clear().type('Changed title');
        saveButton().click();
        cy.wait('@rejectedSave');
        cy.contains('[role="alert"]', 'The board title was rejected.').should('be.visible');
        cy.get(titleInput).should('have.value', 'Changed title');
        saveButton().should('be.enabled').click();
        cy.contains('[role="status"]', 'Board settings saved.').should('be.visible');
    });

    it('adds, renames, reorders, and deletes a board status', () => {
        let statusId;

        cy.intercept('POST', '**/board-status').as('createStatus');
        cy.intercept('PUT', '**/status-order').as('reorderStatuses');
        cy.intercept('DELETE', '**/board-status/*').as('deleteStatus');
        visitSettings();
        expectStatusOrder(defaults);

        cy.contains('button', /^Add status$/).click();
        cy.get(statusName).type('Backlog');
        cy.contains('A status with this name already exists.').should('be.visible');
        cy.get(dialog).contains('button', /^Add status$/).should('be.disabled');
        cy.get(statusName).clear().type('Review');
        cy.get(dialog).contains('button', /^Add status$/).click();
        cy.wait('@createStatus').then(({response}) => {
            expect(response.statusCode).to.equal(201);
            statusId = response.body.id;
            return createTask(board.id, 'Review the draft', {statusId});
        });
        expectStatusOrder([...defaults, 'Review']);

        cy.get('button[aria-label="Rename Review"]').click();
        cy.get(statusName).should('have.value', 'Review').clear().type('Ready for review');
        cy.get(dialog).contains('button', /^Rename status$/).click();
        expectStatusOrder([...defaults, 'Ready for review']);

        cy.get('button[aria-label="Move Ready for review up"]').click();
        cy.wait('@reorderStatuses').then(({request, response}) => {
            expect(response.statusCode).to.equal(200);
            expect(request.body.statusIds).to.have.length(5);
            expect(request.body.statusIds[3]).to.equal(statusId);
        });
        cy.reload();
        expectStatusOrder(['Backlog', 'To Do', 'In Progress', 'Ready for review', 'Done']);

        cy.get('button[aria-label="Delete Ready for review"]').click();
        cy.get(dialog).should('contain.text', 'Tasks with this status will become unassigned.');
        cy.get(dialog).contains('button', /^Cancel$/).click();
        expectStatusOrder(['Backlog', 'To Do', 'In Progress', 'Ready for review', 'Done']);

        cy.get('button[aria-label="Delete Ready for review"]').click();
        cy.get(dialog).contains('button', /^Delete status$/).click();
        cy.wait('@deleteStatus').its('response.statusCode').should('eq', 204);
        expectStatusOrder(defaults);
        cy.contains('a', 'Back to board').click();
        cy.get('section[aria-label="Unassigned"]').contains('[data-cy="task-card"]', 'Review the draft')
            .should('be.visible');
    });

    it('retries a failed status load and adds the first status to an empty board', () => {
        const apiBaseUrl = Cypress.expose('apiBaseUrl');
        let failStatusLoad = true;
        cy.request(`${apiBaseUrl}/boards/${board.id}/status`).its('body').each(({id}) => {
            cy.request('DELETE', `${apiBaseUrl}/board-status/${id}`).its('status').should('eq', 204);
        });
        cy.intercept('GET', `**/boards/${board.id}/status`, request => {
            if (failStatusLoad) request.reply({delay: 800, statusCode: 503});
        });
        cy.intercept('POST', '**/board-status').as('addFirstStatus');
        visitSettings();
        cy.contains('[role="status"]', 'Loading statuses...').should('be.visible');
        cy.contains('button', /^Add status$/).should('be.disabled');
        cy.contains('[role="alert"]', 'Could not load statuses.').should('be.visible');
        cy.contains('button', /^Retry$/).then(() => {
            failStatusLoad = false;
        }).click();
        cy.contains('No statuses yet.').should('be.visible');
        cy.contains('button', /^Add status$/).click();
        cy.get(dialog).contains('button', /^Add status$/).should('be.disabled');
        cy.get(statusName).type('  First status  ');
        cy.get(dialog).contains('button', /^Add status$/).click();
        cy.wait('@addFirstStatus').its('request.body').should('deep.equal', {
            boardId: board.id,
            name: 'First status',
            position: 0,
        });
        expectStatusOrder(['First status']);
        cy.get('[aria-label="Move First status up"]').should('be.disabled');
        cy.get('[aria-label="Move First status down"]').should('be.disabled');
    });

    it('keeps a rename draft when the API rejects the name and saves it on retry', () => {
        cy.intercept({method: 'PATCH', url: '**/board-status/*', times: 1}, {
            statusCode: 400,
            body: {field: 'name', detail: 'Board status name was rejected.'},
        }).as('rejectedRename');
        visitSettings();
        cy.get('[aria-label="Rename Backlog"]').click();
        cy.get(dialog).contains('button', /^Rename status$/).should('be.disabled');
        cy.get(statusName).clear().type('  Intake  ');
        cy.get(dialog).contains('button', /^Rename status$/).click();
        cy.wait('@rejectedRename').its('request.body').should('deep.equal', {title: 'Intake'});
        cy.get(dialog).contains('[role="alert"]', 'Board status name was rejected.').should('be.visible');
        cy.get(statusName).should('have.value', '  Intake  ');
        expectStatusOrder(defaults);
        cy.get(dialog).contains('button', /^Rename status$/).click();
        expectStatusOrder(['Intake', ...defaults.slice(1)]);
    });

    it('reloads the list when a status is deleted while its rename dialog is open', () => {
        const apiBaseUrl = Cypress.expose('apiBaseUrl');
        cy.intercept('PATCH', '**/board-status/*').as('renameDeletedStatus');
        visitSettings();
        cy.get('[aria-label="Rename Backlog"]').click();
        cy.request(`${apiBaseUrl}/boards/${board.id}/status`).its('body').then(statuses => {
            const backlog = statuses.find(({name}) => name === 'Backlog');
            return cy.request('DELETE', `${apiBaseUrl}/board-status/${backlog.id}`);
        });
        cy.get(statusName).clear().type('Intake');
        cy.get(dialog).contains('button', /^Rename status$/).click();
        cy.wait('@renameDeletedStatus').its('response.statusCode').should('eq', 404);
        cy.get(dialog).find('[role="alert"]').should('be.visible');
        expectStatusOrder(defaults.slice(1));
        cy.get(dialog).contains('button', /^Cancel$/).click();
        cy.get('[aria-label="Rename Backlog"]').should('not.exist');
    });

    it('refreshes a stale status order and includes newly added statuses on retry', () => {
        cy.intercept('PUT', '**/status-order').as('saveOrder');
        visitSettings();
        expectStatusOrder(defaults);
        cy.request('POST', `${Cypress.expose('apiBaseUrl')}/board-status`, {
            boardId: board.id,
            name: 'New status',
            position: 1,
        }).its('status').should('eq', 201);
        cy.get('[aria-label="Move Backlog down"]').click();
        cy.wait('@saveOrder').its('response.statusCode').should('eq', 400);
        cy.contains('[role="alert"]', 'statusIds must contain every status on the board exactly once')
            .should('be.visible');
        expectStatusOrder(['Backlog', 'New status', ...defaults.slice(1)]);
        cy.get('[aria-label="Move Backlog down"]').click();
        cy.wait('@saveOrder').its('response.statusCode').should('eq', 200);
        expectStatusOrder(['New status', ...defaults]);
    });

    it('refreshes after an uncertain add and shows the status that the server saved', () => {
        cy.intercept('POST', '**/board-status', request => {
            request.continue(response => {
                expect(response.statusCode).to.equal(201);
                response.send(502);
            });
        }).as('lostCreateResponse');
        visitSettings();
        cy.contains('button', /^Add status$/).click();
        cy.get(statusName).type('Review');
        cy.get(dialog).contains('button', /^Add status$/).click();
        cy.wait('@lostCreateResponse').its('response.statusCode').should('eq', 502);
        cy.contains('[role="alert"]', 'Check the refreshed list before trying again.').should('be.visible');
        expectStatusOrder([...defaults, 'Review']);
        cy.get(dialog).should('not.exist');
    });
});
