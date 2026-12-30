import { useContext } from 'react';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import axios, { AxiosError } from 'axios';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import API from '../axios';
import App from '../App';
import AppContext, { AppProvider } from '../Context/Context';
import Home from '../components/Home';
import UpdateProduct from '../components/UpdateProduct';

const keycloakState = vi.hoisted(() => ({
  authenticated: false,
  token: null,
  tokenParsed: null,
  init: vi.fn(),
  login: vi.fn(),
  logout: vi.fn(),
  updateToken: vi.fn(),
}));

vi.mock('keycloak-js', () => ({
  default: vi.fn(() => keycloakState),
}));

function buildTokenParsed(roles = ['USER']) {
  return {
    sub: 'kc-user-1',
    email: 'user@example.com',
    name: 'Alice Buyer',
    preferred_username: 'user@example.com',
    realm_access: { roles },
    iat: Math.floor(Date.now() / 1000) - 30,
    exp: Math.floor(Date.now() / 1000) + 300,
  };
}

function signIn(roles = ['USER']) {
  const parsed = buildTokenParsed(roles);
  const encode = (obj) => Buffer.from(JSON.stringify(obj)).toString('base64url');
  keycloakState.authenticated = true;
  keycloakState.token = `${encode({ alg: 'RS256', typ: 'JWT' })}.${encode(parsed)}.sig`;
  keycloakState.tokenParsed = parsed;
  keycloakState.init.mockResolvedValue(true);
}

function signOut() {
  keycloakState.authenticated = false;
  keycloakState.token = null;
  keycloakState.tokenParsed = null;
  keycloakState.init.mockResolvedValue(false);
}

const dtoProducts = [
  {
    id: 1,
    name: 'iPhone 16 Pro',
    description: 'Flagship Apple smartphone',
    brand: 'Apple',
    price: 119900,
    category: 'Mobile',
    releaseDate: '2024-09-20T00:00:00.000Z',
    productAvailable: true,
    stockQuantity: 4,
    imageName: 'product_1.png',
    imageType: 'image/png',
  },
  {
    id: 2,
    name: 'Keychron Keyboard',
    description: 'Mechanical keyboard',
    brand: 'Keychron',
    price: 8499,
    category: 'Electronics',
    releaseDate: '2023-11-01T00:00:00.000Z',
    productAvailable: true,
    stockQuantity: 3,
    imageName: 'product_2.png',
    imageType: 'image/png',
  },
];

describe('Phase 4 Direct Image URLs & Cart DTO Hygiene', () => {
  let adapterMock;

  beforeEach(async () => {
    window.history.pushState({}, '', '/');
    localStorage.clear();
    sessionStorage.clear();
    signOut();
    keycloakState.init.mockReset();
    keycloakState.init.mockResolvedValue(false);
    keycloakState.login.mockReset();
    keycloakState.logout.mockReset();
    keycloakState.updateToken.mockReset();
    keycloakState.updateToken.mockResolvedValue(false);

    const kcModule = await import('../keycloak.js');
    if (typeof kcModule.__resetKeycloakForTests === 'function') {
      kcModule.__resetKeycloakForTests();
    }

    adapterMock = vi.fn(async (config) => {
      const url = config.url || '';
      const method = (config.method || 'get').toLowerCase();

      if (method === 'get' && url === '/products') {
        return { status: 200, data: dtoProducts, headers: {}, config };
      }
      if (method === 'get' && url.match(/^\/product\/\d+$/)) {
        const id = Number(url.split('/').pop());
        const found = dtoProducts.find((p) => p.id === id) || dtoProducts[0];
        return { status: 200, data: found, headers: {}, config };
      }
      if (method === 'get' && url.match(/^\/product\/\d+\/image$/)) {
        return {
          status: 200,
          data: new Blob(['png-bytes'], { type: 'image/png' }),
          headers: {},
          config,
        };
      }
      if (method === 'put' && url.match(/^\/product\/\d+$/)) {
        return { status: 200, data: 'Updated', headers: {}, config };
      }
      if (method === 'get' && url === '/me') {
        return {
          status: 200,
          data: {
            id: 10,
            sub: 'kc-user-1',
            email: 'user@example.com',
            displayName: 'Alice Buyer',
          },
          headers: {},
          config,
        };
      }
      return Promise.reject(
        new AxiosError(`Unhandled ${method} ${url}`, '404', config, null, {
          status: 404,
          statusText: 'Not Found',
          data: { message: 'Not Found' },
          headers: {},
          config,
        })
      );
    });

    API.defaults.adapter = adapterMock;
    axios.defaults.adapter = (config) =>
      Promise.reject(new Error(`Unexpected direct axios call: ${config?.url}`));
  });

  it('Home uses direct lazy image URLs without per-product image Axios calls or createObjectURL', async () => {
    const createObjectUrlSpy = vi.spyOn(URL, 'createObjectURL');

    render(
      <AppProvider>
        <MemoryRouter>
          <Home selectedCategory="" />
        </MemoryRouter>
      </AppProvider>
    );

    const img1 = await screen.findByAltText('iPhone 16 Pro');
    const img2 = await screen.findByAltText('Keychron Keyboard');

    expect(img1).toHaveAttribute('src', `${API.defaults.baseURL}/product/1/image`);
    expect(img1).toHaveAttribute('loading', 'lazy');
    expect(img2).toHaveAttribute('src', `${API.defaults.baseURL}/product/2/image`);
    expect(img2).toHaveAttribute('loading', 'lazy');

    const getCalls = adapterMock.mock.calls
      .filter(([cfg]) => (cfg.method || 'get').toLowerCase() === 'get')
      .map(([cfg]) => cfg.url);
    expect(getCalls.filter((u) => u === '/products')).toHaveLength(1);
    expect(getCalls.filter((u) => u.includes('/image'))).toHaveLength(0);
    expect(createObjectUrlSpy).not.toHaveBeenCalled();
  });

  it('Product page uses direct lazy image URL with meaningful alt text and no image Axios fetch', async () => {
    const createObjectUrlSpy = vi.spyOn(URL, 'createObjectURL');
    window.history.pushState({}, '', '/product/1');

    render(<App />);

    const img = await screen.findByAltText('iPhone 16 Pro');
    expect(img).toHaveAttribute('src', `${API.defaults.baseURL}/product/1/image`);
    expect(img).toHaveAttribute('loading', 'lazy');

    const imageCalls = adapterMock.mock.calls.filter(([cfg]) =>
      (cfg.url || '').includes('/image')
    );
    expect(imageCalls).toHaveLength(0);
    expect(createObjectUrlSpy).not.toHaveBeenCalled();
  });

  it('Cart and CheckoutPopup use direct lazy image URLs without image Axios calls or createObjectURL', async () => {
    const user = userEvent.setup();
    const createObjectUrlSpy = vi.spyOn(URL, 'createObjectURL');
    signIn(['USER']);
    localStorage.setItem(
      'cart',
      JSON.stringify([
        {
          id: 1,
          name: 'iPhone 16 Pro',
          price: 119900,
          stockQuantity: 4,
          quantity: 1,
          brand: 'Apple',
        },
      ])
    );
    window.history.pushState({}, '', '/cart');

    render(<App />);

    const cartImg = await screen.findByAltText('iPhone 16 Pro');
    expect(cartImg).toHaveAttribute('src', `${API.defaults.baseURL}/product/1/image`);
    expect(cartImg).toHaveAttribute('loading', 'lazy');

    const imageCalls = adapterMock.mock.calls.filter(([cfg]) =>
      (cfg.url || '').includes('/image')
    );
    expect(imageCalls).toHaveLength(0);
    expect(createObjectUrlSpy).not.toHaveBeenCalled();

    await user.click(screen.getByRole('button', { name: /^checkout$/i }));

    const allImgs = await screen.findAllByAltText('iPhone 16 Pro');
    expect(allImgs).toHaveLength(2);
    for (const img of allImgs) {
      expect(img).toHaveAttribute('src', `${API.defaults.baseURL}/product/1/image`);
      expect(img).toHaveAttribute('loading', 'lazy');
    }
    expect(createObjectUrlSpy).not.toHaveBeenCalled();
  });

  it('renders a non-img fallback placeholder instead of a broken img when an image fails to load', async () => {
    render(
      <AppProvider>
        <MemoryRouter>
          <Home selectedCategory="" />
        </MemoryRouter>
      </AppProvider>
    );

    const img = await screen.findByAltText('iPhone 16 Pro');
    fireEvent.error(img);

    await waitFor(() => {
      expect(document.querySelector('img[src$="/product/1/image"]')).not.toBeInTheDocument();
      const fallback = screen.getByTestId('product-image-fallback-1');
      expect(fallback).toBeInTheDocument();
      expect(fallback.tagName).not.toBe('IMG');
      expect(fallback.querySelector('img')).toBeNull();
    });
  });

  it('stores only minimal product fields in cart and never stores imageData, imageUrl, or blob URLs', async () => {
    const user = userEvent.setup();

    function AddProbe() {
      const { cart, addToCart } = useContext(AppContext);
      return (
        <div>
          <span data-testid="count">{cart.length}</span>
          <button
            type="button"
            onClick={() =>
              addToCart({
                ...dtoProducts[0],
                imageData: 'base64-secret-bytes',
                imageUrl: 'blob:http://localhost:5173/abc',
                unknownExtra: 'should-not-persist',
              })
            }
          >
            Add
          </button>
        </div>
      );
    }

    render(
      <AppProvider>
        <AddProbe />
      </AppProvider>
    );

    await user.click(screen.getByRole('button', { name: 'Add' }));
    expect(screen.getByTestId('count')).toHaveTextContent('1');

    const stored = JSON.parse(localStorage.getItem('cart'));
    expect(stored).toHaveLength(1);
    expect(Object.keys(stored[0]).sort()).toEqual([
      'brand',
      'id',
      'name',
      'price',
      'quantity',
      'stockQuantity',
    ]);
    expect(stored[0].imageData).toBeUndefined();
    expect(stored[0].imageUrl).toBeUndefined();
  });

  it('cleans pre-existing dirty localStorage cart items on load and strips imageData/imageUrl/unknown fields', async () => {
    localStorage.setItem(
      'cart',
      JSON.stringify([
        {
          id: 1,
          name: 'iPhone 16 Pro',
          price: 119900,
          stockQuantity: 4,
          quantity: 2,
          brand: 'Apple',
          imageData: 'AAAABBBB',
          imageUrl: 'blob:old-url',
          description: 'Old verbose field',
          extraField: 123,
        },
      ])
    );

    let observedCart = [];
    function CartInspector() {
      const { cart } = useContext(AppContext);
      observedCart = cart;
      return <span data-testid="cart-len">{cart.length}</span>;
    }

    render(
      <AppProvider>
        <CartInspector />
      </AppProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId('cart-len')).toHaveTextContent('1');
      const stored = JSON.parse(localStorage.getItem('cart'));
      expect(Object.keys(stored[0]).sort()).toEqual([
        'brand',
        'id',
        'name',
        'price',
        'quantity',
        'stockQuantity',
      ]);
      expect(Object.keys(observedCart[0]).sort()).toEqual([
        'brand',
        'id',
        'name',
        'price',
        'quantity',
        'stockQuantity',
      ]);
    });
  });

  it('resets corrupted or non-JSON localStorage cart data to an empty array without crashing', async () => {
    localStorage.setItem('cart', '{corrupted-not-json');

    function CartInspector() {
      const { cart } = useContext(AppContext);
      return <span data-testid="cart-len">{cart.length}</span>;
    }

    const { unmount } = render(
      <AppProvider>
        <CartInspector />
      </AppProvider>
    );

    expect(screen.getByTestId('cart-len')).toHaveTextContent('0');
    expect(JSON.parse(localStorage.getItem('cart'))).toEqual([]);
    unmount();

    localStorage.setItem('cart', JSON.stringify({ notAnArray: true }));
    render(
      <AppProvider>
        <CartInspector />
      </AppProvider>
    );

    expect(screen.getByTestId('cart-len')).toHaveTextContent('0');
    expect(JSON.parse(localStorage.getItem('cart'))).toEqual([]);
  });

  it('UpdateProduct fetches image for re-upload and updates product without relying on imageData in product JSON', async () => {
    const user = userEvent.setup();
    signIn(['ADMIN']);

    render(
      <AppProvider>
        <MemoryRouter initialEntries={['/product/update/1']}>
          <Routes>
            <Route path="/product/update/:id" element={<UpdateProduct />} />
          </Routes>
        </MemoryRouter>
      </AppProvider>
    );

    const nameInput = await screen.findByLabelText(/name/i);
    await waitFor(() => {
      expect(nameInput).toHaveValue('iPhone 16 Pro');
    });

    await waitFor(() => {
      expect(
        adapterMock.mock.calls.some(([cfg]) => cfg.url === '/product/1/image')
      ).toBe(true);
    });

    await user.click(screen.getByRole('button', { name: /submit/i }));

    await waitFor(() => {
      expect(
        adapterMock.mock.calls.some(
          ([cfg]) =>
            (cfg.method || '').toLowerCase() === 'put' && cfg.url === '/product/1'
        )
      ).toBe(true);
    });
  });

  it('adds an in-memory version query to the updated product image URL across Home, Product and Cart after PUT without affecting other products or localStorage', async () => {
    const user = userEvent.setup();
    signIn(['ADMIN']);
    localStorage.setItem(
      'cart',
      JSON.stringify([
        {
          id: 1,
          name: 'iPhone 16 Pro',
          price: 119900,
          stockQuantity: 4,
          quantity: 1,
          brand: 'Apple',
        },
      ])
    );
    window.history.pushState({}, '', '/product/update/1');

    render(<App />);

    const nameInput = await screen.findByLabelText(/name/i);
    await waitFor(() => {
      expect(nameInput).toHaveValue('iPhone 16 Pro');
    });

    await user.click(screen.getByRole('button', { name: /submit/i }));

    await waitFor(() => {
      expect(
        adapterMock.mock.calls.some(
          ([cfg]) =>
            (cfg.method || '').toLowerCase() === 'put' && cfg.url === '/product/1'
        )
      ).toBe(true);
    });

    // Navigate to Home without full page reload
    await user.click(screen.getByRole('link', { name: /^home$/i }));

    const homeImg1 = await screen.findByAltText('iPhone 16 Pro');
    const homeImg2 = await screen.findByAltText('Keychron Keyboard');
    const versionedSrc = homeImg1.getAttribute('src');
    expect(versionedSrc).toMatch(
      new RegExp(`^${API.defaults.baseURL}/product/1/image\\?v=\\d+$`)
    );
    expect(homeImg2).toHaveAttribute('src', `${API.defaults.baseURL}/product/2/image`);

    // Navigate to Product 1 detail page without full page reload
    await user.click(screen.getByText('IPHONE 16 PRO').closest('a'));
    const detailImg = await screen.findByAltText('iPhone 16 Pro');
    expect(detailImg).toHaveAttribute('src', versionedSrc);

    // Navigate to Cart without full page reload
    await user.click(screen.getByRole('link', { name: /cart/i }));
    const cartImg = await screen.findByAltText('iPhone 16 Pro');
    expect(cartImg).toHaveAttribute('src', versionedSrc);

    // Ensure version query is kept only in memory and not persisted to localStorage
    const rawCart = localStorage.getItem('cart') || '';
    expect(rawCart).not.toContain('?v=');
    const storedKeys = Array.from({ length: localStorage.length }, (_, i) =>
      localStorage.key(i)
    );
    expect(storedKeys.every((k) => k === 'cart' || k === 'theme')).toBe(true);
  });

  it('sanitizes cart items on load: drops invalid ids or non-objects, coerces numeric fields, and clamps integer quantity', async () => {
    localStorage.setItem(
      'cart',
      JSON.stringify([
        null,
        'not-an-object',
        42,
        { name: 'Missing Id', price: '10', stockQuantity: '5', quantity: '1', brand: 'X' },
        { id: 'abc', name: 'Bad Id', price: '10', stockQuantity: '5', quantity: '1', brand: 'X' },
        { id: 0, name: 'Zero Id', price: '10', stockQuantity: '5', quantity: '1', brand: 'X' },
        { id: -3, name: 'Negative Id', price: '10', stockQuantity: '5', quantity: '1', brand: 'X' },
        {
          id: '1',
          name: 'iPhone 16 Pro',
          price: '119900',
          stockQuantity: '4',
          quantity: '9.8',
          brand: 'Apple',
          imageData: 'stale-bytes',
        },
        {
          id: 2,
          name: 'Keychron Keyboard',
          price: '8499.5',
          stockQuantity: '5',
          quantity: '0',
          brand: 'Keychron',
        },
        {
          id: 3,
          name: 'Cable',
          price: '199',
          quantity: '2.9',
          brand: 'Anker',
        },
      ])
    );

    let observedCart = [];
    function CartInspector() {
      const { cart } = useContext(AppContext);
      observedCart = cart;
      return <span data-testid="sanitized-count">{cart.length}</span>;
    }

    render(
      <AppProvider>
        <CartInspector />
      </AppProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId('sanitized-count')).toHaveTextContent('3');
    });

    expect(observedCart).toEqual([
      {
        id: 1,
        name: 'iPhone 16 Pro',
        price: 119900,
        stockQuantity: 4,
        quantity: 4,
        brand: 'Apple',
      },
      {
        id: 2,
        name: 'Keychron Keyboard',
        price: 8499.5,
        stockQuantity: 5,
        quantity: 1,
        brand: 'Keychron',
      },
      {
        id: 3,
        name: 'Cable',
        price: 199,
        stockQuantity: undefined,
        quantity: 2,
        brand: 'Anker',
      },
    ]);
  });
});
