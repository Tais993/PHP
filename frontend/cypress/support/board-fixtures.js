import {deleteAccount, registerAccount} from './account-fixtures.js';

function apiUrl(path) {
  return `${Cypress.expose('apiBaseUrl')}${path}`;
}

export function createBoardFixture(titlePrefix) {
  let boardId;
  let ownerToken;

  function create() {
    return registerAccount(`board-owner-${globalThis.crypto.randomUUID()}@example.com`, 'a Cypress test password')
      .then(({accessToken}) => {
        ownerToken = accessToken;
        return cy.request({
          method: 'POST',
          url: apiUrl('/boards'),
          headers: {Authorization: `Bearer ${ownerToken}`},
          body: {title: `${titlePrefix} ${globalThis.crypto.randomUUID()}`, description: ''},
        }).its('body');
      }).then(board => {
        boardId = board.id;
        return board;
      });
  }

  function remove() {
    return deleteBoardAndOwner(boardId, ownerToken).then(() => {
      boardId = undefined;
      ownerToken = undefined;
    });
  }

  return {create, remove};
}

export function getDefaultView(boardId) {
  return cy.request(apiUrl(`/boards/${boardId}/views`)).its('body').then(views => {
    const view = views.find(({name}) => name === 'Default');
    expect(view, 'default board view').to.exist;
    return view;
  });
}

export function createBoardView(boardId, {name, position}) {
  return cy.request('POST', apiUrl('/views'), {
    boardId,
    name,
    type: 'BOARD',
    groupBy: 'STATUS',
    sortBy: 'CREATED_AT',
    sortDirection: 'DESC',
    position,
  }).its('body');
}

export function createTask(boardId, title, {description = '', statusId = null} = {}) {
  return cy.request('POST', apiUrl('/tasks'), {
    boardId,
    title,
    description,
    statusId,
  }).its('body');
}

export function getViewStatusIds(viewId) {
  return cy.request(apiUrl(`/views/${viewId}/tasks`)).its('body.groups').then(groups => {
    return Object.fromEntries(Object.values(groups)
      .filter(({id}) => id !== null)
      .map(({name, id}) => [name, id]));
  });
}

export function replaceViewFilterRules(viewId, filterRules) {
  return cy.request('PUT', apiUrl(`/views/${viewId}/filter-rules`), {filterRules});
}

export function setTaskDueDate(taskId, dueDate) {
  return cy.request('PATCH', apiUrl(`/tasks/${taskId}`), {dueDate});
}

export function deleteBoardAndOwner(boardId, ownerToken) {
  return cy.then(() => {
    if (boardId !== undefined) {
      return cy.request('DELETE', apiUrl(`/boards/${boardId}`)).its('status').should('eq', 204);
    }
  }).then(() => {
    if (ownerToken !== undefined) {
      return deleteAccount(ownerToken);
    }
  });
}
