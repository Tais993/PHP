import {deleteAccount, registerAccount, submitCredentials} from '../support/account-fixtures.js';
import {createBoardFixture} from '../support/board-fixtures.js';

describe('Board collaborators', () => {
    const fixture = createBoardFixture('Collaborator test board');
    const password = 'a Cypress test password';
    let board;
    let email;
    let collaborator;
    let anotherCollaborator;

    beforeEach(() => {
        collaborator = undefined;
        anotherCollaborator = undefined;
        email = `collaborator-${globalThis.crypto.randomUUID()}@example.com`;
        fixture.create().then(created => { board = created; });
        registerAccount(email, password).then(registered => { collaborator = registered; });
    });

    afterEach(() => {
        fixture.remove();
        if (collaborator) deleteAccount(collaborator.accessToken);
        if (anotherCollaborator) deleteAccount(anotherCollaborator.accessToken);
    });

    function settingsPath() {
        return `/boards/${board.id}/settings`;
    }

    function membersPath() {
        return `/boards/${board.id}/members`;
    }

    function roleControl(memberEmail) {
        return `[aria-label="Role for ${memberEmail}"]`;
    }

    function holdNextRosterLoad(response) {
        let release;
        const held = new Cypress.Promise(resolve => { release = resolve; });
        cy.intercept('GET', `**${membersPath()}`, request =>
            held.then(() => {
                if (response) request.reply(response);
                else request.continue();
            }),
        );
        return () => cy.then(() => { release(); });
    }

    it('shows the roster and lets an Owner add, promote, and remove a collaborator', () => {
        const anotherEmail = `collaborator-${globalThis.crypto.randomUUID()}@example.com`;
        registerAccount(anotherEmail, password).then(registered => { anotherCollaborator = registered; });
        fixture.visit(settingsPath());
        cy.contains('li', '(you)').should('contain.text', 'Owner');

        cy.get('input[type="email"]').type(email);
        cy.contains('button', 'Add collaborator').click();
        cy.get(roleControl(email)).should('have.value', 'VIEWER');
        const finishPromotionRefresh = holdNextRosterLoad();
        cy.get(roleControl(email)).select('EDITOR');
        cy.contains('[role="status"]', 'Refreshing collaborators...').should('be.visible');
        fixture.request('POST', membersPath(), {email: anotherEmail, role: 'VIEWER'});
        finishPromotionRefresh();
        cy.get(roleControl(anotherEmail)).should('have.value', 'VIEWER');

        cy.get(roleControl(email)).should('have.value', 'EDITOR').and('be.enabled').select('OWNER');
        cy.get(roleControl(email)).should('have.value', 'OWNER').and('be.enabled');
        fixture.request('GET', membersPath()).its('body').should('deep.include', {
            accountId: collaborator.account.id, email, role: 'OWNER',
        });

        const finishRemovalRefresh = holdNextRosterLoad();
        cy.get(`button[aria-label="Remove ${email}"]`).click();
        cy.contains('button', 'Remove access').click();
        cy.contains('[role="status"]', 'Refreshing collaborators...').should('be.visible');
        cy.then(() => fixture.request('PATCH', `${membersPath()}/${anotherCollaborator.account.id}`, {role: 'EDITOR'}));
        finishRemovalRefresh();
        cy.contains('li', email).should('not.exist');
        cy.get(roleControl(anotherEmail)).should('have.value', 'EDITOR');
        fixture.request('GET', membersPath()).its('body').should('have.length', 2);
    });

    it('shows loading and an explicit empty roster', () => {
        const finishLoad = holdNextRosterLoad({body: []});
        fixture.visit(settingsPath());
        cy.contains('[role="status"]', 'Loading collaborators...').should('be.visible');
        finishLoad();
        cy.contains('No collaborators yet.').should('be.visible');
        cy.get('[aria-label="Add collaborator"]').should('not.exist');
    });

    it('shows load and mutation errors and lets the Owner retry', () => {
        let unavailable = true;
        cy.intercept('GET', `**${membersPath()}`, request => {
            if (unavailable) request.reply({statusCode: 503});
            else request.continue();
        });
        fixture.visit(settingsPath());
        cy.contains('[role="alert"]', 'Could not load collaborators.').should('be.visible');
        cy.then(() => { unavailable = false; });
        cy.contains('button', 'Retry').click();
        cy.contains('[role="alert"]', 'Could not load collaborators.').should('not.exist');
        cy.get('input[type="email"]').type('unknown@example.com');
        cy.contains('button', 'Add collaborator').click();
        cy.contains('[role="alert"]', 'No account found for that email').should('be.visible');
        cy.get('input[type="email"]').should('have.value', 'unknown@example.com').clear().type(email);
        cy.contains('button', 'Add collaborator').click();
        cy.get(roleControl(email)).should('have.value', 'VIEWER');
    });

    it('keeps the previous roster and conflict message visible when the refresh fails', () => {
        const conflict = 'The board must have at least one Owner';
        fixture.request('POST', membersPath(), {email, role: 'OWNER'});
        fixture.visit(settingsPath());
        cy.get(roleControl(email)).should('have.value', 'OWNER');

        cy.intercept('PATCH', `**${membersPath()}/*`, {statusCode: 409, body: {detail: conflict}});
        cy.intercept({method: 'GET', url: `**${membersPath()}`, times: 1}, {statusCode: 503});
        cy.get(roleControl(email)).select('VIEWER');
        cy.contains('[role="alert"]', conflict).should('be.visible');
        cy.contains('[role="alert"]', 'Could not load collaborators.').should('be.visible');
        cy.contains('li', email).should('be.visible');
        cy.get(roleControl(email)).should('have.value', 'OWNER').and('be.disabled');

        cy.intercept('GET', `**${membersPath()}`, request => {
            request.continue(response => {
                response.body = response.body.map(member =>
                    member.email === email ? member : {...member, role: 'EDITOR'});
            });
        });
        cy.contains('button', 'Retry').click();
        cy.contains('li', '(you)').should('contain.text', 'Editor');
        cy.get(roleControl(email)).should('not.exist');
        cy.contains('[role="alert"]', 'Could not load collaborators.').should('not.exist');
        cy.contains('[role="alert"]', conflict).should('be.visible');
    });

    it('keeps the roster visible while reconciling an unconfirmed role change', () => {
        fixture.request('POST', membersPath(), {email, role: 'OWNER'});
        fixture.visit(settingsPath());
        cy.get(roleControl(email)).should('have.value', 'OWNER');

        cy.intercept('PATCH', `**${membersPath()}/*`, {forceNetworkError: true});
        const finishRefresh = holdNextRosterLoad();
        cy.get(roleControl(email)).select('EDITOR');
        cy.contains('[role="status"]', 'Refreshing collaborators...').should('be.visible');
        cy.get(roleControl(email)).should('have.value', 'OWNER').and('be.disabled');
        cy.contains('[role="alert"]', 'Could not confirm the collaborator change.').should('be.visible');
        fixture.request('PATCH', `${membersPath()}/${collaborator.account.id}`, {role: 'EDITOR'});
        finishRefresh();
        cy.get(roleControl(email)).should('have.value', 'EDITOR').and('be.enabled');
    });

    it('shows Editors the roster without collaborator management controls', () => {
        fixture.request('POST', membersPath(), {email, role: 'EDITOR'});
        cy.visit(settingsPath());
        submitCredentials(email, password);
        cy.contains('li', email).should('contain.text', 'Editor');
        cy.contains('li', 'Owner').should('be.visible');
        cy.get('[aria-label="Add collaborator"]').should('not.exist');
        cy.get('[aria-label^="Role for "]').should('not.exist');
        cy.get('button[aria-label^="Remove "]').should('not.exist');
    });

    it('shows Viewers the roster, board, and tasks with read-only controls', () => {
        fixture.request('POST', membersPath(), {email, role: 'VIEWER'});
        fixture.createTask(board.id, 'Readable task');
        cy.visit(settingsPath());
        submitCredentials(email, password);
        cy.contains('li', email).should('contain.text', 'Viewer');
        cy.contains('li', 'Owner').should('be.visible');
        cy.contains('button', 'Add collaborator').should('not.exist');
        cy.get('[aria-label^="Role for "]').should('not.exist');
        cy.get('button[aria-label^="Remove "]').should('not.exist');
        cy.contains('button', 'Save changes').should('not.exist');
        cy.get('[data-cy="add-status"]').should('not.exist');

        cy.get('[data-cy="back-to-board"]').click();
        cy.get('[data-cy="add-task"]').should('not.exist');
        cy.contains('[data-cy="task-card"]', 'Readable task').should('have.attr', 'draggable', 'false')
            .contains('button', 'Open task').click();
        cy.location('pathname').should('match', /\/tasks\/\d+$/);
        cy.get('[data-cy="task-detail-title"]').should('have.text', 'Readable task');
        cy.get('[data-cy="edit-task-title"]').should('not.exist');
        cy.get('[data-cy="task-status"]').should('be.disabled');
    });
});
