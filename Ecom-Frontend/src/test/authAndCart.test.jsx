import fs from 'node:fs';
import path from 'node:path';
import { useContext } from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import axios, { AxiosError } from 'axios';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import API from '../axios';
import App from '../App';
import AppContext, { AppProvider } from '../Context/Context';

function createJwt(payload) {
  const encode = (obj) =>
    Buffer.from(JSON.stringify(obj)).toString('base64url');
  return `${encode({ alg: 'HS256', typ: 'JWT' })}.${encode(payload)}.fake-signature`;
}

function futureToken(role = 'USER', email = 'user@example.com') {
  return createJwt({
    sub: email,
    role,
    iat: Math.floor(Date.now() / 1000) - 60,
    exp: Math.floor(Date.now() / 1000) + 3600,
  });
}

function expiredToken(role = 'USER', email = 'user@example.com') {
  return createJwt({
    sub: email,
    role,
    iat: Math.floor(Date.now() / 1000) - 7200,
    exp: Math.floor(Date.now() / 1000) - 3600,
  });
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

describe('Phase 5 Frontend Auth, Authorization & Checkout', () => {
  let adapterMock;

  beforeEach(() => {
    window.history.pushState({}, '', '/');
    localStorage.clear();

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
      if (method === 'post' && url === '/auth/login') {
        return {
          status: 200,
          data: {
            token: futureToken('USER', 'user@example.com'),
            user: { id: 2, email: 'user@example.com', role: 'USER' },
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

  it('attaches Authorization Bearer token to shared API requests when signed in and omits for guests', async () => {
    await API.get('/products');
    const guestCallConfig = adapterMock.mock.calls.at(-1)[0];
    const guestAuth =
      guestCallConfig.headers?.get?.('Authorization') ?? guestCallConfig.headers?.Authorization;
    expect(guestAuth).toBeUndefined();

    const token = futureToken('USER');
    localStorage.setItem('token', token);

    await API.get('/products');
    const authCallConfig = adapterMock.mock.calls.at(-1)[0];
    const authHeader =
      authCallConfig.headers?.get?.('Authorization') ?? authCallConfig.headers?.Authorization;
    expect(authHeader).toBe(`Bearer ${token}`);
  });

  it('checks token expiry on load, clears expired token, and logs user out', async () => {
    localStorage.setItem('token', expiredToken('USER'));
    localStorage.setItem('user', JSON.stringify({ id: 2, email: 'user@example.com', role: 'USER' }));

    render(<App />);

    await waitFor(() => {
      expect(localStorage.getItem('token')).toBeNull();
    });
    expect(screen.getByRole('link', { name: /login/i })).toBeInTheDocument();
  });

  it('logs out and redirects to /login when API returns 401', async () => {
    const token = futureToken('USER');
    localStorage.setItem('token', token);
    localStorage.setItem('user', JSON.stringify({ id: 2, email: 'user@example.com', role: 'USER' }));

    adapterMock.mockImplementation(async (config) => {
      if (config.url === '/auth/me') {
        return Promise.reject(makeAxiosError(401, { message: 'Authentication is required' }, config));
      }
      if (config.url === '/products') {
        return { status: 200, data: sampleProducts, headers: {}, config };
      }
      return { status: 200, data: new Blob(['png'], { type: 'image/png' }), headers: {}, config };
    });

    window.history.pushState({}, '', '/cart');
    render(<App />);

    await expect(API.get('/auth/me')).rejects.toThrow();

    await waitFor(() => {
      expect(localStorage.getItem('token')).toBeNull();
      expect(window.location.pathname).toBe('/login');
    });
  });

  it('surfaces "Not allowed" when backend returns 403', async () => {
    localStorage.setItem('token', futureToken('USER'));
    localStorage.setItem('user', JSON.stringify({ id: 2, email: 'user@example.com', role: 'USER' }));

    adapterMock.mockImplementation(async (config) => {
      if (config.url === '/product' && config.method === 'post') {
        return Promise.reject(makeAxiosError(403, { message: 'Access denied' }, config));
      }
      if (config.url === '/products') {
        return { status: 200, data: sampleProducts, headers: {}, config };
      }
      return { status: 200, data: new Blob(['png'], { type: 'image/png' }), headers: {}, config };
    });

    render(<App />);

    await expect(API.post('/product', {})).rejects.toThrow();

    expect(await screen.findByText(/not allowed/i)).toBeInTheDocument();
  });

  it('hides admin nav/buttons and blocks admin routes for guests and USER, while showing them for ADMIN', async () => {
    // 1. Guest on Home & Product detail
    const { unmount: unmountGuestHome } = render(<App />);
    await screen.findByText('IPHONE 16 PRO');
    expect(screen.queryByRole('link', { name: /add product/i })).not.toBeInTheDocument();
    unmountGuestHome();

    window.history.pushState({}, '', '/product/1');
    const { unmount } = render(<App />);
    await screen.findByText('iPhone 16 Pro');
    expect(screen.queryByRole('button', { name: /update/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /delete/i })).not.toBeInTheDocument();
    unmount();

    // 2. Standard USER visiting /add_product should not see the admin form
    localStorage.setItem('token', futureToken('USER'));
    localStorage.setItem('user', JSON.stringify({ id: 2, email: 'user@example.com', role: 'USER' }));
    window.history.pushState({}, '', '/add_product');
    const { unmount: unmountUser } = render(<App />);
    await waitFor(() => {
      expect(screen.queryByPlaceholderText('Product Name')).not.toBeInTheDocument();
    });
    unmountUser();

    // 3. ADMIN sees Add Product nav link and Update/Delete on product page
    localStorage.setItem('token', futureToken('ADMIN', 'admin@ecom.local'));
    localStorage.setItem('user', JSON.stringify({ id: 1, email: 'admin@ecom.local', role: 'ADMIN' }));
    window.history.pushState({}, '', '/product/1');
    render(<App />);
    expect(await screen.findByRole('link', { name: /add product/i })).toBeInTheDocument();
    expect(await screen.findByRole('button', { name: /update/i })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /delete/i })).toBeInTheDocument();
  });

  it('requires guests to sign in to check out and redirects back to /cart after login', async () => {
    const user = userEvent.setup();
    localStorage.setItem('cart', JSON.stringify([{ ...sampleProducts[0], quantity: 1 }]));
    window.history.pushState({}, '', '/cart');

    render(<App />);
    expect(await screen.findByText('iPhone 16 Pro')).toBeInTheDocument();

    const signInBtn = screen.getByRole('button', { name: /sign in to checkout|login to checkout/i });
    await user.click(signInBtn);

    await waitFor(() => {
      expect(window.location.pathname).toBe('/login');
    });

    await user.type(screen.getByLabelText(/email/i), 'user@example.com');
    await user.type(screen.getByLabelText(/password/i), 'Password123!');
    await user.click(screen.getByRole('button', { name: /sign in|login/i }));

    await waitFor(() => {
      expect(window.location.pathname).toBe('/cart');
    });
    expect(adapterMock).not.toHaveBeenCalledWith(
      expect.objectContaining({ url: '/checkout', method: 'post' })
    );
  });

  it('keeps cart and displays item name and message on 409 checkout, and clears cart only on 200 success', async () => {
    const user = userEvent.setup();
    localStorage.setItem('token', futureToken('USER'));
    localStorage.setItem('user', JSON.stringify({ id: 2, email: 'user@example.com', role: 'USER' }));
    localStorage.setItem('cart', JSON.stringify([{ ...sampleProducts[0], quantity: 2 }]));
    window.history.pushState({}, '', '/cart');

    let checkoutShouldFail = true;
    adapterMock.mockImplementation(async (config) => {
      const url = config.url || '';
      const method = (config.method || 'get').toLowerCase();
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

    // First attempt: 409 conflict
    await user.click(screen.getByRole('button', { name: /^checkout$/i }));
    await user.click(await screen.findByRole('button', { name: /confirm purchase/i }));

    expect(
      await screen.findByText(/Insufficient stock for product: iPhone 16 Pro/i)
    ).toBeInTheDocument();
    expect(JSON.parse(localStorage.getItem('cart'))).toHaveLength(1);

    // Second attempt: 200 success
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

  it('shows "Invalid email or password" on 401 from /auth/login without logging out or redirecting', async () => {
    const user = userEvent.setup();
    const existingToken = futureToken('USER');
    localStorage.setItem('token', existingToken);
    localStorage.setItem('user', JSON.stringify({ id: 2, email: 'user@example.com', role: 'USER' }));

    adapterMock.mockImplementation(async (config) => {
      if (config.url === '/auth/login' && config.method === 'post') {
        return Promise.reject(
          makeAxiosError(401, { status: 401, message: 'Invalid email or password' }, config)
        );
      }
      if (config.url === '/products') {
        return { status: 200, data: sampleProducts, headers: {}, config };
      }
      return { status: 200, data: new Blob(['png'], { type: 'image/png' }), headers: {}, config };
    });

    window.history.pushState({}, '', '/login');
    render(<App />);

    await user.type(screen.getByLabelText(/email/i), 'wrong@example.com');
    await user.type(screen.getByLabelText(/password/i), 'WrongPass123!');
    await user.click(screen.getByRole('button', { name: /sign in|login/i }));

    expect(await screen.findByText(/invalid email or password/i)).toBeInTheDocument();
    expect(localStorage.getItem('token')).toBe(existingToken);
    expect(window.location.pathname).toBe('/login');
  });

  it('shows validation and server errors on Login page', async () => {
    const user = userEvent.setup();
    window.history.pushState({}, '', '/login');
    render(<App />);

    await user.click(screen.getByRole('button', { name: /sign in|login/i }));
    expect(await screen.findByText(/valid email|email is required/i)).toBeInTheDocument();
    expect(adapterMock).not.toHaveBeenCalledWith(
      expect.objectContaining({ url: '/auth/login', method: 'post' })
    );

    adapterMock.mockImplementation(async (config) => {
      if (config.url === '/auth/login' && config.method === 'post') {
        return Promise.reject(
          makeAxiosError(500, { status: 500, message: 'An unexpected error occurred' }, config)
        );
      }
      if (config.url === '/products') {
        return { status: 200, data: sampleProducts, headers: {}, config };
      }
      return { status: 200, data: new Blob(['png'], { type: 'image/png' }), headers: {}, config };
    });

    await user.type(screen.getByLabelText(/email/i), 'user@example.com');
    await user.type(screen.getByLabelText(/password/i), 'Password123!');
    await user.click(screen.getByRole('button', { name: /sign in|login/i }));

    expect(await screen.findByText(/an unexpected error occurred/i)).toBeInTheDocument();
  });

  it('allows Register to create an account and sign the user in', async () => {
    const user = userEvent.setup();
    const regToken = futureToken('USER', 'newbuyer@example.com');

    adapterMock.mockImplementation(async (config) => {
      if (config.url === '/auth/register' && config.method === 'post') {
        return {
          status: 201,
          data: {
            token: regToken,
            user: { id: 3, email: 'newbuyer@example.com', role: 'USER' },
          },
          headers: {},
          config,
        };
      }
      if (config.url === '/products') {
        return { status: 200, data: sampleProducts, headers: {}, config };
      }
      return { status: 200, data: new Blob(['png'], { type: 'image/png' }), headers: {}, config };
    });

    window.history.pushState({}, '', '/register');
    render(<App />);

    await user.type(screen.getByLabelText(/email/i), 'newbuyer@example.com');
    await user.type(screen.getByLabelText(/password/i), 'Password123!');
    await user.click(screen.getByRole('button', { name: /register|create account|sign up/i }));

    await waitFor(() => {
      expect(localStorage.getItem('token')).toBe(regToken);
      expect(window.location.pathname).toBe('/');
    });
    expect(screen.getByRole('button', { name: /logout/i })).toBeInTheDocument();
  });

  it('clears token on Logout while keeping cart items', async () => {
    const user = userEvent.setup();
    localStorage.setItem('token', futureToken('USER'));
    localStorage.setItem('user', JSON.stringify({ id: 2, email: 'user@example.com', role: 'USER' }));
    localStorage.setItem('cart', JSON.stringify([{ ...sampleProducts[0], quantity: 1 }]));

    render(<App />);
    const logoutBtn = await screen.findByRole('button', { name: /logout/i });
    await user.click(logoutBtn);

    expect(localStorage.getItem('token')).toBeNull();
    expect(localStorage.getItem('user')).toBeNull();
    expect(JSON.parse(localStorage.getItem('cart'))).toHaveLength(1);
    expect(screen.getByRole('link', { name: /login/i })).toBeInTheDocument();
  });
});
