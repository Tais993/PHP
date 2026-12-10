import {createBoardFixture, createTask} from '../support/board-fixtures.js';

const titleInput = '[data-cy="board-settings-title"]';
const descriptionInput = '[data-cy="board-settings-description"]';
const statusName = '[data-cy="status-name"]';
const statusForm = '[data-cy="status-form"]';
const saveStatus = '[data-cy="save-status-change"]';

function statusRow(id) {
    return cy.get(`[data-cy="status-row"][data-status-id="${id}"]`);
}
const defaults = ['Backlog', 'To Do', 'In Progress', 'Done'];

function expectStatusOrder(names) {
    cy.get('[data-cy="status-row-name"]').should(labels => {
        expect([...labels].map(label => label.textContent)).to.deep.equal(names);
    });
}

describe('Board settings', () => {
    const boardFixture = createBoardFixture('Board settings test board');
    let board;
    let backlogId;

    beforeEach(() => {
        board = undefined;
        return boardFixture.create().then(createdBoard => {
            board = createdBoard;
            return cy.request(`${Cypress.expose('apiBaseUrl')}/boards/${board.id}/status`).its('body');
        }).then(statuses => {
            backlogId = statuses.find(({name}) => name === 'Backlog').id;
        });
    });

    afterEach(boardFixture.remove);

    function saveButton() {
        return cy.get('[data-cy="save-board-settings"]');
    }

    function visitSettings() {
        cy.visit(`/boards/${board.id}/settings`);
    }

    it('edits board details, updates navigation, and keeps the changes after reload', () => {
        const updatedTitle = 'Renamed board';
        const description = 'Planning notes for this board.';
        cy.intercept('PATCH', `**/boards/${board.id}`).as('saveBoard');
        cy.visit(`/boards/${board.id}`);
        cy.get('[data-cy="board-settings-link"]').click();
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
        cy.get('[data-cy="board-settings-saved"]').should('be.visible').and('have.text', 'Board settings saved.');

        cy.get('[data-cy="back-to-board"]').click();
        cy.get(`[data-cy="board-link"][data-board-id="${board.id}"]`).should('be.visible').and('have.text', updatedTitle);
        cy.get('[data-cy="board-settings-link"]').click();
        cy.reload();
        cy.get(titleInput).should('have.value', updatedTitle);
        cy.get(descriptionInput).should('have.value', description).clear();
        saveButton().click();
        cy.wait('@saveBoard').its('request.body').should('deep.equal', {description: ''});
        cy.get('[data-cy="board-settings-saved"]').should('be.visible').and('have.text', 'Board settings saved.');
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
        cy.get('[data-cy="board-title-error"]').should('be.visible').and('have.text', 'Enter a board title');
        saveButton().should('be.disabled');

        cy.get(titleInput).clear().type('Changed title');
        saveButton().click();
        cy.wait('@rejectedSave');
        cy.get('[data-cy="board-settings-error"]').should('be.visible').and('have.text', 'The board title was rejected.');
        cy.get(titleInput).should('have.value', 'Changed title');
        saveButton().should('be.enabled').click();
        cy.get('[data-cy="board-settings-saved"]').should('be.visible').and('have.text', 'Board settings saved.');
    });

    it('adds, renames, reorders, and deletes a board status', () => {
        let statusId;
        let taskId;

        cy.intercept('POST', '**/board-status').as('createStatus');
        cy.intercept('PUT', '**/status-order').as('reorderStatuses');
        cy.intercept('DELETE', '**/board-status/*').as('deleteStatus');
        visitSettings();
        expectStatusOrder(defaults);

        cy.get('[data-cy="add-status"]').click();
        cy.get(statusName).type('Backlog');
        cy.get('[data-cy="status-name-error"]').should('be.visible')
            .and('have.text', 'A status with this name already exists.');
        cy.get(saveStatus).should('be.disabled');
        cy.get(statusName).clear().type('Review');
        cy.get(saveStatus).click();
        cy.wait('@createStatus').then(({response}) => {
            expect(response.statusCode).to.equal(201);
            statusId = response.body.id;
            return createTask(board.id, 'Review the draft', {statusId}).then(({id}) => {
                taskId = id;
            });
        });
        expectStatusOrder([...defaults, 'Review']);

        cy.then(() => {
            statusRow(statusId).find('[data-cy="rename-status"]').click();
            cy.get(statusName).should('have.value', 'Review').clear().type('Ready for review');
            cy.get(saveStatus).click();
            expectStatusOrder([...defaults, 'Ready for review']);

            statusRow(statusId).find('[data-cy="move-status-up"]').click();
            cy.wait('@reorderStatuses').then(({request, response}) => {
                expect(response.statusCode).to.equal(200);
                expect(request.body.statusIds).to.have.length(5);
                expect(request.body.statusIds[3]).to.equal(statusId);
            });
            cy.reload();
            expectStatusOrder(['Backlog', 'To Do', 'In Progress', 'Ready for review', 'Done']);

            statusRow(statusId).find('[data-cy="delete-status"]').click();
            cy.get('[data-cy="delete-status-warning"]').invoke('text').should('match', /Tasks with this status will become\s+unassigned\./);
            cy.get('[data-cy="cancel-status-change"]').click();
            expectStatusOrder(['Backlog', 'To Do', 'In Progress', 'Ready for review', 'Done']);

            statusRow(statusId).find('[data-cy="delete-status"]').click();
            cy.get(saveStatus).click();
            cy.wait('@deleteStatus').its('response.statusCode').should('eq', 204);
            expectStatusOrder(defaults);
            cy.get('[data-cy="back-to-board"]').click();
            cy.get('[data-cy="status-column"][data-status-id="unassigned"]')
                .find(`[data-cy="task-card"][data-task-id="${taskId}"]`).should('be.visible');
        });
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
        cy.get('[data-cy="statuses-loading"]').should('be.visible').and('have.text', 'Loading statuses...');
        cy.get('[data-cy="add-status"]').should('be.disabled');
        cy.get('[data-cy="statuses-load-error"]').should('be.visible').and('have.text', 'Could not load statuses.');
        cy.get('[data-cy="retry-statuses"]').then(() => {
            failStatusLoad = false;
        }).click();
        cy.get('[data-cy="statuses-empty"]').should('be.visible').and('have.text', 'No statuses yet.');
        cy.get('[data-cy="add-status"]').click();
        cy.get(saveStatus).should('be.disabled');
        cy.get(statusName).type('  First status  ');
        cy.get(saveStatus).click();
        cy.wait('@addFirstStatus').then(({request, response}) => {
            expect(request.body).to.deep.equal({boardId: board.id, name: 'First status', position: 0});
            expectStatusOrder(['First status']);
            statusRow(response.body.id).find('[data-cy="move-status-up"]').should('be.disabled');
            statusRow(response.body.id).find('[data-cy="move-status-down"]').should('be.disabled');
        });
    });

    it('keeps a rename draft when the API rejects the name and saves it on retry', () => {
        cy.intercept({method: 'PATCH', url: '**/board-status/*', times: 1}, {
            statusCode: 400,
            body: {field: 'name', detail: 'Board status name was rejected.'},
        }).as('rejectedRename');
        visitSettings();
        statusRow(backlogId).find('[data-cy="rename-status"]').click();
        cy.get(saveStatus).should('be.disabled');
        cy.get(statusName).clear().type('  Intake  ');
        cy.get(saveStatus).click();
        cy.wait('@rejectedRename').its('request.body').should('deep.equal', {title: 'Intake'});
        cy.get('[data-cy="status-form-error"]').should('be.visible').and('have.text', 'Board status name was rejected.');
        cy.get(statusName).should('have.value', '  Intake  ');
        expectStatusOrder(defaults);
        cy.get(saveStatus).click();
        expectStatusOrder(['Intake', ...defaults.slice(1)]);
    });

    it('reloads the list when a status is deleted while its rename dialog is open', () => {
        const apiBaseUrl = Cypress.expose('apiBaseUrl');
        cy.intercept('PATCH', '**/board-status/*').as('renameDeletedStatus');
        visitSettings();
        statusRow(backlogId).find('[data-cy="rename-status"]').click();
        cy.request('DELETE', `${apiBaseUrl}/board-status/${backlogId}`);
        cy.get(statusName).clear().type('Intake');
        cy.get(saveStatus).click();
        cy.wait('@renameDeletedStatus').its('response.statusCode').should('eq', 404);
        cy.get('[data-cy="status-form-error"]').should('be.visible');
        expectStatusOrder(defaults.slice(1));
        cy.get('[data-cy="cancel-status-change"]').click();
        statusRow(backlogId).should('not.exist');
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
        statusRow(backlogId).find('[data-cy="move-status-down"]').click();
        cy.wait('@saveOrder').its('response.statusCode').should('eq', 400);
        cy.get('[data-cy="status-change-error"]').should('be.visible')
            .and('contain.text', 'statusIds must contain every status on the board exactly once');
        expectStatusOrder(['Backlog', 'New status', ...defaults.slice(1)]);
        statusRow(backlogId).find('[data-cy="move-status-down"]').click();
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
        cy.get('[data-cy="add-status"]').click();
        cy.get(statusName).type('Review');
        cy.get(saveStatus).click();
        cy.wait('@lostCreateResponse').its('response.statusCode').should('eq', 502);
        cy.get('[data-cy="status-change-error"]').should('be.visible')
            .and('contain.text', 'Check the refreshed list before trying again.');
        expectStatusOrder([...defaults, 'Review']);
        cy.get(statusForm).should('not.exist');
    });
});
