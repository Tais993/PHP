import {createBoardFixture} from '../support/board-fixtures.js';

const viewLinks = '[data-cy="view-link"]';
const taskCard = '[data-cy="task-card"]';

function viewTab(id) {
  return cy.get(`[data-cy="view-tab"][data-view-id="${id}"]`);
}

function viewLink(id) {
  return viewTab(id).find(viewLinks);
}

function openView(id, name) {
  viewLink(id).click();
  cy.get('[data-cy="view-heading"]').should('have.text', name);
}

function openViewOptions(id) {
  viewTab(id).find('[data-cy="view-options"]').click();
}

function expectViewOrder(names) {
  cy.get(viewLinks).should(links => {
    expect([...links].map(link => link.textContent)).to.deep.equal(names);
  });
}

function dragView(sourceId, targetId, side = 'before', finish = (tab, event) => cy.wrap(tab).trigger('drop', event)) {
  cy.window().then(win => {
    const event = {eventConstructor: 'DragEvent', dataTransfer: new win.DataTransfer()};
    viewLink(sourceId).should('have.attr', 'draggable', 'true').trigger('dragstart', event);
    viewTab(targetId).then(tab => {
      const {left, right, top} = tab[0].getBoundingClientRect();
      const dropEvent = {...event, clientX: side === 'before' ? left + 2 : right - 2, clientY: top + 2};
      cy.wrap(tab).trigger('dragover', dropEvent);
      finish(tab, dropEvent);
    });
  });
}

function expectTaskOrder(titles) {
  cy.get('[data-cy="task-card-title"]').should(labels => {
    expect([...labels].map(label => label.textContent)).to.deep.equal(titles);
  });
}

function addView(name) {
  cy.get('[data-cy="add-view"]').should('be.enabled').click();
  cy.get('[data-cy="view-name"]').type(name);
  cy.get('[data-cy="create-view"]').click();
  cy.wait('@createView').then(({response}) => {
    viewLink(response.body.id).should('be.visible').and('have.text', name);
  });
}

function openFilters() {
  cy.get('[data-cy="open-filters"]').should('have.attr', 'aria-disabled', 'false').click();
}

function applyTitleFilter(value) {
  openFilters();
  cy.get('[data-cy="add-filter-rule"]').click();
  cy.get('[data-cy="filter-field"]').select('TITLE');
  cy.get('[data-cy="filter-value"]').type(value);
  cy.get('[data-cy="apply-filters"]').click();
}

function clearFilters() {
  openFilters();
  cy.get('[data-cy="clear-filters"]').click();
}

function expectNewestFirst() {
  cy.get('[data-cy="open-sort"]').should('be.visible')
    .and('have.attr', 'aria-label', 'Sort by: Date created, descending');
}

function sortByNewestFirst() {
  cy.get('[data-cy="open-sort"]').should('have.attr', 'aria-disabled', 'false').click();
  cy.get('[data-cy="sort-field"]').select('CREATED_AT');
  cy.get('[data-cy="sort-direction"]').select('DESC');
  cy.get('[data-cy="apply-sort"]').click();
  expectNewestFirst();
}

describe('Views', {scrollBehavior: 'nearest'}, () => {
  const boardFixture = createBoardFixture('View test board');
  const {createBoardView, createTask, getDefaultView, getViewStatusIds, replaceViewFilterRules, setTaskDueDate} = boardFixture;
  let boardId;
  let defaultViewId;

  function visitBoard() {
    boardFixture.visit(`/boards/${boardId}`);
  }

  beforeEach(() => {
    boardId = undefined;
    cy.viewport(1280, 900);
    return boardFixture.create().then(({id}) => {
      boardId = id;
      return getDefaultView(boardId);
    }).then(({id}) => {
      defaultViewId = id;
    });
  });

  afterEach(boardFixture.remove);

  it('creates multiple views on the same board', () => {
    cy.intercept('POST', '**/views').as('createView');
    visitBoard();

    addView('Sprint backlog');
    addView('Release planning');

    expectViewOrder(['Default', 'Sprint backlog', 'Release planning']);
    boardFixture.reload();
    expectViewOrder(['Default', 'Sprint backlog', 'Release planning']);
  });

  it('applies and clears a title filter', () => {
    createTask(boardId, 'Audit the deployment');
    createTask(boardId, 'Review the proposal');
    visitBoard();
    expectTaskOrder(['Audit the deployment', 'Review the proposal']);

    applyTitleFilter('deployment');

    expectTaskOrder(['Audit the deployment']);
    boardFixture.reload();
    expectTaskOrder(['Audit the deployment']);

    clearFilters();

    expectTaskOrder(['Audit the deployment', 'Review the proposal']);
    boardFixture.reload();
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
    boardFixture.reload();
    expectNewestFirst();
    expectTaskOrder(['Check the build', 'Write the release notes', 'Approve the release']);
  });

  it('switches between views with different saved filters', () => {
    createTask(boardId, 'Backend deployment');
    createTask(boardId, 'Frontend deployment');
    replaceViewFilterRules(defaultViewId, [{field: 'TITLE', operator: 'CONTAINS', values: ['Backend']}]);
    createBoardView(boardId, {name: 'Frontend work', position: 1}).then(({id: frontendViewId}) => {
      replaceViewFilterRules(frontendViewId, [{field: 'TITLE', operator: 'CONTAINS', values: ['Frontend']}]);
      visitBoard();

      openView(defaultViewId, 'Default');
      expectTaskOrder(['Backend deployment']);
      openView(frontendViewId, 'Frontend work');
      expectTaskOrder(['Frontend deployment']);
      boardFixture.reload();
      cy.get('[data-cy="view-heading"]').should('have.text', 'Frontend work');
      expectTaskOrder(['Frontend deployment']);
      openView(defaultViewId, 'Default');
      expectTaskOrder(['Backend deployment']);
    });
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

    cy.intercept('POST', `**/views/${defaultViewId}/duplicate`).as('duplicateView');
    openViewOptions(defaultViewId);
    cy.get('[data-cy="duplicate-view"]').click();
    cy.wait('@duplicateView').then(({response}) => {
      openView(response.body.id, 'Copy of Default');
    });

    expectNewestFirst();
    expectTaskOrder(['Write the release notes', 'Approve the release']);
    boardFixture.reload();
    expectTaskOrder(['Write the release notes', 'Approve the release']);
    clearFilters();
    expectTaskOrder(['Review the proposal', 'Write the release notes', 'Approve the release']);
    openView(defaultViewId, 'Default');
    expectTaskOrder(['Write the release notes', 'Approve the release']);
  });

  it('reorders views', () => {
    let backlogId;
    createBoardView(boardId, {name: 'Backlog', position: 1}).then(({id}) => {
      backlogId = id;
    });
    createBoardView(boardId, {name: 'Archive', position: 2}).then(({id: archiveId}) => {
      cy.intercept('PUT', '**/view-order').as('reorderViews');
      cy.intercept('POST', '**/views/*/details').as('updateDetails');
      visitBoard();
      expectViewOrder(['Default', 'Backlog', 'Archive']);

      dragView(archiveId, defaultViewId);

      cy.wait('@reorderViews').then(({request, response}) => {
        expect(request.body).to.deep.equal({viewIds: [archiveId, defaultViewId, backlogId]});
        expect(response.statusCode).to.equal(200);
      });
      expectViewOrder(['Archive', 'Default', 'Backlog']);
      cy.location('pathname').should('eq', `/boards/${boardId}`);
      cy.get('@updateDetails.all').should('have.length', 0);
      boardFixture.reload();
      expectViewOrder(['Archive', 'Default', 'Backlog']);
      openView(backlogId, 'Backlog');
    });
  });

  it('clears the drop indicator when a view drag is canceled and skips unchanged orders', () => {
    createBoardView(boardId, {name: 'Backlog', position: 1}).then(({id: backlogId}) => {
      cy.intercept('PUT', '**/view-order').as('reorderViews');
      visitBoard();

      dragView(backlogId, defaultViewId, 'before', (tab, event) => {
        cy.wrap(tab).should('have.css', 'box-shadow').and('include', 'inset');
        cy.wrap(tab).trigger('dragleave', {...event, relatedTarget: tab[0].querySelector(viewLinks)});
        cy.wrap(tab).should('have.css', 'box-shadow').and('include', 'inset');
        cy.wrap(tab).trigger('dragleave', {...event, relatedTarget: null});
        cy.wrap(tab).should('have.css', 'box-shadow', 'none');
        viewLink(backlogId).trigger('dragend', event);
        viewTab(backlogId).should('have.css', 'opacity', '1');
      });
      dragView(backlogId, defaultViewId, 'after');

      expectViewOrder(['Default', 'Backlog']);
      viewTab(defaultViewId).should('have.css', 'box-shadow', 'none');
      cy.get('@reorderViews.all').should('have.length', 0);
    });
  });

  it('reloads a stale view list after a rejected reorder and retries with the new list', () => {
    createBoardView(boardId, {name: 'Backlog', position: 1}).then(({id: backlogId}) => {
      let archiveId;
      cy.intercept('PUT', '**/view-order').as('reorderViews');
      visitBoard();
      expectViewOrder(['Default', 'Backlog']);
      createBoardView(boardId, {name: 'Archive', position: 2}).then(({id}) => {
        archiveId = id;
      });

      dragView(backlogId, defaultViewId);
      cy.wait('@reorderViews').its('response.statusCode').should('eq', 400);
      expectViewOrder(['Default', 'Backlog', 'Archive']);
      cy.get('[data-cy="view-list-error"]').should('be.visible');

      cy.then(() => {
        dragView(defaultViewId, archiveId, 'after');
        cy.wait('@reorderViews').its('response.statusCode').should('eq', 200);
        expectViewOrder(['Backlog', 'Archive', 'Default']);
        cy.get('[data-cy="view-list-error"]').should('not.exist');
      });
    });
  });

  it('requires a refresh when it cannot confirm a saved view order', () => {
    createBoardView(boardId, {name: 'Backlog', position: 1}).then(({id: backlogId}) => {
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

      dragView(backlogId, defaultViewId);
      cy.wait('@uncertainViewOrder').its('response.statusCode').should('eq', 500);
      cy.wait('@failedViewListRefresh');
      cy.get('[data-cy="view-list-error"]').should('be.visible').and('contain.text', 'The view update outcome is uncertain.');
      viewLink(backlogId).should('have.attr', 'draggable', 'false');

      cy.get('[data-cy="refresh-view-list"]').click();
      cy.wait('@failedViewListRefresh');
      cy.get('[data-cy="view-list-error"]').should('be.visible').and('contain.text', 'Could not reload board views.');
      expectViewOrder(['Default', 'Backlog']);

      cy.get('[data-cy="refresh-view-list"]').should('be.enabled').click();
      expectViewOrder(['Backlog', 'Default']);
      cy.get('[data-cy="refresh-view-list"]').should('not.exist');
      viewLink(backlogId).should('have.attr', 'draggable', 'true');
    });
  });

  it('renames a view while keeping its route', () => {
    const renamedView = 'Sprint';
    boardFixture.visit(`/boards/${boardId}/views/${defaultViewId}`);
    cy.location('pathname').then(viewPath => {
      openViewOptions(defaultViewId);
      cy.get('[data-cy="edit-view-name"]').clear();
      cy.get('[data-cy="edit-view-name"]').type(renamedView);
      cy.get('[data-cy="save-view-name"]').click();

      expectViewOrder([renamedView]);
      cy.get('[data-cy="view-heading"]').should('have.text', renamedView);
      cy.location('pathname').should('eq', viewPath);
      boardFixture.reload();
      cy.get('[data-cy="view-heading"]').should('have.text', renamedView);
      expectViewOrder([renamedView]);
    });
  });

  it('only shows tasks that match both the status and due date filters', () => {
    getViewStatusIds(defaultViewId).then(statusIds => {
      createTask(boardId, 'Open task due this week', {statusId: statusIds['To Do']})
        .then(({id}) => setTaskDueDate(id, '2027-05-10T12:00:00'));
      createTask(boardId, 'Open task due later', {statusId: statusIds['To Do']})
        .then(({id}) => setTaskDueDate(id, '2027-05-20T12:00:00'));
      createTask(boardId, 'Completed task due this week', {statusId: statusIds.Done})
        .then(({id}) => setTaskDueDate(id, '2027-05-10T12:00:00'));
      createTask(boardId, 'Open task without a date', {statusId: statusIds['To Do']});
      visitBoard();
      cy.get(taskCard).should('have.length', 4);

      openFilters();
      cy.get('[data-cy="add-filter-rule"]').click();
      cy.get('[data-cy="filter-statuses"]').click();
      cy.get(`[data-cy="filter-status-option"][value="${statusIds['To Do']}"]`).click();
      cy.press(Cypress.Keyboard.Keys.TAB);
      cy.get('[data-cy="add-filter-rule"]').click();
      cy.get('[data-cy="filter-rule"]').eq(1).within(() => {
        cy.get('[data-cy="filter-field"]').select('DUE_DATE');
        cy.get('[data-cy="filter-operator"]').should('have.value', 'LESS_THAN_OR_EQUAL');
        cy.get('[data-cy="filter-value"]').type('2027-05-10T12:00');
      });
      cy.get('[data-cy="apply-filters"]').click();

      expectTaskOrder(['Open task due this week']);
      boardFixture.reload();
      cy.get('[data-cy="open-filters"]').should('be.visible').and('have.text', 'Filter (2)');
      expectTaskOrder(['Open task due this week']);
    });
  });
});
