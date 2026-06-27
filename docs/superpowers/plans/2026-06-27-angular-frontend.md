# Angular Frontend Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add an Angular 18 + Angular Material frontend at `frontend/` that lists items, supports add/delete, search with debounce, and server-side pagination against the existing Spring Boot API.

**Architecture:** A single Angular 18 standalone app in `frontend/`. One feature folder `items/` contains the data models, a service wrapping `HttpClient`, and a single `ItemListComponent` that owns the full page. Spring Boot gets a global CORS config to allow `http://localhost:4200`.

**Tech Stack:** Angular 18, Angular Material 18, Angular CLI 18, Node 20+, npm, Jasmine/Karma

---

## File Map

| Action | File | Responsibility |
|--------|------|----------------|
| Create | `frontend/` | Angular CLI scaffold |
| Create | `frontend/src/environments/environment.ts` | API base URL |
| Create | `frontend/src/app/items/item.model.ts` | `Item` and `ItemPage` interfaces |
| Create | `frontend/src/app/items/item.service.ts` | HTTP calls: getItems, createItem, deleteItem |
| Create | `frontend/src/app/items/item.service.spec.ts` | Service unit tests |
| Create | `frontend/src/app/items/item-list/item-list.component.ts` | Page logic |
| Create | `frontend/src/app/items/item-list/item-list.component.html` | Page template |
| Create | `frontend/src/app/items/item-list/item-list.component.scss` | Styles |
| Create | `frontend/src/app/items/item-list/item-list.component.spec.ts` | Component unit tests |
| Modify | `frontend/src/app/app.component.html` | Render `<app-item-list>` |
| Modify | `frontend/src/app/app.config.ts` | Provide HttpClient, animations |
| Modify | `src/main/java/com/example/itemlistmanager/controller/ItemController.java` | Add CORS config |

---

### Task 1: Scaffold Angular project and install Angular Material

**Files:**
- Create: `frontend/` (Angular CLI scaffold)

- [ ] **Step 1: Scaffold the app**

```bash
cd /Users/I761064/projects/personal/item-list-manager
npx @angular/cli@18 new frontend \
  --style=scss \
  --routing=false \
  --standalone \
  --skip-git \
  --skip-tests \
  --package-manager=npm
```

Expected: `frontend/` directory created with `package.json`, `src/`, `angular.json`.

- [ ] **Step 2: Install Angular Material**

```bash
cd frontend
npx @angular/cli@18 add @angular/material@18 \
  --theme=indigo-pink \
  --typography=true \
  --animations=enabled \
  --skip-confirmation
```

Expected: `@angular/material` added to `package.json`, styles updated in `angular.json`.

- [ ] **Step 3: Verify the app builds**

```bash
cd frontend
npx ng build --configuration=development 2>&1 | tail -5
```

Expected: `Build at: ... - Hash: ... - Time: ...ms` with no errors.

---

### Task 2: Add CORS to Spring Boot

**Files:**
- Modify: `src/main/java/com/example/itemlistmanager/controller/ItemController.java`

- [ ] **Step 1: Read the current controller**

Read `src/main/java/com/example/itemlistmanager/controller/ItemController.java`.

- [ ] **Step 2: Add `@CrossOrigin` to the controller class**

Add `@CrossOrigin(origins = "http://localhost:4200")` on the class, directly above `@RestController`:

```java
package com.example.itemlistmanager.controller;

import com.example.itemlistmanager.model.Item;
import com.example.itemlistmanager.model.ItemPage;
import com.example.itemlistmanager.model.ItemRequest;
import com.example.itemlistmanager.service.ItemService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@CrossOrigin(origins = "http://localhost:4200")
@RestController
@RequestMapping("/items")
public final class ItemController {

    private final ItemService itemService;

    public ItemController(ItemService itemService) {
        this.itemService = itemService;
    }

    @GetMapping
    public ItemPage getAll(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "") String query) {
        return itemService.findAll(page, size, query);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Item create(@RequestBody ItemRequest request) {
        return itemService.create(request.description());
    }

    @GetMapping("/{id}")
    public Item getById(@PathVariable long id) {
        return itemService.findById(id);
    }

    @PutMapping("/{id}")
    public Item update(@PathVariable long id, @RequestBody ItemRequest request) {
        return itemService.update(id, request.description());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        itemService.delete(id);
    }
}
```

- [ ] **Step 3: Verify backend tests still pass**

```bash
cd /Users/I761064/projects/personal/item-list-manager
mvn test 2>&1 | grep -E "Tests run:|BUILD"
```

Expected: `Tests run: 31, Failures: 0, Errors: 0` and `BUILD SUCCESS`.

---

### Task 3: Create data models and environment

**Files:**
- Create: `frontend/src/environments/environment.ts`
- Create: `frontend/src/app/items/item.model.ts`

- [ ] **Step 1: Create `environment.ts`**

```typescript
export const environment = {
  apiUrl: 'http://localhost:8080'
};
```

Save to `frontend/src/environments/environment.ts`.

- [ ] **Step 2: Create `item.model.ts`**

```typescript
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
```

Save to `frontend/src/app/items/item.model.ts`.

- [ ] **Step 3: Verify build**

```bash
cd frontend
npx ng build --configuration=development 2>&1 | tail -5
```

Expected: no errors.

---

### Task 4: Create `ItemService` with tests

**Files:**
- Create: `frontend/src/app/items/item.service.ts`
- Create: `frontend/src/app/items/item.service.spec.ts`

- [ ] **Step 1: Write the failing tests first**

Create `frontend/src/app/items/item.service.spec.ts`:

```typescript
import { TestBed } from '@angular/core/testing';
import { HttpClientTestingModule, HttpTestingController } from '@angular/common/http/testing';
import { ItemService } from './item.service';
import { ItemPage, Item } from './item.model';

describe('ItemService', () => {
  let service: ItemService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [HttpClientTestingModule],
      providers: [ItemService]
    });
    service = TestBed.inject(ItemService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('getItems sends GET with correct params', () => {
    const mockPage: ItemPage = { items: [], page: 0, size: 20, totalItems: 0, totalPages: 0 };

    service.getItems(0, 20, 'test').subscribe(result => {
      expect(result).toEqual(mockPage);
    });

    const req = httpMock.expectOne(r =>
      r.url === 'http://localhost:8080/items' &&
      r.params.get('page') === '0' &&
      r.params.get('size') === '20' &&
      r.params.get('query') === 'test'
    );
    expect(req.request.method).toBe('GET');
    req.flush(mockPage);
  });

  it('createItem sends POST with description body', () => {
    const mockItem: Item = { id: 1, description: 'First item' };

    service.createItem('First item').subscribe(result => {
      expect(result).toEqual(mockItem);
    });

    const req = httpMock.expectOne('http://localhost:8080/items');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ description: 'First item' });
    req.flush(mockItem);
  });

  it('deleteItem sends DELETE to correct URL', () => {
    service.deleteItem(1).subscribe();

    const req = httpMock.expectOne('http://localhost:8080/items/1');
    expect(req.request.method).toBe('DELETE');
    req.flush(null);
  });
});
```

- [ ] **Step 2: Run tests to verify they fail**

```bash
cd frontend
npx ng test --watch=false --browsers=ChromeHeadless 2>&1 | grep -E "FAILED|ERROR|ItemService"
```

Expected: tests fail with `ItemService` not found.

- [ ] **Step 3: Implement `ItemService`**

Create `frontend/src/app/items/item.service.ts`:

```typescript
import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Item, ItemPage } from './item.model';
import { environment } from '../../environments/environment';

@Injectable({ providedIn: 'root' })
export class ItemService {
  private readonly baseUrl = `${environment.apiUrl}/items`;

  constructor(private http: HttpClient) {}

  getItems(page: number, size: number, query: string): Observable<ItemPage> {
    const params = new HttpParams()
      .set('page', page.toString())
      .set('size', size.toString())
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
```

- [ ] **Step 4: Run tests to verify they pass**

```bash
cd frontend
npx ng test --watch=false --browsers=ChromeHeadless 2>&1 | grep -E "SUCCESS|FAILED|ERROR|executed"
```

Expected: `3 specs, 0 failures`.

---

### Task 5: Configure app providers

**Files:**
- Modify: `frontend/src/app/app.config.ts`

- [ ] **Step 1: Update `app.config.ts` to provide HttpClient and animations**

Replace `frontend/src/app/app.config.ts` with:

```typescript
import { ApplicationConfig } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { provideAnimationsAsync } from '@angular/platform-browser/animations/async';

export const appConfig: ApplicationConfig = {
  providers: [
    provideHttpClient(),
    provideAnimationsAsync()
  ]
};
```

- [ ] **Step 2: Verify build**

```bash
cd frontend
npx ng build --configuration=development 2>&1 | tail -5
```

Expected: no errors.

---

### Task 6: Implement `ItemListComponent` with tests

**Files:**
- Create: `frontend/src/app/items/item-list/item-list.component.ts`
- Create: `frontend/src/app/items/item-list/item-list.component.html`
- Create: `frontend/src/app/items/item-list/item-list.component.scss`
- Create: `frontend/src/app/items/item-list/item-list.component.spec.ts`

- [ ] **Step 1: Write the failing component tests**

Create `frontend/src/app/items/item-list/item-list.component.spec.ts`:

```typescript
import { ComponentFixture, TestBed, fakeAsync, tick } from '@angular/core/testing';
import { ItemListComponent } from './item-list.component';
import { ItemService } from '../item.service';
import { of } from 'rxjs';
import { ItemPage } from '../item.model';
import { NoopAnimationsModule } from '@angular/platform-browser/animations';

describe('ItemListComponent', () => {
  let fixture: ComponentFixture<ItemListComponent>;
  let component: ItemListComponent;
  let serviceSpy: jasmine.SpyObj<ItemService>;

  const mockPage: ItemPage = {
    items: [{ id: 1, description: 'First item' }],
    page: 0,
    size: 20,
    totalItems: 1,
    totalPages: 1
  };

  beforeEach(async () => {
    serviceSpy = jasmine.createSpyObj('ItemService', ['getItems', 'createItem', 'deleteItem']);
    serviceSpy.getItems.and.returnValue(of(mockPage));
    serviceSpy.createItem.and.returnValue(of({ id: 2, description: 'Second item' }));
    serviceSpy.deleteItem.and.returnValue(of(void 0));

    await TestBed.configureTestingModule({
      imports: [ItemListComponent, NoopAnimationsModule],
      providers: [{ provide: ItemService, useValue: serviceSpy }]
    }).compileComponents();

    fixture = TestBed.createComponent(ItemListComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('renders items returned by service', () => {
    const rows = fixture.nativeElement.querySelectorAll('mat-row');
    expect(rows.length).toBe(1);
    expect(rows[0].textContent).toContain('First item');
  });

  it('search input change triggers getItems with query', fakeAsync(() => {
    component.searchControl.setValue('item');
    tick(300);
    expect(serviceSpy.getItems).toHaveBeenCalledWith(0, 20, 'item');
  }));

  it('add form submit calls createItem then refreshes list', () => {
    component.addControl.setValue('New item');
    component.onAdd();
    expect(serviceSpy.createItem).toHaveBeenCalledWith('New item');
    expect(serviceSpy.getItems).toHaveBeenCalledTimes(2);
  });

  it('delete button calls deleteItem then refreshes list', () => {
    component.onDelete(1);
    expect(serviceSpy.deleteItem).toHaveBeenCalledWith(1);
    expect(serviceSpy.getItems).toHaveBeenCalledTimes(2);
  });
});
```

- [ ] **Step 2: Run tests to verify they fail**

```bash
cd frontend
npx ng test --watch=false --browsers=ChromeHeadless 2>&1 | grep -E "FAILED|ERROR|ItemListComponent"
```

Expected: tests fail with `ItemListComponent` not found.

- [ ] **Step 3: Implement the component TypeScript**

Create `frontend/src/app/items/item-list/item-list.component.ts`:

```typescript
import { Component, OnInit, OnDestroy, ViewChild } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { debounceTime, distinctUntilChanged, Subject, takeUntil } from 'rxjs';
import { ItemService } from '../item.service';
import { Item } from '../item.model';
import { MatTableModule } from '@angular/material/table';
import { MatPaginatorModule, MatPaginator, PageEvent } from '@angular/material/paginator';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { CommonModule } from '@angular/common';

@Component({
  selector: 'app-item-list',
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    MatTableModule,
    MatPaginatorModule,
    MatFormFieldModule,
    MatInputModule,
    MatButtonModule,
    MatIconModule,
    MatSnackBarModule
  ],
  templateUrl: './item-list.component.html',
  styleUrl: './item-list.component.scss'
})
export class ItemListComponent implements OnInit, OnDestroy {
  @ViewChild(MatPaginator) paginator!: MatPaginator;

  displayedColumns = ['description', 'actions'];
  items: Item[] = [];
  totalItems = 0;
  pageSize = 20;
  pageIndex = 0;
  loading = false;

  searchControl = new FormControl('', { nonNullable: true });
  addControl = new FormControl('', { nonNullable: true });

  private destroy$ = new Subject<void>();

  constructor(private itemService: ItemService, private snackBar: MatSnackBar) {}

  ngOnInit(): void {
    this.loadItems();
    this.searchControl.valueChanges.pipe(
      debounceTime(300),
      distinctUntilChanged(),
      takeUntil(this.destroy$)
    ).subscribe(() => {
      this.pageIndex = 0;
      this.loadItems();
    });
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  loadItems(): void {
    this.loading = true;
    this.itemService.getItems(this.pageIndex, this.pageSize, this.searchControl.value)
      .subscribe({
        next: page => {
          this.items = page.items;
          this.totalItems = page.totalItems;
          this.loading = false;
        },
        error: () => {
          this.snackBar.open('Failed to load items', 'Dismiss', { duration: 3000 });
          this.loading = false;
        }
      });
  }

  onAdd(): void {
    const description = this.addControl.value.trim();
    if (!description) return;
    this.loading = true;
    this.itemService.createItem(description).subscribe({
      next: () => {
        this.addControl.reset();
        this.loadItems();
      },
      error: () => {
        this.snackBar.open('Failed to add item', 'Dismiss', { duration: 3000 });
        this.loading = false;
      }
    });
  }

  onDelete(id: number): void {
    this.itemService.deleteItem(id).subscribe({
      next: () => this.loadItems(),
      error: () => this.snackBar.open('Failed to delete item', 'Dismiss', { duration: 3000 })
    });
  }

  onPageChange(event: PageEvent): void {
    this.pageIndex = event.pageIndex;
    this.pageSize = event.pageSize;
    this.loadItems();
  }
}
```

- [ ] **Step 4: Implement the component template**

Create `frontend/src/app/items/item-list/item-list.component.html`:

```html
<div class="container">
  <h1>Items</h1>

  <div class="add-form">
    <mat-form-field appearance="outline">
      <mat-label>New item description</mat-label>
      <input matInput [formControl]="addControl" (keyup.enter)="onAdd()" />
    </mat-form-field>
    <button mat-raised-button color="primary" (click)="onAdd()" [disabled]="loading">
      Add
    </button>
  </div>

  <mat-form-field appearance="outline" class="search-field">
    <mat-label>Search</mat-label>
    <input matInput [formControl]="searchControl" />
    <mat-icon matSuffix>search</mat-icon>
  </mat-form-field>

  <mat-table [dataSource]="items">
    <ng-container matColumnDef="description">
      <mat-header-cell *matHeaderCellDef>Description</mat-header-cell>
      <mat-cell *matCellDef="let item">{{ item.description }}</mat-cell>
    </ng-container>

    <ng-container matColumnDef="actions">
      <mat-header-cell *matHeaderCellDef></mat-header-cell>
      <mat-cell *matCellDef="let item">
        <button mat-icon-button color="warn" (click)="onDelete(item.id)" [disabled]="loading">
          <mat-icon>delete</mat-icon>
        </button>
      </mat-cell>
    </ng-container>

    <mat-header-row *matHeaderRowDef="displayedColumns"></mat-header-row>
    <mat-row *matRowDef="let row; columns: displayedColumns;"></mat-row>
  </mat-table>

  <mat-paginator
    [length]="totalItems"
    [pageSize]="pageSize"
    [pageSizeOptions]="[10, 20, 50, 100]"
    (page)="onPageChange($event)">
  </mat-paginator>
</div>
```

- [ ] **Step 5: Add basic styles**

Create `frontend/src/app/items/item-list/item-list.component.scss`:

```scss
.container {
  max-width: 800px;
  margin: 2rem auto;
  padding: 0 1rem;
}

.add-form {
  display: flex;
  gap: 1rem;
  align-items: center;
  margin-bottom: 1rem;

  mat-form-field {
    flex: 1;
  }
}

.search-field {
  width: 100%;
  margin-bottom: 1rem;
}

mat-table {
  width: 100%;
}

mat-cell:last-child,
mat-header-cell:last-child {
  justify-content: flex-end;
}
```

- [ ] **Step 6: Run tests to verify they pass**

```bash
cd frontend
npx ng test --watch=false --browsers=ChromeHeadless 2>&1 | grep -E "SUCCESS|FAILED|executed|specs"
```

Expected: `7 specs, 0 failures`.

---

### Task 7: Wire up the app shell

**Files:**
- Modify: `frontend/src/app/app.component.ts`
- Modify: `frontend/src/app/app.component.html`

- [ ] **Step 1: Update `app.component.ts` to import `ItemListComponent`**

Replace `frontend/src/app/app.component.ts` with:

```typescript
import { Component } from '@angular/core';
import { ItemListComponent } from './items/item-list/item-list.component';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [ItemListComponent],
  templateUrl: './app.component.html'
})
export class AppComponent {}
```

- [ ] **Step 2: Update `app.component.html`**

Replace `frontend/src/app/app.component.html` with:

```html
<app-item-list />
```

- [ ] **Step 3: Verify full build**

```bash
cd frontend
npx ng build --configuration=development 2>&1 | tail -5
```

Expected: `Build at: ...` with no errors.

- [ ] **Step 4: Run all tests**

```bash
cd frontend
npx ng test --watch=false --browsers=ChromeHeadless 2>&1 | grep -E "SUCCESS|FAILED|executed|specs"
```

Expected: `7 specs, 0 failures`.

---

### Task 8: Smoke test end-to-end

**Files:** none — manual verification step

- [ ] **Step 1: Start the Spring Boot backend** (in one terminal)

```bash
cd /Users/I761064/projects/personal/item-list-manager
mvn spring-boot:run
```

Expected: `Started ItemListManagerApplication` on port 8080.

- [ ] **Step 2: Start the Angular dev server** (in another terminal)

```bash
cd /Users/I761064/projects/personal/item-list-manager/frontend
npm start
```

Expected: `Local: http://localhost:4200/`

- [ ] **Step 3: Verify in browser**

Open `http://localhost:4200`. Verify:

- Items list loads (empty initially)
- Adding an item via the form creates it and refreshes the list
- Typing in the search box filters items (debounced)
- Clicking delete removes the item
- Paginator shows correct total count and changes pages

---

## Self-Review

**Spec coverage:**

| Spec requirement | Task |
|---|---|
| Angular 18 + npm | Task 1 |
| Angular Material | Task 1 |
| `frontend/` subfolder | Task 1 |
| `environment.ts` with apiUrl | Task 3 |
| `Item` + `ItemPage` models | Task 3 |
| `ItemService.getItems` | Task 4 |
| `ItemService.createItem` | Task 4 |
| `ItemService.deleteItem` | Task 4 |
| Service tests (3) | Task 4 |
| `provideHttpClient` + animations | Task 5 |
| Add form inline | Task 6 |
| Search with 300ms debounce | Task 6 |
| `mat-table` with delete button | Task 6 |
| `mat-paginator` server-side | Task 6 |
| `MatSnackBar` on errors | Task 6 |
| Component tests (4) | Task 6 |
| App shell wired | Task 7 |
| CORS on Spring Boot | Task 2 |
| Smoke test | Task 8 |

All spec requirements covered. No placeholders. Type names consistent throughout (`Item`, `ItemPage`, `ItemService`, `ItemListComponent`).
