import {
  createBoard,
  createBoardView,
  createTask,
  deleteBoardWithTasks,
  getDefaultView,
  getViewStatusIds,
  replaceViewFilterRules,
} from '../support/board-fixtures.js';

function addTaskThroughForm(title) {
  cy.get('[data-cy="add-task"]').should('be.enabled').click();
  cy.get('[data-cy="task-title"]').type(title);
  cy.get('[data-cy="create-task"]').click();
  cy.contains('[data-cy="task-card"]', title).should('be.visible');
}

const taskCard = '[data-cy="task-card"]';
const taskDetails = '[role="dialog"]';

function column(name) {
  return cy.get(`section[aria-label="${name}"]`);
}

function statusSelect() {
  return cy.get('aside[aria-label="Task properties"] select');
}

function dueDateInput() {
  return cy.get('input[type="date"]');
}

function closeTaskDetails() {
  cy.get('[data-cy="close-task-details"]').click();
  cy.get('[data-cy="task-detail-title"]').should('not.exist');
}

describe('Tasks', () => {
  let boardId;
  let viewId;
  let viewPath;

  beforeEach(() => {
    boardId = undefined;
    return createBoard().then(({ id }) => {
      boardId = id;
      return getDefaultView(boardId);
    }).then(({ id }) => {
      viewId = id;
      viewPath = `/boards/${boardId}/views/${viewId}`;
    });
  });

  afterEach(() => {
    if (boardId !== undefined) {
      return deleteBoardWithTasks(boardId);
    }
  });

  it('creates two tasks in a view', () => {
    cy.visit(viewPath);

    addTaskThroughForm('Plan the sprint');
    addTaskThroughForm('Review the backlog');

    cy.get('[data-cy="task-card"]').should('have.length', 2);
  });

  it('renames one task without changing the other', () => {
    const originalTitle = 'Draft the release notes';
    const updatedTitle = 'Publish the release notes';
    const otherTitle = 'Review the changelog';

    createTask(boardId, originalTitle);
    createTask(boardId, otherTitle);
    cy.visit(viewPath);

    cy.contains('[data-cy="task-card"]', originalTitle).click();
    cy.get('[data-cy="edit-task-title"]').click();
    cy.get('[data-cy="edit-task-title-input"]').clear();
    cy.get('[data-cy="edit-task-title-input"]').type(updatedTitle);
    cy.get('[data-cy="save-task-title"]').click();
    cy.get('[data-cy="task-detail-title"]').should('have.text', updatedTitle);

    cy.reload();
    cy.get('[data-cy="task-detail-title"]').should('have.text', updatedTitle);
    cy.get('[data-cy="close-task-details"]').click();
    cy.contains('[data-cy="task-card"]', updatedTitle).should('be.visible');
    cy.contains('[data-cy="task-card"]', otherTitle).should('be.visible');
    cy.get('[data-cy="task-card"]').should('have.length', 2);
  });

  it('edits and clears a task description', () => {
    const title = 'Write the sprint summary';
    const originalDescription = 'Summarize the completed work.';
    const updatedDescription = 'Include the remaining work and open questions.';

    createTask(boardId, title, {description: originalDescription});
    cy.visit(viewPath);
    cy.contains(taskCard, title).click();

    cy.get(taskDetails).contains(originalDescription).should('be.visible');
    cy.get('button[aria-label="Edit description"]').click();
    cy.get('[data-cy="edit-task-description-input"]').should('have.value', originalDescription).clear();
    cy.get('[data-cy="edit-task-description-input"]').type(updatedDescription);
    cy.get('[data-cy="save-task-description"]').click();
    cy.get(taskDetails).contains(updatedDescription).should('be.visible');

    cy.reload();
    cy.get(taskDetails).contains(updatedDescription).should('be.visible');
    cy.get('button[aria-label="Edit description"]').click();
    cy.get('[data-cy="edit-task-description-input"]').clear();
    cy.get('[data-cy="save-task-description"]').click();
    cy.get(taskDetails).contains('No description provided.').should('be.visible');

    cy.reload();
    cy.get(taskDetails).contains('No description provided.').should('be.visible');
    closeTaskDetails();
    cy.contains(taskCard, title).should('contain.text', 'No description provided.');
  });

  it('sets, changes, and clears a task due date', () => {
    const title = 'Schedule the release';
    const firstDate = '2027-05-10';
    const revisedDate = '2027-06-15';

    createTask(boardId, title);
    cy.visit(viewPath);
    cy.contains(taskCard, title).click();

    dueDateInput().should('have.value', '').type(firstDate);
    cy.contains('button', 'Clear due date').should('be.enabled');
    cy.reload();
    dueDateInput().should('have.value', firstDate);

    dueDateInput().type(revisedDate);
    dueDateInput().should('have.value', revisedDate).and('be.enabled');
    cy.reload();
    dueDateInput().should('have.value', revisedDate);

    cy.contains('button', 'Clear due date').click();
    dueDateInput().should('have.value', '').and('be.enabled');
    cy.reload();
    dueDateInput().should('have.value', '');
    cy.contains('button', 'Clear due date').should('not.exist');
    closeTaskDetails();
    cy.contains(taskCard, title).should('contain.text', 'Due: Not set');
  });

  describe('Status columns', () => {
    let statusIds;
    const columnHeader = '[data-cy="status-column-header"]';

    function dragStatus(source, target, side = 'before') {
      cy.window().then(win => {
        const dragEvent = {eventConstructor: 'DragEvent', dataTransfer: new win.DataTransfer()};
        column(source).find(columnHeader).should('have.attr', 'draggable', 'true').trigger('dragstart', dragEvent);
        column(target).scrollIntoView().then($column => {
          const {left, right, top} = $column[0].getBoundingClientRect();
          const clientX = side === 'before' ? left + 2 : right - 2;
          const dropEvent = {...dragEvent, clientX, clientY: top + 2, scrollBehavior: false};
          cy.wrap($column).trigger('dragover', dropEvent).trigger('drop', dropEvent);
        });
      });
    }

    function expectColumnOrder(names) {
      cy.get(`${columnHeader} h2`).should(headings => {
        expect([...headings].map(heading => heading.textContent)).to.deep.equal(names);
      });
    }

    beforeEach(() => {
      cy.viewport(1280, 800);
      return getViewStatusIds(viewId).then(ids => {
        statusIds = ids;
      });
    });

    it('creates a task in the selected column', () => {
      const title = 'Verify the deployment';

      cy.visit(viewPath);
      column('Done').contains('button', '+ Add task').click();
      cy.get(taskDetails).within(() => {
        cy.get('input[placeholder="What needs doing?"]').type(title);
        cy.contains('button', 'Create task').click();
      });

      column('Done').contains(taskCard, title).should('be.visible');
      cy.reload();
      column('Done').contains(taskCard, title).should('be.visible');
    });

    it('moves a task by dragging it to a different column', () => {
      const title = 'Review the pull request';

      createTask(boardId, title, {statusId: statusIds['To Do']});
      cy.visit(viewPath);

      cy.window().then(win => {
        const dragEvent = {eventConstructor: 'DragEvent', dataTransfer: new win.DataTransfer()};
        column('To Do').contains(taskCard, title).trigger('dragstart', dragEvent);
        column('Done').trigger('dragenter', dragEvent);
        column('Done').trigger('dragover', dragEvent);
        column('Done').contains(taskCard, title).should('be.visible');
        column('Done').trigger('drop', dragEvent);
      });

      column('Done').contains(taskCard, title).should('contain.text', 'Done');
      column('To Do').contains(taskCard, title).should('not.exist');
      cy.reload();
      column('Done').contains(taskCard, title).should('be.visible');
      column('To Do').contains(taskCard, title).should('not.exist');
    });

    it('reorders status columns across views and keeps their tasks', () => {
      const title = 'Review the release notes';
      const orderedColumns = ['Done', 'Backlog', 'To Do', 'In Progress', 'Unassigned'];
      createTask(boardId, title, {statusId: statusIds.Done});
      createTask(boardId, 'Triage incoming work');
      createBoardView(boardId, {name: 'Sprint', position: 1});
      cy.intercept('PUT', '**/status-order').as('reorderStatuses');
      cy.intercept('PATCH', '**/tasks/*').as('moveTask');
      cy.visit(viewPath);
      expectColumnOrder(['Backlog', 'To Do', 'In Progress', 'Done', 'Unassigned']);
      column('Unassigned').find(columnHeader).should('have.attr', 'draggable', 'false');

      dragStatus('Done', 'Backlog');

      cy.wait('@reorderStatuses').then(({request, response}) => {
        expect(request.body).to.deep.equal({statusIds: orderedColumns.slice(0, -1).map(name => statusIds[name])});
        expect(response.statusCode).to.equal(200);
      });
      expectColumnOrder(orderedColumns);
      column('Done').contains(taskCard, title).should('be.visible');
      cy.get('@moveTask.all').should('have.length', 0);

      cy.reload();
      expectColumnOrder(orderedColumns);
      cy.contains('[data-cy="view-link"]', 'Sprint').click();
      expectColumnOrder(orderedColumns);
      column('Done').contains(taskCard, title).should('be.visible');
    });

    it('shows a rejected reorder and lets the user retry', () => {
      cy.intercept('PUT', '**/status-order').as('retryStatusOrder');
      cy.intercept({method: 'PUT', url: '**/status-order', times: 1}, {
        statusCode: 400,
        body: {detail: 'The status list changed.'},
      }).as('rejectStatusOrder');
      cy.visit(viewPath);

      dragStatus('Done', 'Backlog');
      cy.wait('@rejectStatusOrder');
      cy.contains('[role="alert"]', 'The status list changed.').should('be.visible');
      expectColumnOrder(['Backlog', 'To Do', 'In Progress', 'Done']);

      dragStatus('Done', 'Backlog');
      cy.wait('@retryStatusOrder').its('response.statusCode').should('eq', 200);
      expectColumnOrder(['Done', 'Backlog', 'To Do', 'In Progress']);
      cy.contains('[role="alert"]', 'The status list changed.').should('not.exist');
    });

    it('waits for a pending column reorder before loading another view', () => {
      let releaseSave;
      createBoardView(boardId, {name: 'Sprint', position: 1}).then(({id}) => {
        cy.intercept('GET', `**/views/${id}/tasks`).as('sprintTasks');
      });
      cy.intercept('PUT', '**/status-order', () => new Cypress.Promise(resolve => {
        releaseSave = resolve;
      })).as('reorderStatuses');
      cy.visit(viewPath);

      dragStatus('Backlog', 'Done', 'after');

      cy.contains('[role="status"]', 'Saving status column order...').should('be.visible');
      column('To Do').find(columnHeader).should('have.attr', 'draggable', 'false');
      cy.contains('[data-cy="view-link"]', 'Sprint').click();
      cy.get('[data-cy="view-heading"]').should('have.text', 'Sprint');
      cy.contains('[role="status"]', 'Loading tasks...').should('be.visible');
      cy.get('@sprintTasks.all').should('have.length', 0);
      cy.wrap(null).should(() => expect(releaseSave).to.be.a('function')).then(() => releaseSave());

      cy.wait('@reorderStatuses').then(({request, response}) => {
        expect(request.body).to.deep.equal({
          statusIds: ['To Do', 'In Progress', 'Done', 'Backlog'].map(name => statusIds[name]),
        });
        expect(response.statusCode).to.equal(200);
      });
      cy.wait('@sprintTasks');
      expectColumnOrder(['To Do', 'In Progress', 'Done', 'Backlog']);
      column('To Do').find(columnHeader).should('have.attr', 'draggable', 'true');
    });

    it('filters out a task after its status changes in a saved view', () => {
      const title = 'Publish the release';
      const remainingTitle = 'Update the release checklist';

      createTask(boardId, title, {statusId: statusIds['To Do']});
      createTask(boardId, remainingTitle, {statusId: statusIds['To Do']});
      replaceViewFilterRules(viewId, [{field: 'STATUS', operator: 'IN', values: [String(statusIds['To Do'])]}]);
      cy.visit(viewPath);

      column('To Do').contains(taskCard, title).click();
      statusSelect().select('Done');
      statusSelect().should('have.value', String(statusIds.Done)).and('be.enabled');
      closeTaskDetails();
      cy.contains(taskCard, remainingTitle).should('be.visible');
      cy.contains(taskCard, title).should('not.exist');

      cy.reload();
      cy.contains(taskCard, remainingTitle).should('be.visible');
      cy.contains(taskCard, title).should('not.exist');
    });

    it('changes and clears a task status from its details', () => {
      const title = 'Prepare the release checklist';

      createTask(boardId, title, {statusId: statusIds['To Do']});
      cy.visit(viewPath);
      column('To Do').contains(taskCard, title).click();

      statusSelect().should('have.value', String(statusIds['To Do'])).select('Done');
      statusSelect().should('have.value', String(statusIds.Done)).and('be.enabled');
      closeTaskDetails();
      column('Done').contains(taskCard, title).should('be.visible');

      cy.reload();
      column('Done').contains(taskCard, title).click();
      statusSelect().should('have.value', String(statusIds.Done)).select('Unassigned');
      statusSelect().should('have.value', 'unassigned').and('be.enabled');
      closeTaskDetails();
      column('Unassigned').contains(taskCard, title).should('be.visible');

      cy.reload();
      column('Unassigned').contains(taskCard, title).should('be.visible');
    });
  });
});
