import fs from 'node:fs';
import path from 'node:path';
import { StrictMode, useContext } from 'react';
import { act, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import axios, { AxiosError } from 'axios';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import API from '../axios';
import App from '../App';
import AppContext, { AppProvider } from '../Context/Context';

const keycloakState = vi.hoisted(() => ({
  authenticated: false,
  token: null,
  tokenParsed: null,
  init: vi.fn(),
  login: vi.fn(),
  logout: vi.fn(),
  updateToken: vi.fn(),
}));

const KeycloakConstructorMock = vi.hoisted(() => vi.fn(() => keycloakState));

vi.mock('keycloak-js', () => ({
  default: KeycloakConstructorMock,
}));

function createKeycloakJwt(payload) {
  const encode = (obj) => Buffer.from(JSON.stringify(obj)).toString('base64url');
  return `${encode({ alg: 'RS256', typ: 'JWT' })}.${encode(payload)}.fake-signature`;
}

function buildTokenParsed({
  sub = 'kc-user-1',
  email = 'user@example.com',
  name = 'Alice Buyer',
  roles = ['USER'],
} = {}) {
  return {
    sub,
    email,
    name,
    preferred_username: email,
    realm_access: { roles },
    iat: Math.floor(Date.now() / 1000) - 30,
    exp: Math.floor(Date.now() / 1000) + 300,
  };
}

function signInMockKeycloak(opts = {}) {
  const parsed = buildTokenParsed(opts);
  const token = createKeycloakJwt(parsed);
  keycloakState.authenticated = true;
  keycloakState.token = token;
  keycloakState.tokenParsed = parsed;
  keycloakState.init.mockResolvedValue(true);
  return { token, parsed };
}

function signOutMockKeycloak() {
  keycloakState.authenticated = false;
  keycloakState.token = null;
  keycloakState.tokenParsed = null;
  keycloakState.init.mockResolvedValue(false);
}

function makeAxiosError(status, data, config) {
  return new AxiosError(
    data?.message || `Request failed with status code ${status}`,
    String(status),
    config,
    null,
    { status, statusText: String(status), data, headers: {}, config }
  );
}

const sampleProducts = [
  {
    id: 1,
    name: 'iPhone 16 Pro',
    description: 'Flagship Apple smartphone',
    brand: 'Apple',
    price: 119900,
    category: 'Mobile',
    releaseDate: '2024-09-20T00:00:00.000Z',
    productAvailable: true,
    stockQuantity: 2,
    imageName: 'product_1.png',
    imageType: 'image/png',
  },
];

function collectJsxFiles(dir) {
  const results = [];
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const fullPath = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      results.push(...collectJsxFiles(fullPath));
    } else if (entry.name.endsWith('.js') || entry.name.endsWith('.jsx')) {
      results.push(fullPath);
    }
  }
  return results;
}

describe('Phase 4 Frontend Keycloak Auth, Authorization & Checkout', () => {
  let adapterMock;

  beforeEach(async () => {
    window.history.pushState({}, '', '/');
    localStorage.clear();
    sessionStorage.clear();

    signOutMockKeycloak();
    keycloakState.init.mockReset();
    keycloakState.init.mockResolvedValue(false);
    keycloakState.login.mockReset();
    keycloakState.logout.mockReset();
    keycloakState.updateToken.mockReset();
    keycloakState.updateToken.mockResolvedValue(false);
    KeycloakConstructorMock.mockClear();

    // Reset singleton init state across tests when src/keycloak.js exists
    const keycloakModules = import.meta.glob('../keycloak.js');
    if (keycloakModules['../keycloak.js']) {
      const kcModule = await keycloakModules['../keycloak.js']();
      if (typeof kcModule.__resetKeycloakForTests === 'function') {
        kcModule.__resetKeycloakForTests();
      }
    }

    adapterMock = vi.fn(async (config) => {
      const url = config.url || '';
      const method = (config.method || 'get').toLowerCase();

      if (method === 'get' && url === '/products') {
        return { status: 200, data: sampleProducts, headers: {}, config };
      }
      if (method === 'get' && url.match(/^\/product\/\d+\/image$/)) {
        return { status: 200, data: new Blob(['png'], { type: 'image/png' }), headers: {}, config };
      }
      if (method === 'get' && url.match(/^\/product\/\d+$/)) {
        return { status: 200, data: sampleProducts[0], headers: {}, config };
      }
      if (method === 'get' && url === '/me') {
        return {
          status: 200,
          data: {
            id: 10,
            sub: keycloakState.tokenParsed?.sub || 'kc-user-1',
            email: keycloakState.tokenParsed?.email || 'user@example.com',
            displayName: keycloakState.tokenParsed?.name || 'Alice Buyer',
          },
          headers: {},
          config,
        };
      }
      if (method === 'post' && url === '/checkout') {
        return {
          status: 200,
          data: { totalAmount: 239800, items: [] },
          headers: {},
          config,
        };
      }

      return Promise.reject(makeAxiosError(404, { message: `Unhandled ${method} ${url}` }, config));
    });

    API.defaults.adapter = adapterMock;
    axios.defaults.adapter = (config) =>
      Promise.reject(new Error(`Unexpected direct axios call: ${config?.url}`));
  });

  it('uses shared axios instance in all components/contexts without hardcoded http://localhost URLs', () => {
    const srcRoot = path.resolve(process.cwd(), 'src');
    const files = [
      ...collectJsxFiles(path.join(srcRoot, 'components')),
      ...collectJsxFiles(path.join(srcRoot, 'Context')),
    ];

    for (const file of files) {
      const content = fs.readFileSync(file, 'utf8');
      expect(content, `${path.basename(file)} should not import axios directly`).not.toMatch(
        /import\s+axios\s+from\s+['"]axios['"]/
      );
      expect(content, `${path.basename(file)} should not hardcode http://localhost`).not.toMatch(
        /http:\/\/localhost/
      );
    }
  });

  it('initializes keycloak-js once under StrictMode with S256 check-sso and shows loading without Login flash', async () => {
    let resolveInit;
    keycloakState.init.mockImplementation(
      () =>
        new Promise((resolve) => {
          resolveInit = resolve;
        })
    );

    render(
      <StrictMode>
        <App />
      </StrictMode>
    );

    expect(keycloakState.init).toHaveBeenCalledTimes(1);
    expect(keycloakState.init).toHaveBeenCalledWith(
      expect.objectContaining({
        onLoad: 'check-sso',
        pkceMethod: 'S256',
        checkLoginIframe: false,
        silentCheckSsoRedirectUri: `${window.location.origin}/silent-check-sso.html`,
        silentCheckSsoFallback: true,
      })
    );
    expect(screen.queryByRole('button', { name: /login/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('link', { name: /login/i })).not.toBeInTheDocument();
    expect(screen.getByRole('status')).toBeInTheDocument();

    await act(async () => {
      resolveInit(false);
    });

    expect(await screen.findByRole('button', { name: /login/i })).toBeInTheDocument();
    expect(keycloakState.login).not.toHaveBeenCalled();
  });

  it('starts Keycloak login when clicking the Login button', async () => {
    const user = userEvent.setup();
    render(<App />);

    const loginBtn = await screen.findByRole('button', { name: /^login$/i });
    await user.click(loginBtn);

    expect(keycloakState.login).toHaveBeenCalledTimes(1);
  });

  it('calls GET /api/me once after login, shows user name and Logout, and never stores tokens in Web Storage', async () => {
    signInMockKeycloak({
      sub: 'kc-alice-sub',
      email: 'alice@example.com',
      name: 'Alice Buyer',
      roles: ['USER'],
    });

    render(
      <StrictMode>
        <App />
      </StrictMode>
    );

    expect(await screen.findByText('Alice Buyer')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /logout/i })).toBeInTheDocument();

    const meCalls = adapterMock.mock.calls.filter(
      ([cfg]) => cfg.url === '/me' && cfg.method === 'get'
    );
    expect(meCalls).toHaveLength(1);

    expect(localStorage.getItem('token')).toBeNull();
    expect(localStorage.getItem('user')).toBeNull();
    expect(sessionStorage.getItem('token')).toBeNull();
    expect(sessionStorage.length).toBe(0);
  });

  it('logs out via Keycloak redirecting to home page and keeps cart items', async () => {
    const user = userEvent.setup();
    signInMockKeycloak();
    localStorage.setItem('cart', JSON.stringify([{ ...sampleProducts[0], quantity: 1 }]));

    render(<App />);

    const logoutBtn = await screen.findByRole('button', { name: /logout/i });
    await user.click(logoutBtn);

    expect(keycloakState.logout).toHaveBeenCalledWith(
      expect.objectContaining({
        redirectUri: `${window.location.origin}/`,
      })
    );
    expect(JSON.parse(localStorage.getItem('cart'))).toHaveLength(1);
  });

  it('refreshes token via updateToken before requests and attaches Bearer header', async () => {
    const { token: initialToken } = signInMockKeycloak();
    const refreshedParsed = {
      ...buildTokenParsed({ sub: 'kc-user-1', name: 'Alice Buyer' }),
      exp: Math.floor(Date.now() / 1000) + 600,
    };
    const refreshedToken = createKeycloakJwt(refreshedParsed);

    render(<App />);
    await screen.findByText('Alice Buyer');

    adapterMock.mockClear();
    keycloakState.updateToken.mockClear();
    keycloakState.updateToken.mockImplementationOnce(async () => {
      keycloakState.token = refreshedToken;
      keycloakState.tokenParsed = refreshedParsed;
      return true;
    });

    await API.get('/products');

    expect(keycloakState.updateToken).toHaveBeenCalledTimes(1);
    const callConfig = adapterMock.mock.calls.at(-1)[0];
    const authHeader =
      callConfig.headers?.get?.('Authorization') ?? callConfig.headers?.Authorization;
    expect(authHeader).toBe(`Bearer ${refreshedToken}`);
    expect(authHeader).not.toBe(`Bearer ${initialToken}`);
  });

  it('triggers Keycloak login on 401 when token was not just refreshed', async () => {
    signInMockKeycloak();
    keycloakState.updateToken.mockResolvedValue(false);

    adapterMock.mockImplementation(async (config) => {
      if (config.url === '/checkout' && config.method === 'post') {
        return Promise.reject(makeAxiosError(401, { message: 'Authentication is required' }, config));
      }
      if (config.url === '/me') {
        return { status: 200, data: { id: 10, sub: 'kc-user-1', email: 'user@example.com', displayName: 'Alice Buyer' }, headers: {}, config };
      }
      if (config.url === '/products') {
        return { status: 200, data: sampleProducts, headers: {}, config };
      }
      return { status: 200, data: new Blob(['png'], { type: 'image/png' }), headers: {}, config };
    });

    render(<App />);
    await screen.findByText('Alice Buyer');

    await expect(API.post('/checkout', [])).rejects.toThrow();

    await waitFor(() => {
      expect(keycloakState.login).toHaveBeenCalledTimes(1);
    });
  });

  it('shows session-problem banner with login button instead of auto-redirecting if 401 occurs right after refresh', async () => {
    const user = userEvent.setup();
    signInMockKeycloak();
    const refreshedToken = createKeycloakJwt(buildTokenParsed());
    keycloakState.updateToken.mockImplementation(async () => {
      keycloakState.token = refreshedToken;
      return true;
    });

    adapterMock.mockImplementation(async (config) => {
      if (config.url === '/checkout' && config.method === 'post') {
        return Promise.reject(makeAxiosError(401, { message: 'Invalid token' }, config));
      }
      if (config.url === '/me') {
        return { status: 200, data: { id: 10, sub: 'kc-user-1', email: 'user@example.com', displayName: 'Alice Buyer' }, headers: {}, config };
      }
      if (config.url === '/products') {
        return { status: 200, data: sampleProducts, headers: {}, config };
      }
      return { status: 200, data: new Blob(['png'], { type: 'image/png' }), headers: {}, config };
    });

    render(<App />);
    await screen.findByText('Alice Buyer');

    await expect(API.post('/checkout', [])).rejects.toThrow();

    expect(
      await screen.findByText(/session problem, please log in again/i)
    ).toBeInTheDocument();
    expect(keycloakState.login).not.toHaveBeenCalled();

    const retryLoginBtn = screen.getByRole('button', { name: /log in again/i });
    await user.click(retryLoginBtn);
    expect(keycloakState.login).toHaveBeenCalledTimes(1);
  });

  it('surfaces "Not allowed" when backend returns 403', async () => {
    signInMockKeycloak();

    adapterMock.mockImplementation(async (config) => {
      if (config.url === '/product' && config.method === 'post') {
        return Promise.reject(makeAxiosError(403, { message: 'Access denied' }, config));
      }
      if (config.url === '/me') {
        return { status: 200, data: { id: 10, sub: 'kc-user-1', email: 'user@example.com', displayName: 'Alice Buyer' }, headers: {}, config };
      }
      if (config.url === '/products') {
        return { status: 200, data: sampleProducts, headers: {}, config };
      }
      return { status: 200, data: new Blob(['png'], { type: 'image/png' }), headers: {}, config };
    });

    render(<App />);
    await screen.findByText('Alice Buyer');

    await expect(API.post('/product', {})).rejects.toThrow();
    expect(await screen.findByText(/not allowed/i)).toBeInTheDocument();
  });

  it('reads roles from realm_access.roles, hides admin controls from guests and USER, and shows them for ADMIN', async () => {
    // 1. Guest on Home & Product detail
    const { unmount: unmountGuestHome } = render(<App />);
    await screen.findByText('IPHONE 16 PRO');
    expect(screen.queryByRole('link', { name: /add product/i })).not.toBeInTheDocument();
    unmountGuestHome();

    window.history.pushState({}, '', '/product/1');
    const { unmount: unmountGuestProduct } = render(<App />);
    await screen.findByText('iPhone 16 Pro');
    expect(screen.queryByRole('button', { name: /update/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /delete/i })).not.toBeInTheDocument();
    unmountGuestProduct();

    // 2. Guest visiting /add_product triggers Keycloak login redirect
    window.history.pushState({}, '', '/add_product');
    const { unmount: unmountGuestProtected } = render(<App />);
    await waitFor(() => {
      expect(keycloakState.login).toHaveBeenCalled();
    });
    expect(screen.queryByPlaceholderText('Product Name')).not.toBeInTheDocument();
    unmountGuestProtected();

    // 3. Standard USER visiting /add_product sees Not allowed without form
    signInMockKeycloak({ roles: ['USER'] });
    window.history.pushState({}, '', '/add_product');
    const { unmount: unmountUser } = render(<App />);
    expect(await screen.findByText(/not allowed/i)).toBeInTheDocument();
    expect(screen.queryByPlaceholderText('Product Name')).not.toBeInTheDocument();
    unmountUser();

    // 4. ADMIN sees Add Product nav link and Update/Delete on product page
    signInMockKeycloak({
      sub: 'kc-admin-sub',
      email: 'admin@ecom.local',
      name: 'Store Admin',
      roles: ['ADMIN', 'USER'],
    });
    window.history.pushState({}, '', '/product/1');
    render(<App />);
    expect(await screen.findByRole('link', { name: /add product/i })).toBeInTheDocument();
    expect(await screen.findByRole('button', { name: /update/i })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /delete/i })).toBeInTheDocument();
  });

  it('requires guests to sign in via Keycloak to check out and return to /cart', async () => {
    const user = userEvent.setup();
    localStorage.setItem('cart', JSON.stringify([{ ...sampleProducts[0], quantity: 1 }]));
    window.history.pushState({}, '', '/cart');

    render(<App />);
    expect(await screen.findByText('iPhone 16 Pro')).toBeInTheDocument();

    const signInBtn = screen.getByRole('button', { name: /sign in to checkout/i });
    await user.click(signInBtn);

    expect(keycloakState.login).toHaveBeenCalledWith(
      expect.objectContaining({
        redirectUri: `${window.location.origin}/cart`,
      })
    );
    expect(adapterMock).not.toHaveBeenCalledWith(
      expect.objectContaining({ url: '/checkout', method: 'post' })
    );
  });

  it('keeps cart and displays item name and message on 409 checkout, and clears cart only on 200 success', async () => {
    const user = userEvent.setup();
    signInMockKeycloak();
    localStorage.setItem('cart', JSON.stringify([{ ...sampleProducts[0], quantity: 2 }]));
    window.history.pushState({}, '', '/cart');

    let checkoutShouldFail = true;
    adapterMock.mockImplementation(async (config) => {
      const url = config.url || '';
      const method = (config.method || 'get').toLowerCase();
      if (method === 'get' && url === '/me') {
        return { status: 200, data: { id: 10, sub: 'kc-user-1', email: 'user@example.com', displayName: 'Alice Buyer' }, headers: {}, config };
      }
      if (method === 'get' && url === '/products') {
        return { status: 200, data: sampleProducts, headers: {}, config };
      }
      if (method === 'get' && url.match(/^\/product\/\d+\/image$/)) {
        return { status: 200, data: new Blob(['png'], { type: 'image/png' }), headers: {}, config };
      }
      if (method === 'post' && url === '/checkout') {
        if (checkoutShouldFail) {
          return Promise.reject(
            makeAxiosError(
              409,
              { status: 409, message: 'Insufficient stock for product: iPhone 16 Pro' },
              config
            )
          );
        }
        return {
          status: 200,
          data: { totalAmount: 239800, items: [] },
          headers: {},
          config,
        };
      }
      return Promise.reject(makeAxiosError(404, { message: `Unhandled ${method} ${url}` }, config));
    });

    render(<App />);
    expect(await screen.findByText('iPhone 16 Pro')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /^checkout$/i }));
    await user.click(await screen.findByRole('button', { name: /confirm purchase/i }));

    expect(
      await screen.findByText(/Insufficient stock for product: iPhone 16 Pro/i)
    ).toBeInTheDocument();
    expect(JSON.parse(localStorage.getItem('cart'))).toHaveLength(1);

    checkoutShouldFail = false;
    await user.click(screen.getByRole('button', { name: /confirm purchase/i }));

    await waitFor(() => {
      expect(JSON.parse(localStorage.getItem('cart'))).toEqual([]);
    });

    const checkoutCalls = adapterMock.mock.calls.filter(
      ([cfg]) => cfg.url === '/checkout' && cfg.method === 'post'
    );
    expect(checkoutCalls.length).toBeGreaterThanOrEqual(2);
    expect(JSON.parse(checkoutCalls.at(-1)[0].data)).toEqual([{ productId: 1, quantity: 2 }]);
    expect(
      adapterMock.mock.calls.filter(([cfg]) => cfg.method === 'put')
    ).toHaveLength(0);
  });

  it('prevents addToCart in Context from exceeding stockQuantity', async () => {
    const user = userEvent.setup();

    function CartProbe() {
      const { cart, addToCart } = useContext(AppContext);
      const qty = cart[0]?.quantity ?? 0;
      return (
        <div>
          <span data-testid="qty">{qty}</span>
          <button onClick={() => addToCart(sampleProducts[0])}>Add One</button>
        </div>
      );
    }

    render(
      <AppProvider>
        <CartProbe />
      </AppProvider>
    );

    const addBtn = screen.getByRole('button', { name: 'Add One' });
    await user.click(addBtn);
    await user.click(addBtn);
    await user.click(addBtn);

    expect(screen.getByTestId('qty')).toHaveTextContent('2');
  });

  it('starts Keycloak login instead of sending request if updateToken fails', async () => {
    signInMockKeycloak();

    render(<App />);
    await screen.findByText('Alice Buyer');

    adapterMock.mockClear();
    keycloakState.login.mockClear();
    keycloakState.updateToken.mockRejectedValueOnce(new Error('Refresh token expired'));

    await expect(API.post('/checkout', [])).rejects.toThrow();

    expect(keycloakState.login).toHaveBeenCalledTimes(1);
    expect(adapterMock).not.toHaveBeenCalledWith(
      expect.objectContaining({ url: '/checkout', method: 'post' })
    );
  });

  it('allows browsing without crashing or looping if GET /api/me fails with 500', async () => {
    signInMockKeycloak({ name: 'Alice Buyer' });

    adapterMock.mockImplementation(async (config) => {
      const url = config.url || '';
      const method = (config.method || 'get').toLowerCase();
      if (method === 'get' && url === '/me') {
        return Promise.reject(
          makeAxiosError(500, { status: 500, message: 'An unexpected error occurred' }, config)
        );
      }
      if (method === 'get' && url === '/products') {
        return { status: 200, data: sampleProducts, headers: {}, config };
      }
      return { status: 200, data: new Blob(['png'], { type: 'image/png' }), headers: {}, config };
    });

    render(<App />);

    expect(await screen.findByText('IPHONE 16 PRO')).toBeInTheDocument();
    expect(screen.getByText('Alice Buyer')).toBeInTheDocument();

    const meCalls = adapterMock.mock.calls.filter(
      ([cfg]) => cfg.url === '/me' && cfg.method === 'get'
    );
    expect(meCalls).toHaveLength(1);
  });

  it('makes no updateToken call and sends no Authorization header for guests', async () => {
    signOutMockKeycloak();
    render(<App />);
    await screen.findByText('IPHONE 16 PRO');

    keycloakState.updateToken.mockClear();
    adapterMock.mockClear();

    await API.get('/products');

    expect(keycloakState.updateToken).not.toHaveBeenCalled();
    const callConfig = adapterMock.mock.calls.at(-1)[0];
    const authHeader =
      callConfig.headers?.get?.('Authorization') ?? callConfig.headers?.Authorization;
    expect(authHeader).toBeUndefined();
  });
});
