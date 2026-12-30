import {deleteAccount, newAccountName, registerAccount, setGitHubIdentity, submitCredentials} from '../support/account-fixtures.js';
import {createBoardFixture} from '../support/board-fixtures.js';

describe('Account settings', () => {
    const password = 'a Cypress test password';
    const board = createBoardFixture('Settings test board');
    const accountTokens = [];

    afterEach(() => {
        board.remove();
        return cy.wrap(accountTokens.splice(0), {log: false}).each(deleteAccount);
    });

    function createAccount(email, name) {
        return registerAccount(email, password, name).then(session => {
            accountTokens.push(session.accessToken);
        });
    }

    function visitSettings(email) {
        cy.visit('/account/settings');
        submitCredentials(email, password);
        cy.location('pathname').should('eq', '/account/settings');
    }

    function linkGitHub() {
        cy.contains('button', 'Link GitHub').click();
    }

    it('requires sign-in before requesting account settings', () => {
        cy.intercept('GET', '**/api/account').as('account');
        cy.visit('/account/settings');
        cy.location('pathname').should('eq', '/login');
        cy.get('@account.all').should('have.length', 0);
    });

    it('opens settings from a board and recovers from an email conflict', () => {
        const takenEmail = `taken-${globalThis.crypto.randomUUID()}@example.com`;
        const newEmail = `updated-${globalThis.crypto.randomUUID()}@example.com`;
        createAccount(takenEmail);
        cy.intercept('GET', '**/api/account').as('account');
        cy.intercept('PATCH', '**/api/account').as('saveEmail');

        board.create().then(({id}) => {
            board.visit(`/boards/${id}`);
            cy.contains('a', 'Account Settings').filter(':visible').click();
            cy.wait('@account').its('response.statusCode').should('eq', 200);

            cy.get('input[name="email"]').clear().type('bad-email');
            cy.contains('button', 'Save changes').click();
            cy.contains('Email must be a valid email address').should('be.visible');
            cy.get('@saveEmail.all').should('have.length', 0);

            cy.get('input[name="email"]').clear().type(takenEmail);
            cy.contains('button', 'Save changes').click();
            cy.wait('@saveEmail').should(({response}) => {
                expect(response.statusCode).to.equal(409);
                expect(response.body.field).to.equal('email');
            });
            cy.contains('An account with this email already exists').should('be.visible');
            cy.get('input[name="email"]').should('have.value', takenEmail);

            cy.get('input[name="email"]').clear().type(newEmail.toUpperCase());
            cy.contains('button', 'Save changes').click();
            cy.wait('@saveEmail').should(({request, response}) => {
                expect(request.body).to.deep.equal({email: newEmail});
                expect(response.statusCode).to.equal(200);
            });
            cy.contains('[role="status"]', 'Email saved.').should('be.visible');
            cy.get('[data-cy="account-email"]').should('have.text', newEmail);
            cy.contains('a', 'Back to board').click();
            cy.location('pathname').should('eq', `/boards/${id}`);

            cy.visit('/account/settings');
            cy.get('input[name="email"]').should('have.value', newEmail);
        });
    });

    it('recovers from a handle conflict and preserves the email draft and GitHub connection', () => {
        const email = `owner-${globalThis.crypto.randomUUID()}@example.com`;
        const taken = newAccountName();
        const suffix = newAccountName().slice(0, 26);
        const originalName = `owner-${suffix}`;
        const name = `Owner-${suffix}`;
        createAccount(email, originalName);
        createAccount(`taken-${globalThis.crypto.randomUUID()}@example.com`, taken);
        setGitHubIdentity(email);
        visitSettings(email);
        linkGitHub();
        cy.contains('Connected as @octocat').should('be.visible');
        cy.intercept('PATCH', '**/api/account').as('saveHandle');

        cy.get('input[name="name"]').should('have.value', originalName).clear().type('Own_er');
        cy.contains('button', 'Save handle').click();
        cy.get('input[name="name"]').should('have.attr', 'aria-invalid', 'true');
        cy.contains('Handle must be 3–32 ASCII letters').should('be.visible');
        cy.get('@saveHandle.all').should('have.length', 0);

        cy.get('input[name="name"]').clear().type(taken);
        cy.contains('button', 'Save handle').click();
        cy.wait('@saveHandle').should(({request, response}) => {
            expect(request.body).to.deep.equal({name: taken});
            expect(response.statusCode).to.equal(409);
            expect(response.body.field).to.equal('name');
        });
        cy.contains('An account with this handle already exists').should('be.visible');
        cy.get('input[name="name"]').should('have.value', taken);

        cy.get('input[name="email"]').clear().type('unsaved@example.com');
        cy.get('input[name="name"]').clear().type(name);
        cy.contains('button', 'Save handle').click();
        cy.wait('@saveHandle').should(({request, response}) => {
            expect(request.body).to.deep.equal({name});
            expect(response.statusCode).to.equal(200);
        });
        cy.contains('[role="status"]', 'Handle saved.').should('be.visible');
        cy.get('input[name="email"]').should('have.value', 'unsaved@example.com');

        cy.reload();
        cy.get('input[name="name"]').should('have.value', name);
        cy.get('input[name="email"]').should('have.value', email);
        cy.contains('Connected as @octocat').should('be.visible');
    });

    it('keeps account settings accessible at a narrow viewport', () => {
        cy.viewport(320, 640);
        board.create().then(({id}) => board.visit(`/boards/${id}`));
        cy.get('[aria-label="Account Settings"]').should('be.visible').click();
        cy.get('input[name="email"]').should('be.visible');
        cy.contains('a', 'Back to board').should('be.visible');
        cy.document().its('documentElement.scrollWidth').should('be.at.most', 320);
    });

    it('links and unlinks the GitHub identity through account settings', () => {
        const email = `link-${globalThis.crypto.randomUUID()}@example.com`;
        createAccount(email);
        setGitHubIdentity(email);
        cy.intercept('POST', '**/api/account/github/link').as('startLink');
        cy.intercept('DELETE', '**/api/account/github').as('unlink');

        visitSettings(email);
        linkGitHub();
        cy.wait('@startLink').its('response.statusCode').should('eq', 200);
        cy.contains('Connected as @octocat').should('be.visible');
        cy.contains('[role="status"]', 'GitHub linked.').should('be.visible');
        cy.location('hash').should('eq', '');

        cy.contains('button', 'Unlink GitHub').click();
        cy.wait('@unlink').its('response.statusCode').should('eq', 204);
        cy.contains('[role="status"]', 'GitHub unlinked.').should('be.visible');
        cy.reload();
        cy.contains('Not connected').should('be.visible');
        cy.contains('button', 'Link GitHub').should('be.enabled');
    });

    it('shows a real conflict when another account has linked the GitHub identity', () => {
        const ownerEmail = `linked-${globalThis.crypto.randomUUID()}@example.com`;
        const otherEmail = `other-${globalThis.crypto.randomUUID()}@example.com`;
        createAccount(ownerEmail);
        createAccount(otherEmail);
        setGitHubIdentity(ownerEmail);
        cy.intercept({method: 'GET', pathname: '/api/login/oauth2/code/github'}).as('linkCallback');

        visitSettings(ownerEmail);
        linkGitHub();
        cy.wait('@linkCallback').its('response.headers.location').should('include', '#github=linked');
        cy.contains('Connected as @octocat').should('be.visible');
        cy.get('[data-cy="sign-out"]').click();
        cy.location('pathname').should('eq', '/login');
        cy.clearCookies({log: false});

        visitSettings(otherEmail);
        cy.get('input[name="email"]').should('have.value', otherEmail);
        linkGitHub();
        cy.wait('@linkCallback').its('response.headers.location').should('include', '#error=github_identity_conflict');
        cy.contains('[role="alert"]', 'This GitHub identity is already linked to an account.').should('be.visible');
        cy.contains('button', 'Link GitHub').should('be.enabled');
    });
});
