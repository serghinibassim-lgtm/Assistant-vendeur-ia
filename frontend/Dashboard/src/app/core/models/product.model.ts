export interface Product {
  id: number;
  sku: string;
  name: string;
  description: string;
  price: number;
  active: boolean;
  categoryId: number | null;
  categoryName: string | null;
}

export interface ProductRequest {
  sku: string;
  name: string;
  description: string;
  price: number;
  categoryId: number | null;
  active: boolean;
}