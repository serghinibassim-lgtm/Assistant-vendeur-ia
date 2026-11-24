export interface Stock {
  id: number;
  productId: number;
  productName: string;
  quantity: number;
  minimumQuantity: number;
}

export type MovementType = 'IN' | 'OUT' | 'ADJUSTMENT';

export interface StockMovementRequest {
  type: MovementType;
  quantity: number;
  reason: string;
}