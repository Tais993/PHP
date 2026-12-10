import {deleteAccount, observeRegistration, registerAccount} from '../support/account-fixtures.js';
import {createBoardFixture} from '../support/board-fixtures.js';

describe('Account authentication', () => {
  const password = 'a Cypress test password';
  const boardFixture = createBoardFixture('Auth test board');
  const accountTokens = [];

  function submitCredentials(email, submittedPassword) {
    cy.get('[data-cy="auth-email"]').should('be.enabled').type(email);
    cy.get('[data-cy="auth-password"]').should('be.enabled').type(submittedPassword, { log: false });
    cy.get('[data-cy="auth-submit"]').should('be.enabled').click();
  }

  before(boardFixture.create);
  after(boardFixture.remove);

  afterEach(() => {
    return cy.wrap(accountTokens.splice(0), {log: false}).each(deleteAccount);
  });

  function trackAccount(accessToken) {
    accountTokens.push(accessToken);
  }

  function expectAnonymousBoardRequests(successfulRequests) {
    cy.get('@boards.all').should((interceptions) => {
      for (const { request } of interceptions) {
        expect(request.headers).not.to.have.property('authorization');
      }
      const completed = interceptions.filter(({ response }) => response?.statusCode === 200);
      expect(completed.length).to.be.at.least(successfulRequests);
    });
    cy.location('pathname').should('match', /^\/boards\/\d+$/);
  }

  it('registers, reloads, signs in again, and signs out while boards stay public', () => {
    const email = `account-${globalThis.crypto.randomUUID()}@example.com`;
    cy.intercept({ method: 'GET', pathname: '/api/boards' }).as('boards');
    observeRegistration(trackAccount).as('register');
    cy.intercept({ method: 'POST', pathname: '/api/auth/login' }).as('login');

    cy.visit('/');
    expectAnonymousBoardRequests(1);

    cy.get('[data-cy="create-account"]').click();
    cy.location('pathname').should('eq', '/register');
    submitCredentials(email, password);
    cy.wait('@register').its('response.statusCode').should('eq', 201);
    expectAnonymousBoardRequests(2);
    cy.get('[data-cy="account-email"]').should('have.text', email);

    cy.reload();
    expectAnonymousBoardRequests(3);
    cy.get('[data-cy="sign-in"]').click();
    cy.location('pathname').should('eq', '/login');
    submitCredentials(email, password);
    cy.wait('@login').its('response.statusCode').should('eq', 200);
    expectAnonymousBoardRequests(4);
    cy.get('[data-cy="account-email"]').should('have.text', email);

    cy.get('[data-cy="board-settings-link"]').click();
    cy.location('pathname').should('match', /^\/boards\/\d+\/settings$/);
    cy.get('[data-cy="sign-out"]').click();
    cy.get('[data-cy="account-email"]').should('not.exist');
    cy.get('[data-cy="sign-in"]').should('be.visible');
    cy.location('pathname').should('match', /^\/boards\/\d+\/settings$/);
    cy.get('[data-cy="add-board"]').should('be.enabled');
  });

  it('shows registration validation and duplicate email errors', () => {
    const email = `duplicate-${globalThis.crypto.randomUUID()}@example.com`;
    registerAccount(email, password).then(({accessToken}) => trackAccount(accessToken));
    observeRegistration(trackAccount).as('register');
    cy.visit('/login');
    cy.get('[data-cy="auth-switch-mode"]').click();
    cy.location('pathname').should('eq', '/register');
    cy.get('[data-cy="auth-submit"]').should('have.text', 'Create account').and('be.enabled').click();
    cy.get('[data-cy="auth-email-error"]').should('be.visible').and('have.text', 'Email is required');
    cy.get('[data-cy="auth-password-error"]').should('be.visible').and('have.text', 'Password is required');

    submitCredentials(email, password);
    cy.wait('@register').its('response.statusCode').should('eq', 409);
    cy.get('[data-cy="auth-request-error"]').should('contain.text', 'An account with this email already exists');
    cy.location('pathname').should('eq', '/register');
  });

  it('shows the invalid credentials error and can return to the board', () => {
    cy.intercept({ method: 'POST', pathname: '/api/auth/login' }).as('login');
    cy.visit('/login');
    submitCredentials(`unknown-${globalThis.crypto.randomUUID()}@example.com`, password);
    cy.wait('@login').its('response.statusCode').should('eq', 401);
    cy.get('[data-cy="auth-request-error"]').should('contain.text', 'Invalid email or password');
    cy.location('pathname').should('eq', '/login');
    cy.get('[data-cy="auth-back-to-board"]').click();
    cy.location('pathname').should('match', /^\/boards\/\d+$/);
  });

  it('keeps board actions and account links accessible on a narrow screen', () => {
    cy.viewport(320, 640);
    cy.visit('/');
    cy.get('[data-cy="add-board"]').should('be.enabled').then(($button) => {
      expect($button[0].getBoundingClientRect().right).to.be.at.most(320);
    });
    cy.get('[data-cy="account-menu"]').click();
    cy.get('[data-cy="account-menu-sign-in"]').click();
    cy.location('pathname').should('eq', '/login');
  });
});
