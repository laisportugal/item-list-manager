export interface Item {
  id: number;
  description: string;
}

export interface ItemPage {
  items: Item[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
}
