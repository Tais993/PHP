import {createBoard, deleteBoardWithTasks} from '../support/board-fixtures.js';

const titleInput = 'input[name="title"]';
const descriptionInput = 'textarea[name="description"]';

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
});
