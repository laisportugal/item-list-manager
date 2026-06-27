import { TestBed } from '@angular/core/testing';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideHttpClient } from '@angular/common/http';
import { ItemService } from './item.service';
import { ItemPage, Item } from './item.model';

describe('ItemService', () => {
  let service: ItemService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [ItemService, provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(ItemService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('getItems makes GET to /items with correct query params', () => {
    const mockPage: ItemPage = { items: [], page: 0, size: 20, totalItems: 0, totalPages: 0 };

    service.getItems(0, 20, 'test').subscribe(page => expect(page).toEqual(mockPage));

    const req = httpMock.expectOne('http://localhost:8080/items?page=0&size=20&query=test');
    expect(req.request.method).toBe('GET');
    req.flush(mockPage);
  });

  it('createItem makes POST to /items with correct body', () => {
    const mockItem: Item = { id: 1, description: 'New item' };

    service.createItem('New item').subscribe(item => expect(item).toEqual(mockItem));

    const req = httpMock.expectOne('http://localhost:8080/items');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ description: 'New item' });
    req.flush(mockItem);
  });

  it('deleteItem makes DELETE to /items/{id}', () => {
    service.deleteItem(1).subscribe();

    const req = httpMock.expectOne('http://localhost:8080/items/1');
    expect(req.request.method).toBe('DELETE');
    req.flush(null);
  });
});
