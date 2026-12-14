export function setGitHubIdentity(email, login = 'octocat') {
  return cy.task('gitHubIdentity', {email, login}, {log: false});
}

export function registerAccount(email, password) {
  return cy.request({
    method: 'POST',
    url: `${Cypress.expose('apiBaseUrl')}/auth/register`,
    body: {email, password},
    log: false,
  }).its('body');
}

export function observeRegistration(onRegistered) {
  return cy.intercept({method: 'POST', pathname: '/api/auth/register'}, request => {
    request.on('response', ({statusCode, body}) => {
      if (statusCode === 201) {
        onRegistered(body.accessToken);
      }
    });
  });
}

export function deleteAccount(accessToken) {
  return cy.request({
    method: 'DELETE',
    url: `${Cypress.expose('apiBaseUrl')}/auth/account`,
    headers: {Authorization: `Bearer ${accessToken}`},
    log: false,
  }).its('status').should('eq', 204);
}

export function submitCredentials(email, password) {
  cy.get('[data-cy="auth-email"]').should('be.enabled').type(email);
  cy.get('[data-cy="auth-password"]').should('be.enabled').type(password, {log: false});
  return cy.get('[data-cy="auth-submit"]').should('be.enabled').click();
}
