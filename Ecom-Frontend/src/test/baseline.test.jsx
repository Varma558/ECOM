import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import axios from 'axios';
import API from '../axios';
import { AppProvider } from '../Context/Context';
import Home from '../components/Home';
import Navbar from '../components/Navbar';
import Product from '../components/Product';

vi.mock('axios', () => {
  const mockClient = {
    get: vi.fn(),
    post: vi.fn(),
    put: vi.fn(),
    delete: vi.fn(),
    defaults: { headers: { common: {} } },
    interceptors: {
      request: { use: vi.fn() },
      response: { use: vi.fn() },
    },
  };
  mockClient.create = vi.fn((config = {}) => {
    Object.assign(mockClient.defaults, config);
    return mockClient;
  });
  return { default: mockClient };
});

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
    stockQuantity: 10,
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
    productAvailable: false,
    stockQuantity: 0,
    imageName: 'product_2.png',
    imageType: 'image/png',
  },
];

function setupAxiosMocks() {
  axios.get.mockImplementation((url, config) => {
    if (url.includes('/products/search')) {
      const query = new URL(url, 'http://localhost:8080').searchParams.get('keyword') || '';
      const matches = sampleProducts.filter((p) =>
        p.name.toLowerCase().includes(query.toLowerCase())
      );
      return Promise.resolve({ data: matches });
    }
    if (url.endsWith('/products')) {
      return Promise.resolve({ data: sampleProducts });
    }
    if (url.match(/\/product\/\d+\/image$/)) {
      return Promise.resolve({ data: new Blob(['png-bytes'], { type: 'image/png' }) });
    }
    if (url.match(/\/product\/1$/)) {
      return Promise.resolve({ data: sampleProducts[0] });
    }
    return Promise.reject(new Error(`Unexpected GET ${url} (${JSON.stringify(config)})`));
  });
}

describe('Frontend baseline public behaviour', () => {
  beforeEach(() => {
    setupAxiosMocks();
  });

  it('lists products and loads product images on Home', async () => {
    render(
      <AppProvider>
        <MemoryRouter>
          <Home selectedCategory="" />
        </MemoryRouter>
      </AppProvider>
    );

    expect(await screen.findByText('IPHONE 16 PRO')).toBeInTheDocument();
    expect(screen.getByText('KEYCHRON KEYBOARD')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Add to Cart' })).toBeEnabled();
    expect(screen.getByRole('button', { name: 'Out of Stock' })).toBeDisabled();

    await waitFor(() => {
      const images = screen.getAllByRole('img');
      expect(images.length).toBeGreaterThanOrEqual(2);
      expect(images[0]).toHaveAttribute('src', `${API.defaults.baseURL}/product/1/image`);
      expect(images[1]).toHaveAttribute('src', `${API.defaults.baseURL}/product/2/image`);
    });
  });

  it('filters products by selected category on Home', async () => {
    render(
      <AppProvider>
        <MemoryRouter>
          <Home selectedCategory="Mobile" />
        </MemoryRouter>
      </AppProvider>
    );

    expect(await screen.findByText('IPHONE 16 PRO')).toBeInTheDocument();
    expect(screen.queryByText('KEYCHRON KEYBOARD')).not.toBeInTheDocument();
  });

  it('displays product details and image by id on Product page', async () => {
    render(
      <AppProvider>
        <MemoryRouter initialEntries={['/product/1']}>
          <Routes>
            <Route path="/product/:id" element={<Product />} />
          </Routes>
        </MemoryRouter>
      </AppProvider>
    );

    expect(await screen.findByText('iPhone 16 Pro')).toBeInTheDocument();
    expect(screen.getByText('Flagship Apple smartphone')).toBeInTheDocument();
    expect(screen.getByText('$119900')).toBeInTheDocument();
    await waitFor(() => {
      expect(screen.getByAltText('iPhone 16 Pro')).toHaveAttribute(
        'src',
        `${API.defaults.baseURL}/product/1/image`
      );
    });
  });

  it('searches products from Navbar and displays matching results', async () => {
    const user = userEvent.setup();
    render(
      <AppProvider>
        <MemoryRouter>
          <Navbar onSelectCategory={vi.fn()} />
        </MemoryRouter>
      </AppProvider>
    );

    const searchInput = screen.getByPlaceholderText('Search');
    await user.type(searchInput, 'iPhone');

    expect(await screen.findByText('iPhone 16 Pro')).toBeInTheDocument();
    expect(axios.get).toHaveBeenCalledWith(
      expect.stringMatching(/\/products\/search\?keyword=iPhone/)
    );
  });
});
