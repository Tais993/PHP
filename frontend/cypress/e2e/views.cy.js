import {
    createBoard,
    createBoardView,
    createTask,
    deleteBoardWithTasks,
    getDefaultView,
    getViewStatusIds,
    replaceViewFilterRules,
    setTaskDueDate,
} from '../support/board-fixtures.js';

const viewLink = '[data-cy="view-link"]';
const taskCard = '[data-cy="task-card"]';

function field(label) {
  return cy.contains('label', new RegExp(`^${label}(\\s*\\*)?$`)).invoke('attr', 'for')
    .then(id => cy.get(`[id="${id}"]`));
}

function openView(name) {
  cy.contains(viewLink, new RegExp(`^${name}$`)).click();
  cy.get('[data-cy="view-heading"]').should('have.text', name);
}

function openViewOptions(name) {
  cy.get(`button[aria-label="Options for view ${name}"]`).click();
}

function expectViewOrder(names) {
  cy.get(viewLink).should(links => {
    expect([...links].map(link => link.textContent)).to.deep.equal(names);
  });
}

function viewTab(name) {
  return cy.contains(viewLink, name).closest('[data-cy="view-tab"]');
}

function dragView(source, target, side = 'before', finish = (tab, event) => cy.wrap(tab).trigger('drop', event)) {
  cy.window().then(win => {
    const event = {eventConstructor: 'DragEvent', dataTransfer: new win.DataTransfer()};
    cy.contains(viewLink, source).should('have.attr', 'draggable', 'true').trigger('dragstart', event);
    viewTab(target).then(tab => {
      const {left, right, top} = tab[0].getBoundingClientRect();
      const dropEvent = {...event, clientX: side === 'before' ? left + 2 : right - 2, clientY: top + 2};
      cy.wrap(tab).trigger('dragover', dropEvent);
      finish(tab, dropEvent);
    });
  });
}

function expectTaskOrder(titles) {
  cy.get(taskCard).should(cards => {
    expect(cards).to.have.length(titles.length);
    titles.forEach((title, index) => {
      expect(cards[index].textContent).to.include(title);
    });
  });
}

function addView(name) {
  cy.get('[data-cy="add-view"]').should('be.enabled').click();
  cy.get('[data-cy="view-name"]').type(name);
  cy.get('[data-cy="create-view"]').click();
  cy.contains(viewLink, name).should('be.visible');
}

function openFilters() {
  cy.contains('button:not([data-disabled])', /^Filter( \(\d+\))?$/).click();
}

function applyTitleFilter(value) {
  openFilters();
  cy.contains('button', /^Add rule$/).click();
  field('Field').select('Title');
  field('Title value').type(value);
  cy.get('[aria-label="Filter tasks"]').contains('button', /^Apply$/).click();
}

function clearFilters() {
  openFilters();
  cy.contains('button', /^Clear filters$/).click();
}

function sortByNewestFirst() {
  cy.get('button[aria-label^="Sort by:"]:not([data-disabled])').click();
  field('Sort field').select('Date created');
  field('Direction').select('Descending').closest('form').contains('button', /^Apply$/).click();
  cy.get('button[aria-label="Sort by: Date created, descending"]').should('be.visible');
}

describe('Views', {scrollBehavior: 'nearest'}, () => {
  let boardId;

  function visitBoard() {
    cy.visit(`/boards/${boardId}`);
  }

  beforeEach(() => {
    boardId = undefined;
    cy.viewport(1280, 900);
    return createBoard().then(({id}) => {
      boardId = id;
    });
  });

  afterEach(() => {
    if (boardId !== undefined) {
      return deleteBoardWithTasks(boardId);
    }
  });

  it('creates multiple views on the same board', () => {
    visitBoard();

    addView('Sprint backlog');
    addView('Release planning');

    expectViewOrder(['Default', 'Sprint backlog', 'Release planning']);
    cy.reload();
    expectViewOrder(['Default', 'Sprint backlog', 'Release planning']);
  });

  it('applies and clears a title filter', () => {
    createTask(boardId, 'Audit the deployment');
    createTask(boardId, 'Review the proposal');
    visitBoard();
    expectTaskOrder(['Audit the deployment', 'Review the proposal']);

    applyTitleFilter('deployment');

    expectTaskOrder(['Audit the deployment']);
    cy.reload();
    expectTaskOrder(['Audit the deployment']);

    clearFilters();

    expectTaskOrder(['Audit the deployment', 'Review the proposal']);
    cy.reload();
    expectTaskOrder(['Audit the deployment', 'Review the proposal']);
  });

  it('changes the sort field and direction', () => {
    createTask(boardId, 'Approve the release');
    createTask(boardId, 'Write the release notes');
    createTask(boardId, 'Check the build');
    visitBoard();
    expectTaskOrder(['Approve the release', 'Check the build', 'Write the release notes']);

    sortByNewestFirst();

    expectTaskOrder(['Check the build', 'Write the release notes', 'Approve the release']);
    cy.reload();
    cy.get('button[aria-label="Sort by: Date created, descending"]').should('be.visible');
    expectTaskOrder(['Check the build', 'Write the release notes', 'Approve the release']);
  });

  it('switches between views with different saved filters', () => {
    createTask(boardId, 'Backend deployment');
    createTask(boardId, 'Frontend deployment');
    getDefaultView(boardId).then(({id}) => {
      return replaceViewFilterRules(id, [{field: 'TITLE', operator: 'CONTAINS', values: ['Backend']}]);
    });
    createBoardView(boardId, {name: 'Frontend work', position: 1}).then(({id}) => {
      return replaceViewFilterRules(id, [{field: 'TITLE', operator: 'CONTAINS', values: ['Frontend']}]);
    });
    visitBoard();

    openView('Default');
    expectTaskOrder(['Backend deployment']);
    openView('Frontend work');
    expectTaskOrder(['Frontend deployment']);
    cy.reload();
    cy.get('[data-cy="view-heading"]').should('have.text', 'Frontend work');
    expectTaskOrder(['Frontend deployment']);
    openView('Default');
    expectTaskOrder(['Backend deployment']);
  });

  it('duplicates a configured view with its filter and sorting', () => {
    createTask(boardId, 'Approve the release');
    createTask(boardId, 'Write the release notes');
    createTask(boardId, 'Review the proposal');
    visitBoard();

    applyTitleFilter('release');
    expectTaskOrder(['Approve the release', 'Write the release notes']);
    sortByNewestFirst();
    expectTaskOrder(['Write the release notes', 'Approve the release']);

    openViewOptions('Default');
    cy.contains('button', /^Duplicate view$/).click();
    openView('Copy of Default');

    cy.get('button[aria-label="Sort by: Date created, descending"]').should('be.visible');
    expectTaskOrder(['Write the release notes', 'Approve the release']);
    cy.reload();
    expectTaskOrder(['Write the release notes', 'Approve the release']);
    clearFilters();
    expectTaskOrder(['Review the proposal', 'Write the release notes', 'Approve the release']);
    openView('Default');
    expectTaskOrder(['Write the release notes', 'Approve the release']);
  });

  it('reorders views', () => {
      let defaultId, backlogId, archiveId;
      getDefaultView(boardId).then(({id}) => {
          defaultId = id;
      });
      createBoardView(boardId, {name: 'Backlog', position: 1}).then(({id}) => {
          backlogId = id;
      });
      createBoardView(boardId, {name: 'Archive', position: 2}).then(({id}) => {
          archiveId = id;
      });
      cy.intercept('PUT', '**/view-order').as('reorderViews');
      cy.intercept('POST', '**/views/*/details').as('updateDetails');
    visitBoard();
    expectViewOrder(['Default', 'Backlog', 'Archive']);

    dragView('Archive', 'Default');

      cy.wait('@reorderViews').then(({request, response}) => {
          expect(request.body).to.deep.equal({viewIds: [archiveId, defaultId, backlogId]});
          expect(response.statusCode).to.equal(200);
      });
    expectViewOrder(['Archive', 'Default', 'Backlog']);
      cy.location('pathname').should('eq', `/boards/${boardId}`);
      cy.get('@updateDetails.all').should('have.length', 0);
    cy.reload();
    expectViewOrder(['Archive', 'Default', 'Backlog']);
      openView('Backlog');
  });

  it('clears the drop indicator when a view drag is canceled and skips unchanged orders', () => {
    createBoardView(boardId, {name: 'Backlog', position: 1});
    cy.intercept('PUT', '**/view-order').as('reorderViews');
    visitBoard();

    dragView('Backlog', 'Default', 'before', (tab, event) => {
      cy.wrap(tab).should('have.css', 'box-shadow').and('include', 'inset');
      cy.wrap(tab).trigger('dragleave', {...event, relatedTarget: tab[0].querySelector(viewLink)});
      cy.wrap(tab).should('have.css', 'box-shadow').and('include', 'inset');
      cy.wrap(tab).trigger('dragleave', {...event, relatedTarget: null});
      cy.wrap(tab).should('have.css', 'box-shadow', 'none');
      cy.contains(viewLink, 'Backlog').trigger('dragend', event);
      viewTab('Backlog').should('have.css', 'opacity', '1');
    });
    dragView('Backlog', 'Default', 'after');

    expectViewOrder(['Default', 'Backlog']);
    viewTab('Default').should('have.css', 'box-shadow', 'none');
    cy.get('@reorderViews.all').should('have.length', 0);
  });

  it('reloads a stale view list after a rejected reorder and retries with the new list', () => {
    createBoardView(boardId, {name: 'Backlog', position: 1});
    cy.intercept('PUT', '**/view-order').as('reorderViews');
    visitBoard();
    expectViewOrder(['Default', 'Backlog']);
    createBoardView(boardId, {name: 'Archive', position: 2});

    dragView('Backlog', 'Default');
    cy.wait('@reorderViews').its('response.statusCode').should('eq', 400);
    expectViewOrder(['Default', 'Backlog', 'Archive']);
    cy.get('[role="alert"]').should('be.visible');

    dragView('Default', 'Archive', 'after');
    cy.wait('@reorderViews').its('response.statusCode').should('eq', 200);
    expectViewOrder(['Backlog', 'Archive', 'Default']);
    cy.get('[role="alert"]').should('not.exist');
  });

  it('requires a refresh when it cannot confirm a saved view order', () => {
    createBoardView(boardId, {name: 'Backlog', position: 1});
    visitBoard();
    expectViewOrder(['Default', 'Backlog']);

    cy.intercept('PUT', '**/view-order', request => {
      request.continue(response => {
        expect(response.statusCode).to.equal(200);
        response.send(500, {detail: 'The saved order could not be returned.'});
      });
    }).as('uncertainViewOrder');
    cy.intercept({method: 'GET', url: `**/boards/${boardId}/views`, times: 2}, {
      statusCode: 503,
    }).as('failedViewListRefresh');

    dragView('Backlog', 'Default');
    cy.wait('@uncertainViewOrder').its('response.statusCode').should('eq', 500);
    cy.wait('@failedViewListRefresh');
    cy.contains('[role="alert"]', 'The view update outcome is uncertain.').should('be.visible');
    cy.contains(viewLink, 'Backlog').should('have.attr', 'draggable', 'false');

    cy.contains('button', 'Refresh view list').click();
    cy.wait('@failedViewListRefresh');
    cy.contains('[role="alert"]', 'Could not reload board views.').should('be.visible');
    expectViewOrder(['Default', 'Backlog']);

    cy.contains('button', 'Refresh view list').should('be.enabled').click();
    expectViewOrder(['Backlog', 'Default']);
    cy.contains('button', 'Refresh view list').should('not.exist');
    cy.contains(viewLink, 'Backlog').should('have.attr', 'draggable', 'true');
  });

  it('renames a view while keeping its route', () => {
    const renamedView = 'Sprint';
    getDefaultView(boardId).then(({id}) => cy.visit(`/boards/${boardId}/views/${id}`));
    cy.location('pathname').then(viewPath => {
      openViewOptions('Default');
      field('View name').clear();
      field('View name').type(renamedView);
      cy.contains('button', /^Save changes$/).click();

      expectViewOrder([renamedView]);
      cy.get('[data-cy="view-heading"]').should('have.text', renamedView);
      cy.location('pathname').should('eq', viewPath);
      cy.reload();
      cy.get('[data-cy="view-heading"]').should('have.text', renamedView);
      expectViewOrder([renamedView]);
    });
  });

  it('only shows tasks that match both the status and due date filters', () => {
    getDefaultView(boardId).then(({id}) => getViewStatusIds(id)).then(statusIds => {
      createTask(boardId, 'Open task due this week', {statusId: statusIds['To Do']})
        .then(({id}) => setTaskDueDate(id, '2027-05-10T12:00:00'));
      createTask(boardId, 'Open task due later', {statusId: statusIds['To Do']})
        .then(({id}) => setTaskDueDate(id, '2027-05-20T12:00:00'));
      createTask(boardId, 'Completed task due this week', {statusId: statusIds.Done})
        .then(({id}) => setTaskDueDate(id, '2027-05-10T12:00:00'));
      createTask(boardId, 'Open task without a date', {statusId: statusIds['To Do']});
    });
    visitBoard();
    cy.get(taskCard).should('have.length', 4);

    openFilters();
    cy.contains('button', /^Add rule$/).click();
    field('Statuses').click();
    cy.contains('[role="option"]', /^To Do$/).click();
    cy.press(Cypress.Keyboard.Keys.TAB);
    cy.contains('button', /^Add rule$/).click();
    cy.contains('legend', /^Rule 2$/).closest('fieldset').within(() => {
      field('Field').select('Due date');
      field('Operator').should('have.value', 'LESS_THAN_OR_EQUAL');
      field('Local date and time').type('2027-05-10T12:00');
    });
    cy.get('[aria-label="Filter tasks"]').contains('button', /^Apply$/).click();

    expectTaskOrder(['Open task due this week']);
    cy.reload();
    cy.contains('button', /^Filter \(2\)$/).should('be.visible');
    expectTaskOrder(['Open task due this week']);
  });
});
