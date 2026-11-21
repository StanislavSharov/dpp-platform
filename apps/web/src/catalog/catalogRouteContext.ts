import { useOutletContext } from 'react-router';
import { useQuery } from '@tanstack/react-query';
import { useCatalogScope } from './useCatalog';
import { catalogApi } from './catalogApi';
import type { Category, Product, ProductBatch } from './catalogTypes';

export type ProductContext = { product: Product; category?: Category; categoryError: unknown; categoriesPending: boolean; retryCategories: () => void };
export type BatchContext = ProductContext & { batch: ProductBatch };
export const useProduct = () => useOutletContext<ProductContext>();
export const useBatch = () => useOutletContext<BatchContext>();
export function useCategories() {
  const { key } = useCatalogScope();
  return useQuery({ queryKey: [...key, 'categories'], queryFn: ({ signal }) => catalogApi.categories(signal) });
}
