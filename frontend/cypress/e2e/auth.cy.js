import {deleteAccount, observeRegistration, registerAccount, setGitHubIdentity, submitCredentials} from '../support/account-fixtures.js';
import {createBoardFixture} from '../support/board-fixtures.js';

describe('Account authentication', () => {
  const password = 'a Cypress test password';
  const boardFixture = createBoardFixture('Auth test board');
  const accountTokens = [];
  let board;

  before(() => boardFixture.create().then(created => {
    board = created;
  }));
  after(boardFixture.remove);

  afterEach(() => {
    return cy.wrap(accountTokens.splice(0), {log: false}).each(deleteAccount);
  });

  function trackAccount(accessToken) {
    accountTokens.push(accessToken);
  }

  const gitHubTicket = 't'.repeat(43);

  function mockGitHubCallback(fragment) {
    cy.intercept('GET', '**/api/oauth2/authorization/github', {
      statusCode: 303,
      headers: {location: new URL(`/auth/github/callback#${fragment}`, Cypress.config('baseUrl')).href},
    }).as('githubStart');
  }

  function startGitHubSignIn() {
    cy.get('[data-cy="github-sign-in"]').should('have.text', 'Continue with GitHub').click();
    return cy.wait('@githubStart');
  }

  it('exchanges the GitHub ticket once and restores the requested board page after reload', () => {
    const email = `github-${globalThis.crypto.randomUUID()}@example.com`;
    const pathname = `/boards/${board.id}/settings`;
    let replyToExchange;
    registerAccount(email, password).then(session => {
      trackAccount(session.accessToken);
      boardFixture.request('POST', `/boards/${board.id}/members`, {email, role: 'EDITOR'});
      cy.intercept('POST', '**/api/auth/github/exchange', request => new Cypress.Promise(resolve => {
        replyToExchange = () => {
          request.reply({body: session});
          resolve();
        };
      })).as('githubExchange');
      cy.intercept('GET', '**/api/boards').as('githubBoards');
      mockGitHubCallback(`ticket=${gitHubTicket}`);

      cy.visit(`${pathname}?source=github#settings`);
      cy.location('pathname').should('eq', '/login');
      startGitHubSignIn();
      cy.location('pathname').should('eq', '/auth/github/callback');
      cy.location('hash').should('eq', '');
      cy.wrap(null).should(() => expect(replyToExchange).to.be.a('function'));
      cy.then(() => replyToExchange());
      cy.wait('@githubExchange').its('request.body').should('deep.equal', {ticket: gitHubTicket});
      cy.wait('@githubBoards').its('request.headers.authorization').should('eq', `Bearer ${session.accessToken}`);
      cy.location('pathname').should('eq', pathname);
      cy.location('search').should('eq', '?source=github');
      cy.location('hash').should('eq', '#settings');
      cy.get('[data-cy="board-settings-title"]').should('have.value', board.title);
      cy.reload();
      cy.get('[data-cy="board-settings-title"]').should('have.value', board.title);
      cy.get('@githubExchange.all').should('have.length', 1);
    });
  });

  for (const [error, message] of [
    ['github_cancelled', 'GitHub sign-in was cancelled'],
    ['github_email_conflict', 'Sign in with the method you used to create it'],
    ['github_unavailable', 'GitHub sign-in is unavailable'],
  ]) {
    it(`returns to registration after ${error}`, () => {
      mockGitHubCallback(`error=${error}`);
      cy.intercept('POST', '**/api/auth/github/exchange').as('githubExchange');
      cy.visit('/register');
      startGitHubSignIn();
      cy.location('pathname').should('eq', '/register');
      cy.location('hash').should('eq', '');
      cy.get('[data-cy="auth-request-error"]').should('contain.text', message);
      cy.get('[data-cy="auth-submit"]').should('have.text', 'Create account').and('be.enabled');
      cy.get('@githubExchange.all').should('have.length', 0);
    });
  }

  it('preserves the protected destination for password login after a rejected GitHub ticket', () => {
    const path = `/boards/${board.id}/settings`;
    mockGitHubCallback(`ticket=${gitHubTicket}`);
    cy.intercept('POST', '**/api/auth/github/exchange', {
      statusCode: 401,
      body: {detail: 'This GitHub sign-in has expired or was already used. Start GitHub sign-in again.'},
    }).as('githubExchange');

    cy.visit(path);
    startGitHubSignIn();
    cy.wait('@githubExchange');
    cy.get('[data-cy="auth-request-error"]').should('contain.text', 'Start GitHub sign-in again');
    cy.location('hash').should('eq', '');
    boardFixture.signIn();
    cy.location('pathname').should('eq', path);
    cy.get('[data-cy="board-settings-title"]').should('have.value', board.title);
  });

  it('clears a ticket supplied without a sign-in attempt in the tab', () => {
    cy.intercept('POST', '**/api/auth/github/exchange').as('githubExchange');
    cy.visit(`/auth/github/callback#ticket=${gitHubTicket}`);
    cy.location('pathname').should('eq', '/login');
    cy.location('hash').should('eq', '');
    cy.get('[data-cy="auth-request-error"]').should('contain.text', 'Start GitHub sign-in again from this tab');
    cy.get('@githubExchange.all').should('have.length', 0);
  });

  describe('GitHub provider flow', () => {
    beforeEach(() => {
      cy.intercept('GET', '**/api/oauth2/authorization/github').as('githubStart');
    });

    it('exchanges the GitHub ticket once and restores the requested settings page after reload', () => {
      const email = `github-${globalThis.crypto.randomUUID()}@example.com`;
      const pathname = '/account/settings';
      setGitHubIdentity(email);
      cy.intercept('POST', '**/api/auth/github/exchange', request => {
        request.on('response', ({statusCode, body}) => {
          if (statusCode === 200) trackAccount(body.accessToken);
        });
      }).as('githubExchange');

      cy.visit(`${pathname}?source=github#settings`);
      cy.location('pathname').should('eq', '/login');
      startGitHubSignIn().its('response.statusCode').should('eq', 302);
      cy.wait('@githubExchange').should(({response}) => {
        expect(response.statusCode).to.equal(200);
        expect(response.body.account.email).to.equal(email);
      });
      cy.location('pathname').should('eq', pathname);
      cy.location('search').should('eq', '?source=github');
      cy.location('hash').should('eq', '#settings');
      cy.get('input[name="email"]').should('have.value', email);
      cy.reload();
      cy.get('input[name="email"]').should('have.value', email);
      cy.get('@githubExchange.all').should('have.length', 1);
    });

    it('returns to registration after cancelling at GitHub', () => {
      cy.task('cancelGitHubSignIn', null);
      cy.intercept('POST', '**/api/auth/github/exchange').as('githubExchange');
      cy.visit('/register');
      startGitHubSignIn().its('response.statusCode').should('eq', 302);
      cy.location('pathname').should('eq', '/register');
      cy.location('hash').should('eq', '');
      cy.get('[data-cy="auth-request-error"]').should('contain.text', 'GitHub sign-in was cancelled');
      cy.get('[data-cy="auth-submit"]').should('have.text', 'Create account').and('be.enabled');
      cy.get('@githubExchange.all').should('have.length', 0);
    });

    it('returns to registration when the GitHub email belongs to a password account', () => {
      const email = `github-conflict-${globalThis.crypto.randomUUID()}@example.com`;
      registerAccount(email, password).then(session => trackAccount(session.accessToken));
      setGitHubIdentity(email);
      cy.intercept('POST', '**/api/auth/github/exchange').as('githubExchange');
      cy.visit('/register');
      startGitHubSignIn().its('response.statusCode').should('eq', 302);
      cy.location('pathname').should('eq', '/register');
      cy.location('hash').should('eq', '');
      cy.get('[data-cy="auth-request-error"]').should('contain.text', 'Sign in with the method you used to create it');
      cy.get('[data-cy="auth-submit"]').should('have.text', 'Create account').and('be.enabled');
      cy.get('@githubExchange.all').should('have.length', 0);
    });

    it('keeps the protected destination for password login when the GitHub ticket has been used', () => {
      const path = `/boards/${board.id}/settings`;
      const exchangeUrl = `${Cypress.expose('apiBaseUrl')}/auth/github/exchange`;
      let ticket;
      let resumeExchange;
      setGitHubIdentity(`github-used-${globalThis.crypto.randomUUID()}@example.com`);
      cy.intercept('POST', '**/api/auth/github/exchange', request => new Cypress.Promise(resolve => {
        ticket = request.body.ticket;
        resumeExchange = resolve;
      })).as('githubExchange');

      cy.visit(path);
      startGitHubSignIn().its('response.statusCode').should('eq', 302);
      cy.wrap(null).should(() => expect(resumeExchange).to.be.a('function'));
      cy.then(() => cy.request({method: 'POST', url: exchangeUrl, body: {ticket}, log: false}))
        .then(({body}) => {
          trackAccount(body.accessToken);
          resumeExchange();
        });

      cy.wait('@githubExchange').its('response.statusCode').should('eq', 401);
      cy.get('[data-cy="auth-request-error"]').should('contain.text', 'Start GitHub sign-in again');
      cy.location('hash').should('eq', '');
      boardFixture.signIn();
      cy.location('pathname').should('eq', path);
      cy.get('[data-cy="board-settings-title"]').should('have.value', board.title);
    });
  });

  it('gates board routes and shows a missing board after signing in without access', () => {
    const email = `account-${globalThis.crypto.randomUUID()}@example.com`;
    const path = `/boards/${board.id}`;
    cy.intercept('GET', '**/api/boards').as('boards');
    cy.intercept('GET', `**/api/boards/${board.id}/views`).as('privateViews');
    observeRegistration(trackAccount).as('register');

    cy.visit(path);
    cy.location('pathname').should('eq', '/login');
    cy.get('@boards.all').should('have.length', 0);
    cy.get('[data-cy="auth-switch-mode"]').click();
    cy.location('pathname').should('eq', '/register');
    submitCredentials(email, password);
    cy.wait('@register').then(({request, response}) => {
      expect(request.headers).not.to.have.property('authorization');
      expect(response.statusCode).to.equal(201);
    });
    cy.get('@boards.all').should(interceptions => {
      const completed = interceptions.find(({response}) => response?.statusCode === 200);
      expect(completed?.request.headers.authorization).to.equal(`Bearer ${accountTokens[0]}`);
      expect(completed?.response.body).to.deep.equal([]);
    });
    cy.location('pathname').should('eq', path);
    cy.contains('[role="alert"]', 'Board not found.').should('be.visible');
    cy.get('@privateViews.all').should('have.length', 0);
  });

  it('requires sign-in when revisiting a protected page after sign-out', () => {
    const path = `/boards/${board.id}/settings`;
    boardFixture.visit(path);
    cy.get('[data-cy="board-settings-title"]').should('have.value', board.title);
    cy.get('[data-cy="sign-out"]').click();
    cy.location('pathname').should('eq', '/login');
    cy.visit(path);
    cy.location('pathname').should('eq', '/login');
    cy.get('[data-cy="board-settings-title"]').should('not.exist');
  });

  it('stays signed in after reload and signs out at the original expiry', () => {
    const path = `/boards/${board.id}/settings`;
    const signedInAt = Date.now();
    const clockFunctions = ['Date', 'setTimeout', 'clearTimeout'];
    cy.clock(signedInAt, clockFunctions);
    cy.intercept('POST', '**/api/auth/login').as('login');
    boardFixture.visit(path);
    cy.get('[data-cy="board-settings-title"]').should('have.value', board.title);

    cy.wait('@login').its('response.body.expiresInSeconds').then(seconds => {
      const duration = seconds * 1000;
      const elapsed = Math.floor(duration / 2);
      cy.clock().invoke('restore');
      cy.clock(signedInAt + elapsed, clockFunctions);
      cy.reload();
      cy.location('pathname').should('eq', path);
      cy.get('[data-cy="board-settings-title"]').should('have.value', board.title);
      cy.get('@login.all').should('have.length', 1);

      cy.tick(duration - elapsed - 1);
      cy.location('pathname').should('eq', path);
      cy.tick(1);
      cy.location('pathname').should('eq', '/login');
    });
  });

  it('redirects to login when a protected API request rejects the token', () => {
    const path = `/boards/${board.id}`;
    cy.intercept('POST', '**/api/auth/login', request => {
      request.continue(response => {
        expect(response.statusCode).to.equal(200);
        response.body.accessToken = 'invalid-token';
      });
    });
    cy.intercept('GET', '**/api/boards').as('rejectedBoards');

    cy.visit(path);
    boardFixture.signIn();
    cy.get('@rejectedBoards.all').should(interceptions => {
      const rejected = interceptions.find(({response}) => response?.statusCode === 401);
      expect(rejected?.request.headers.authorization).to.equal('Bearer invalid-token');
    });
    cy.location('pathname').should('eq', '/login');
    cy.get('[data-cy="account-email"]').should('not.exist');
  });

  it('redirects to login when the session expires without another request', () => {
    cy.clock(Date.now(), ['Date', 'setTimeout', 'clearTimeout']);
    cy.intercept('POST', '**/api/auth/login').as('login');
    boardFixture.visit(`/boards/${board.id}`);
    cy.wait('@login').its('response.body.expiresInSeconds').then(seconds => {
      cy.tick(seconds * 1000);
    });
    cy.location('pathname').should('eq', '/login');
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

  it('shows invalid credentials on the login form', () => {
    cy.intercept({method: 'POST', pathname: '/api/auth/login'}).as('login');
    cy.visit('/login');
    submitCredentials(`unknown-${globalThis.crypto.randomUUID()}@example.com`, password);
    cy.wait('@login').its('response.statusCode').should('eq', 401);
    cy.get('[data-cy="auth-request-error"]').should('contain.text', 'Invalid email or password');
    cy.location('pathname').should('eq', '/login');
  });

  it('keeps board actions and sign-out accessible on a narrow screen', () => {
    cy.viewport(320, 640);
    boardFixture.visit(`/boards/${board.id}`);
    cy.get('[data-cy="add-board"]').should('be.enabled').then(($button) => {
      expect($button[0].getBoundingClientRect().right).to.be.at.most(320);
    });
    cy.get('[data-cy="sign-out"]').click();
    cy.location('pathname').should('eq', '/login');
  });
});
