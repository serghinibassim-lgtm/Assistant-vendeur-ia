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

export interface StockMovement {
  id: number;
  type: MovementType;
  quantity: number;
  reason: string | null;
  createdAt: string;
}
