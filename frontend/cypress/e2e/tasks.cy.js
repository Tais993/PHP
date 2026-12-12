import {createBoardFixture} from '../support/board-fixtures.js';

function addTaskThroughForm(title) {
  cy.get('[data-cy="add-task"]').should('be.enabled').click();
  cy.get('[data-cy="task-title"]').type(title);
  cy.get('[data-cy="create-task"]').click();
  expectCreatedTask(title);
}

const taskCards = '[data-cy="task-card"]';

function taskCard(id) {
  return `${taskCards}[data-task-id="${id}"]`;
}

function expectCreatedTask(title) {
  cy.wait('@createTask').then(({response}) => {
    cy.get(taskCard(response.body.id)).find('[data-cy="task-card-title"]')
      .should('be.visible').and('have.text', title);
  });
}

function column(statusId) {
  return cy.get(`[data-cy="status-column"][data-status-id="${statusId}"]`);
}

function statusSelect() {
  return cy.get('[data-cy="task-status"]');
}

function dueDateInput() {
  return cy.get('[data-cy="task-due-date"]');
}

function closeTaskDetails() {
  cy.get('[data-cy="close-task-details"]').click();
  cy.get('[data-cy="task-details"]').should('not.exist');
}

describe('Tasks', () => {
  const boardFixture = createBoardFixture('Task test board');
  const {createBoardView, createTask, getDefaultView, getViewStatusIds, replaceViewFilterRules} = boardFixture;
  let boardId;
  let viewId;
  let viewPath;

  beforeEach(() => {
    boardId = undefined;
    return boardFixture.create().then(({ id }) => {
      boardId = id;
      return getDefaultView(boardId);
    }).then(({ id }) => {
      viewId = id;
      viewPath = `/boards/${boardId}/views/${viewId}`;
    });
  });

  afterEach(boardFixture.remove);

  it('creates two tasks in a view', () => {
    cy.intercept('POST', '**/tasks').as('createTask');
    boardFixture.visit(viewPath);

    addTaskThroughForm('Plan the sprint');
    addTaskThroughForm('Review the backlog');

    cy.get('[data-cy="task-card"]').should('have.length', 2);
  });

  it('renames one task without changing the other', () => {
    const originalTitle = 'Draft the release notes';
    const updatedTitle = 'Publish the release notes';
    const otherTitle = 'Review the changelog';

    let taskId;
    createTask(boardId, originalTitle).then(({id}) => {
      taskId = id;
    });
    createTask(boardId, otherTitle).then(({id: otherTaskId}) => {
      boardFixture.visit(viewPath);

      cy.get(taskCard(taskId)).click();
      cy.get('[data-cy="edit-task-title"]').click();
      cy.get('[data-cy="edit-task-title-input"]').clear();
      cy.get('[data-cy="edit-task-title-input"]').type(updatedTitle);
      cy.get('[data-cy="save-task-title"]').click();
      cy.get('[data-cy="task-detail-title"]').should('have.text', updatedTitle);

      boardFixture.reload();
      cy.get('[data-cy="task-detail-title"]').should('have.text', updatedTitle);
      cy.get('[data-cy="close-task-details"]').click();
      cy.get(taskCard(taskId)).find('[data-cy="task-card-title"]').should('be.visible').and('have.text', updatedTitle);
      cy.get(taskCard(otherTaskId)).find('[data-cy="task-card-title"]').should('be.visible').and('have.text', otherTitle);
      cy.get('[data-cy="task-card"]').should('have.length', 2);
    });
  });

  it('edits and clears a task description', () => {
    const title = 'Write the sprint summary';
    const originalDescription = 'Summarize the completed work.';
    const updatedDescription = 'Include the remaining work and open questions.';

    createTask(boardId, title, {description: originalDescription}).then(({id: taskId}) => {
      boardFixture.visit(viewPath);
      cy.get(taskCard(taskId)).click();

      cy.get('[data-cy="task-detail-description"]').should('be.visible').and('have.text', originalDescription);
      cy.get('[data-cy="edit-task-description"]').click();
      cy.get('[data-cy="edit-task-description-input"]').should('have.value', originalDescription).clear();
      cy.get('[data-cy="edit-task-description-input"]').type(updatedDescription);
      cy.get('[data-cy="save-task-description"]').click();
      cy.get('[data-cy="task-detail-description"]').should('be.visible').and('have.text', updatedDescription);

      boardFixture.reload();
      cy.get('[data-cy="task-detail-description"]').should('be.visible').and('have.text', updatedDescription);
      cy.get('[data-cy="edit-task-description"]').click();
      cy.get('[data-cy="edit-task-description-input"]').clear();
      cy.get('[data-cy="save-task-description"]').click();
      cy.get('[data-cy="task-detail-description"]').should('be.visible').and('have.text', 'No description provided.');

      boardFixture.reload();
      cy.get('[data-cy="task-detail-description"]').should('be.visible').and('have.text', 'No description provided.');
      closeTaskDetails();
      cy.get(taskCard(taskId)).should('contain.text', 'No description provided.');
    });
  });

  it('sets, changes, and clears a task due date', () => {
    const title = 'Schedule the release';
    const firstDate = '2027-05-10';
    const revisedDate = '2027-06-15';

    createTask(boardId, title).then(({id: taskId}) => {
      boardFixture.visit(viewPath);
      cy.get(taskCard(taskId)).click();

      dueDateInput().should('have.value', '').type(firstDate);
      cy.get('[data-cy="clear-task-due-date"]').should('be.enabled');
      boardFixture.reload();
      dueDateInput().should('have.value', firstDate);

      dueDateInput().type(revisedDate);
      dueDateInput().should('have.value', revisedDate).and('be.enabled');
      boardFixture.reload();
      dueDateInput().should('have.value', revisedDate);

      cy.get('[data-cy="clear-task-due-date"]').click();
      dueDateInput().should('have.value', '').and('be.enabled');
      boardFixture.reload();
      dueDateInput().should('have.value', '');
      cy.get('[data-cy="clear-task-due-date"]').should('not.exist');
      closeTaskDetails();
      cy.get(taskCard(taskId)).should('contain.text', 'Due: Not set');
    });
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
      cy.get('[data-cy="status-column-name"]').should(headings => {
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

      boardFixture.visit(viewPath);
      cy.intercept('POST', '**/tasks').as('createTask');
      column(statusIds.Done).find('[data-cy="add-column-task"]').click();
      cy.get('[data-cy="task-title"]').type(title);
      cy.get('[data-cy="create-task"]').click();

      cy.wait('@createTask').then(({response}) => {
        const {id} = response.body;
        column(statusIds.Done).find(taskCard(id)).find('[data-cy="task-card-title"]')
          .should('be.visible').and('have.text', title);
        boardFixture.reload();
        column(statusIds.Done).find(taskCard(id)).should('be.visible');
      });
    });

    it('moves a task by dragging it to a different column', () => {
      const title = 'Review the pull request';

      createTask(boardId, title, {statusId: statusIds['To Do']}).then(({id: taskId}) => {
        boardFixture.visit(viewPath);

        cy.window().then(win => {
          const dragEvent = {eventConstructor: 'DragEvent', dataTransfer: new win.DataTransfer()};
          column(statusIds['To Do']).find(taskCard(taskId)).trigger('dragstart', dragEvent);
          column(statusIds.Done).trigger('dragenter', dragEvent);
          column(statusIds.Done).trigger('dragover', dragEvent);
          column(statusIds.Done).find(taskCard(taskId)).should('be.visible');
          column(statusIds.Done).trigger('drop', dragEvent);
        });

        column(statusIds.Done).find(taskCard(taskId)).should('contain.text', 'Done');
        column(statusIds['To Do']).find(taskCard(taskId)).should('not.exist');
        boardFixture.reload();
        column(statusIds.Done).find(taskCard(taskId)).should('be.visible');
        column(statusIds['To Do']).find(taskCard(taskId)).should('not.exist');
      });
    });

    it('reorders status columns across views and keeps their tasks', () => {
      const title = 'Review the release notes';
      const orderedColumns = ['Done', 'Backlog', 'To Do', 'In Progress', 'Unassigned'];
      let taskId;
      createTask(boardId, title, {statusId: statusIds.Done}).then(({id}) => {
        taskId = id;
      });
      createTask(boardId, 'Triage incoming work');
      createBoardView(boardId, {name: 'Sprint', position: 1}).then(({id: sprintId}) => {
        cy.intercept('PUT', '**/status-order').as('reorderStatuses');
        cy.intercept('PATCH', '**/tasks/*').as('moveTask');
        boardFixture.visit(viewPath);
        expectColumnOrder(['Backlog', 'To Do', 'In Progress', 'Done', 'Unassigned']);
        column('unassigned').find(columnHeader).should('have.attr', 'draggable', 'false');

        dragStatus(statusIds.Done, statusIds.Backlog);

        cy.wait('@reorderStatuses').then(({request, response}) => {
          expect(request.body).to.deep.equal({statusIds: orderedColumns.slice(0, -1).map(name => statusIds[name])});
          expect(response.statusCode).to.equal(200);
        });
        expectColumnOrder(orderedColumns);
        column(statusIds.Done).find(taskCard(taskId)).should('be.visible');
        cy.get('@moveTask.all').should('have.length', 0);

        boardFixture.reload();
        expectColumnOrder(orderedColumns);
        cy.get(`[data-cy="view-tab"][data-view-id="${sprintId}"]`).find('[data-cy="view-link"]').click();
        expectColumnOrder(orderedColumns);
        column(statusIds.Done).find(taskCard(taskId)).should('be.visible');
      });
    });

    it('shows a rejected reorder and lets the user retry', () => {
      cy.intercept('PUT', '**/status-order').as('retryStatusOrder');
      cy.intercept({method: 'PUT', url: '**/status-order', times: 1}, {
        statusCode: 400,
        body: {detail: 'The status list changed.'},
      }).as('rejectStatusOrder');
      boardFixture.visit(viewPath);

      dragStatus(statusIds.Done, statusIds.Backlog);
      cy.wait('@rejectStatusOrder');
      cy.get('[data-cy="status-order-error"]').should('be.visible').and('have.text', 'The status list changed.');
      expectColumnOrder(['Backlog', 'To Do', 'In Progress', 'Done']);

      dragStatus(statusIds.Done, statusIds.Backlog);
      cy.wait('@retryStatusOrder').its('response.statusCode').should('eq', 200);
      expectColumnOrder(['Done', 'Backlog', 'To Do', 'In Progress']);
      cy.get('[data-cy="status-order-error"]').should('not.exist');
    });

    it('waits for a pending column reorder before loading another view', () => {
      let releaseSave;
      createBoardView(boardId, {name: 'Sprint', position: 1}).then(({id: sprintId}) => {
        cy.intercept('GET', `**/views/${sprintId}/tasks`).as('sprintTasks');
        cy.intercept('PUT', '**/status-order', () => new Cypress.Promise(resolve => {
          releaseSave = resolve;
        })).as('reorderStatuses');
        boardFixture.visit(viewPath);

        dragStatus(statusIds.Backlog, statusIds.Done, 'after');

        cy.get('[data-cy="status-order-saving"]').should('be.visible').and('have.text', 'Saving status column order...');
        column(statusIds['To Do']).find(columnHeader).should('have.attr', 'draggable', 'false');
        cy.get(`[data-cy="view-tab"][data-view-id="${sprintId}"]`).find('[data-cy="view-link"]').click();
        cy.get('[data-cy="view-heading"]').should('have.text', 'Sprint');
        cy.get('[data-cy="tasks-loading"]').should('be.visible').and('have.text', 'Loading tasks...');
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
        column(statusIds['To Do']).find(columnHeader).should('have.attr', 'draggable', 'true');
      });
    });

    it('filters out a task after its status changes in a saved view', () => {
      const title = 'Publish the release';
      const remainingTitle = 'Update the release checklist';

      let taskId;
      createTask(boardId, title, {statusId: statusIds['To Do']}).then(({id}) => {
        taskId = id;
      });
      createTask(boardId, remainingTitle, {statusId: statusIds['To Do']}).then(({id: remainingTaskId}) => {
        replaceViewFilterRules(viewId, [{field: 'STATUS', operator: 'IN', values: [String(statusIds['To Do'])]}]);
        boardFixture.visit(viewPath);

        column(statusIds['To Do']).find(taskCard(taskId)).click();
        statusSelect().select(String(statusIds.Done));
        statusSelect().should('have.value', String(statusIds.Done)).and('be.enabled');
        closeTaskDetails();
        cy.get(taskCard(remainingTaskId)).should('be.visible');
        cy.get(taskCard(taskId)).should('not.exist');

        boardFixture.reload();
        cy.get(taskCard(remainingTaskId)).should('be.visible');
        cy.get(taskCard(taskId)).should('not.exist');
      });
    });

    it('changes and clears a task status from its details', () => {
      const title = 'Prepare the release checklist';

      createTask(boardId, title, {statusId: statusIds['To Do']}).then(({id: taskId}) => {
        boardFixture.visit(viewPath);
        column(statusIds['To Do']).find(taskCard(taskId)).click();

        statusSelect().should('have.value', String(statusIds['To Do'])).select(String(statusIds.Done));
        statusSelect().should('have.value', String(statusIds.Done)).and('be.enabled');
        closeTaskDetails();
        column(statusIds.Done).find(taskCard(taskId)).should('be.visible');

        boardFixture.reload();
        column(statusIds.Done).find(taskCard(taskId)).click();
        statusSelect().should('have.value', String(statusIds.Done)).select('unassigned');
        statusSelect().should('have.value', 'unassigned').and('be.enabled');
        closeTaskDetails();
        column('unassigned').find(taskCard(taskId)).should('be.visible');

        boardFixture.reload();
        column('unassigned').find(taskCard(taskId)).should('be.visible');
      });
    });
  });
});
