import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { Item, ItemPage } from './item.model';

@Injectable({ providedIn: 'root' })
export class ItemService {
  private readonly baseUrl = `${environment.apiUrl}/items`;

  constructor(private http: HttpClient) {}

  getItems(page: number, size: number, query: string): Observable<ItemPage> {
    const params = new HttpParams()
      .set('page', page)
      .set('size', size)
      .set('query', query);
    return this.http.get<ItemPage>(this.baseUrl, { params });
  }

  createItem(description: string): Observable<Item> {
    return this.http.post<Item>(this.baseUrl, { description });
  }

  deleteItem(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }
}
