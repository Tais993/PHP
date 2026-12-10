import {observeRegistration} from '../support/account-fixtures.js';
import {deleteBoardAndOwner} from '../support/board-fixtures.js';

describe('Board smoke test', () => {
  let createdBoardId;
  let ownerToken;

  afterEach(() => {
    return deleteBoardAndOwner(createdBoardId, ownerToken).then(() => {
      createdBoardId = undefined;
      ownerToken = undefined;
    });
  });

  it('creates and opens a board, a view, and a task', () => {
    const boardTitle = `Smoke test board ${globalThis.crypto.randomUUID()}`;
    const viewName = 'Sprint board';
    const taskTitle = 'First task';
    let viewPath;

    cy.intercept({ method: 'POST', pathname: /\/boards$/ }, request => {
      request.on('response', ({ statusCode, body }) => {
        if (statusCode === 201) {
          createdBoardId = body.id;
        }
      });
    }).as('createBoard');
    observeRegistration(accessToken => {
      ownerToken = accessToken;
    }).as('register');
    cy.intercept({ method: 'GET', pathname: '/api/boards' }).as('boards');
    cy.intercept({ method: 'POST', pathname: /\/views$/ }).as('createView');
    cy.intercept({ method: 'POST', pathname: /\/tasks$/ }).as('createTask');
    cy.visit('/register');
    cy.get('[data-cy="auth-email"]').should('be.enabled').type(`smoke-${globalThis.crypto.randomUUID()}@example.com`);
    cy.get('[data-cy="auth-password"]').should('be.enabled').type('a Cypress test password', {log: false});
    cy.get('[data-cy="auth-submit"]').should('be.enabled').click();
    cy.wait('@register').its('response.statusCode').should('eq', 201);
    cy.get('@boards.all').should(interceptions => {
      expect(interceptions.some(({ response }) => response?.statusCode === 200)).to.equal(true);
    }).then(interceptions => {
      const { response } = interceptions.find(({ response }) => response?.statusCode === 200);
      const [firstBoard] = response.body;
      cy.location('pathname').should('eq', firstBoard ? `/boards/${firstBoard.id}` : '/');
    });

    cy.get('[data-cy="add-board"]').should('be.enabled').click();
    cy.get('[data-cy="board-title"]').type(boardTitle);
    cy.get('[data-cy="create-board"]').click();

    cy.wait('@createBoard').then(({ response }) => {
      expect(response.statusCode).to.equal(201);
      const boardId = response.body.id;
      const boardPath = `/boards/${boardId}`;

      cy.get(`[data-cy="board-link"][data-board-id="${boardId}"]`)
        .should('have.text', boardTitle).click();
      cy.location('pathname').should('eq', boardPath);
    });

    cy.get('[data-cy="add-view"]').should('be.enabled').click();
    cy.get('[data-cy="view-name"]').type(viewName);
    cy.get('[data-cy="create-view"]').click();

    cy.wait('@createView').then(({ response }) => {
      const { boardId, id: viewId } = response.body;
      viewPath = `/boards/${boardId}/views/${viewId}`;
      cy.get(`[data-cy="view-tab"][data-view-id="${viewId}"]`).find('[data-cy="view-link"]').click();
      cy.location('pathname').should('eq', viewPath);
    });
    cy.get('[data-cy="view-heading"]').should('have.text', viewName);

    cy.get('[data-cy="add-task"]').should('be.enabled').click();
    cy.get('[data-cy="task-title"]').type(taskTitle);
    cy.get('[data-cy="create-task"]').click();

    cy.wait('@createTask').then(({ response }) => {
      expect(response.statusCode).to.equal(201);
      const taskId = response.body.id;

      cy.get(`[data-cy="task-card"][data-task-id="${taskId}"]`).click();
      cy.location('pathname').should('eq', `${viewPath}/tasks/${taskId}`);
    });
    cy.get('[data-cy="task-detail-title"]').should('have.text', taskTitle).and('be.visible');
  });
});
