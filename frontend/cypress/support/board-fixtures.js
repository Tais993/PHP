import {deleteAccount, registerAccount, submitCredentials} from './account-fixtures.js';

function protectedRequest(accessToken, method, path, body) {
  return cy.request({
    method,
    url: `${Cypress.expose('apiBaseUrl')}${path}`,
    headers: {Authorization: `Bearer ${accessToken}`},
    body,
    log: false,
  });
}

export function createBoardFixture(titlePrefix) {
  const password = 'a Cypress test password';
  let email;
  let boardId;
  let ownerToken;

  function request(method, path, body) {
    return protectedRequest(ownerToken, method, path, body);
  }

  function create() {
    email = `board-owner-${globalThis.crypto.randomUUID()}@example.com`;
    return registerAccount(email, password).then(({accessToken}) => {
      ownerToken = accessToken;
      return request('POST', '/boards', {
        title: `${titlePrefix} ${globalThis.crypto.randomUUID()}`,
        description: '',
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

  function signIn() {
    cy.location('pathname').should('eq', '/login');
    return submitCredentials(email, password);
  }

  function visit(path) {
    cy.visit(path);
    signIn();
    return cy.location('pathname').should('eq', path);
  }

  function reload() {
    return cy.location('pathname').then(path => {
      cy.reload();
      signIn();
      return cy.location('pathname').should('eq', path);
    });
  }

  function getDefaultView(id) {
    return request('GET', `/boards/${id}/views`).its('body').then(views => {
      const view = views.find(({name}) => name === 'Default');
      expect(view, 'default board view').not.to.equal(undefined);
      return view;
    });
  }

  function createBoardView(id, {name, position}) {
    return request('POST', '/views', {
      boardId: id,
      name,
      type: 'BOARD',
      groupBy: 'STATUS',
      sortBy: 'CREATED_AT',
      sortDirection: 'DESC',
      position,
    }).its('body');
  }

  function createTask(id, title, {description = '', statusId = null} = {}) {
    return request('POST', '/tasks', {boardId: id, title, description, statusId}).its('body');
  }

  function getViewStatusIds(viewId) {
    return request('GET', `/views/${viewId}/tasks`).its('body.groups').then(groups =>
      Object.fromEntries(Object.values(groups)
        .filter(({id}) => id !== null)
        .map(({name, id}) => [name, id])));
  }

  function replaceViewFilterRules(viewId, filterRules) {
    return request('PUT', `/views/${viewId}/filter-rules`, {filterRules});
  }

  function setTaskDueDate(taskId, dueDate) {
    return request('PATCH', `/tasks/${taskId}`, {dueDate});
  }

  return {
    create, remove, request, visit, reload, signIn, getDefaultView,
    createBoardView, createTask, getViewStatusIds, replaceViewFilterRules, setTaskDueDate,
  };
}

export function deleteBoardAndOwner(boardId, ownerToken) {
  return cy.then(() => {
    if (boardId !== undefined) {
      return protectedRequest(ownerToken, 'DELETE', `/boards/${boardId}`).its('status').should('eq', 204);
    }
  }).then(() => {
    if (ownerToken !== undefined) {
      return deleteAccount(ownerToken);
    }
  });
}
