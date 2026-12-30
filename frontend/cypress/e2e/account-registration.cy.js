import {deleteAccount, newAccountName, observeRegistration, registerAccount, submitCredentials} from '../support/account-fixtures.js';

describe('Account handle registration', () => {
    const password = 'a Cypress test password';
    const accountTokens = [];

    afterEach(() => cy.wrap(accountTokens.splice(0), {log: false}).each(deleteAccount));

    it('requires a valid handle and recovers from a handle conflict', () => {
        const email = `register-${globalThis.crypto.randomUUID()}@example.com`;
        const taken = `taken-${newAccountName().slice(0, 26)}`;
        const available = `Available-${newAccountName().slice(0, 22)}`;
        registerAccount(`taken-${globalThis.crypto.randomUUID()}@example.com`, password, taken)
            .then(session => { accountTokens.push(session.accessToken); });
        observeRegistration(token => accountTokens.push(token)).as('register');

        cy.visit('/register');
        cy.get('[data-cy="auth-email"]').type(email);
        cy.get('[data-cy="auth-password"]').type(password, {log: false});
        cy.get('[data-cy="auth-submit"]').click();
        cy.get('[data-cy="auth-name-error"]').should('have.text', 'Handle is required');
        cy.get('[data-cy="auth-name"]').type('Ad_a');
        cy.get('[data-cy="auth-submit"]').click();
        cy.get('[data-cy="auth-name-error"]').should('contain.text', '3–32 ASCII letters');
        cy.get('@register.all').should('have.length', 0);

        cy.get('[data-cy="auth-name"]').clear().type(taken.toUpperCase());
        cy.get('[data-cy="auth-submit"]').click();
        cy.wait('@register').should(({request, response}) => {
            expect(request.body.name).to.equal(taken.toUpperCase());
            expect(response.statusCode).to.equal(409);
            expect(response.body.field).to.equal('name');
        });
        cy.get('[data-cy="auth-name-error"]').should('contain.text', 'already exists');

        cy.get('[data-cy="auth-name"]').clear().type(available);
        cy.get('[data-cy="auth-submit"]').click();
        cy.wait('@register').should(({request, response}) => {
            expect(request.body.name).to.equal(available);
            expect(response.statusCode).to.equal(201);
        });
        cy.location('pathname').should('eq', '/');
        cy.visit('/account/settings');
        cy.get('input[name="name"]').should('have.value', available);
        cy.get('input[name="email"]').should('have.value', email);
    });

    it('sends only email and password when signing in', () => {
        const email = `login-${globalThis.crypto.randomUUID()}@example.com`;
        registerAccount(email, password).then(session => { accountTokens.push(session.accessToken); });
        cy.intercept('POST', '**/api/auth/login').as('login');

        cy.visit('/login');
        cy.get('[data-cy="auth-name"]').should('not.exist');
        submitCredentials(email, password);
        cy.wait('@login').should(({request, response}) => {
            expect(Object.keys(request.body)).to.have.members(['email', 'password']);
            expect(response.statusCode).to.equal(200);
        });
        cy.location('pathname').should('eq', '/');
    });
});
