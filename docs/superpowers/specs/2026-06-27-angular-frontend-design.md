# Angular Frontend Design

## Goal

Add an Angular 18 frontend at `frontend/` inside the existing repo, providing a listing page with add, delete, search, and pagination — backed by the existing Spring Boot API.

## Tech Stack

- Angular 18, npm
- Angular Material (UI components)
- Angular `HttpClient` (API calls)
- No state management library

## Project Location

The Angular app lives at `frontend/` in the repo root. It is a self-contained npm project scaffolded with Angular CLI.

## API Contract

The frontend talks to the Spring Boot API at `http://localhost:8080`. Relevant endpoints:

| Method | URL | Purpose |
|--------|-----|---------|
| GET | `/items?page=0&size=20&query=` | Paginated, filtered list |
| POST | `/items` | Create item `{ "description": "..." }` |
| DELETE | `/items/{id}` | Delete item by id |

Response shape for GET:

```json
{
  "items": [{ "id": 1, "description": "First item" }],
  "page": 0,
  "size": 20,
  "totalItems": 3,
  "totalPages": 1
}
```

## File Structure

```
frontend/
  src/
    app/
      items/
        item.model.ts
        item.service.ts
        item.service.spec.ts
        item-list/
          item-list.component.ts
          item-list.component.html
          item-list.component.scss
          item-list.component.spec.ts
      app.component.ts
      app.component.html
      app.config.ts
    environments/
      environment.ts
```

## Data Models (`item.model.ts`)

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

## Service (`item.service.ts`)

Three methods, all returning `Observable`:

- `getItems(page: number, size: number, query: string): Observable<ItemPage>`
- `createItem(description: string): Observable<Item>`
- `deleteItem(id: number): Observable<void>`

Base URL comes from `environment.ts` (`apiUrl: 'http://localhost:8080'`).

## Component (`item-list.component`)

Single component, owns the full page. Layout top to bottom:

1. **Add form** — `mat-form-field` text input + "Add" button. On submit: call `createItem`, refresh list, clear input. Disabled while request is in flight.
2. **Search input** — `mat-form-field` with debounce of 300ms. On change: reset to page 0, call `getItems` with new query.
3. **`mat-table`** — columns: `description`, `actions`. Actions column has a delete icon button per row. On click: call `deleteItem`, refresh list.
4. **`mat-paginator`** — bound to `totalItems`, `page`, `size`. Page/size changes trigger `getItems`.

Errors (any failed HTTP call) display via `MatSnackBar` with a short message.

## CORS

Add `@CrossOrigin(origins = "http://localhost:4200")` to `ItemController`, or configure a global CORS mapping in a `WebMvcConfigurer` bean.

## Testing

### `item.service.spec.ts`

Uses `HttpClientTestingModule`. Three tests:

- `getItems` makes GET to `/items` with correct query params
- `createItem` makes POST to `/items` with correct body
- `deleteItem` makes DELETE to `/items/{id}`

### `item-list.component.spec.ts`

Uses `ItemService` mock (spy). Four tests:

- Renders items returned by service
- Search input change triggers `getItems` with query
- Add form submit calls `createItem` then refreshes list
- Delete button calls `deleteItem` then refreshes list

## Running Locally

```bash
cd frontend
npm install
ng serve        # http://localhost:4200
```

Spring Boot must be running on `http://localhost:8080`.
