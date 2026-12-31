import {randomUUID} from 'node:crypto';
import {createServer} from 'node:http';

const loopbackAddresses = new Map([
    ['localhost', '127.0.0.1'],
    ['127.0.0.1', '127.0.0.1'],
    ['[::1]', '::1'],
]);

function json(response, status, body) {
    response.writeHead(status, {'Content-Type': 'application/json'});
    response.end(JSON.stringify(body));
}

export async function startGitHubProvider(on, apiBaseUrl, port) {
    const hostname = new URL(apiBaseUrl).hostname;
    const address = loopbackAddresses.get(hostname);
    if (!address) {
        throw new Error('The Cypress GitHub provider requires a loopback API hostname.');
    }

    const callback = `${apiBaseUrl}${process.env.GITHUB_OAUTH_CALLBACK_PATH ?? '/login/oauth2/code/github'}`;
    const codes = new Map();
    const tokens = new Map();
    let subject = Date.now();
    let outcome;

    on('task', {
        gitHubIdentity({email, login}) {
            outcome = {id: ++subject, email, login};
            return null;
        },
        cancelGitHubSignIn() {
            outcome = 'cancelled';
            return null;
        },
    });

    const server = createServer(async (request, response) => {
        const url = new URL(request.url, 'http://localhost');
        if (request.method === 'GET' && url.pathname === '/authorize') {
            const state = url.searchParams.get('state');
            if (!outcome || !state || url.searchParams.get('redirect_uri') !== callback) {
                return json(response, 400, {error: 'invalid_request'});
            }

            const destination = new URL(callback);
            destination.searchParams.set('state', state);
            if (outcome === 'cancelled') {
                destination.searchParams.set('error', 'access_denied');
            } else {
                const code = randomUUID();
                codes.set(code, outcome);
                destination.searchParams.set('code', code);
            }
            response.writeHead(302, {Location: destination.href});
            return response.end();
        }

        if (request.method === 'POST' && url.pathname === '/token') {
            request.setEncoding('utf8');
            let body = '';
            for await (const chunk of request) {
                body += chunk;
            }
            const code = new URLSearchParams(body).get('code');
            const identity = codes.get(code);
            if (!identity) {
                return json(response, 400, {error: 'invalid_grant'});
            }
            codes.delete(code);
            const token = randomUUID();
            tokens.set(token, identity);
            return json(response, 200, {access_token: token, token_type: 'bearer', scope: 'user:email'});
        }

        const authorization = request.headers.authorization;
        const identity = authorization?.startsWith('Bearer ') && tokens.get(authorization.slice(7));
        if (request.method === 'GET' && identity && url.pathname === '/user') {
            return json(response, 200, {id: identity.id, login: identity.login});
        }
        if (request.method === 'GET' && identity && url.pathname === '/user/emails') {
            return json(response, 200, [{email: identity.email, verified: true, primary: true}]);
        }
        return json(response, 404, {error: 'not_found'});
    });

    await new Promise((resolve, reject) => {
        server.once('error', reject);
        server.listen(port, address, resolve);
    });
    server.unref();
}
