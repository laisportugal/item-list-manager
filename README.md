# Item List Manager

A full-stack item management application.

| Layer | Stack | README |
|-------|-------|--------|
| Backend | Spring Boot 3.5, Java 21, H2 | this file |
| Frontend | Angular 18, Angular Material | [frontend/README.md](frontend/README.md) |

## Backend

### Prerequisites

- Java 21
- Maven 3.6+

## Run the application

```bash
mvn spring-boot:run
```

The API starts on `http://localhost:8080`.

## Run the tests

```bash
mvn test
```

## Endpoints

### List items (paginated)

```bash
curl http://localhost:8080/items
curl "http://localhost:8080/items?page=0&size=20"
```

Response:

```json
{
  "items": [{ "id": 1, "description": "First item" }],
  "page": 0,
  "size": 20,
  "totalItems": 1,
  "totalPages": 1
}
```

### Search items

```bash
curl "http://localhost:8080/items?query=first"
curl "http://localhost:8080/items?query=first&page=0&size=10"
```

Query params:

| Param   | Default   | Description                                      |
| ------- | --------- | ------------------------------------------------ |
| `page`  | `0`       | Zero-based page index                            |
| `size`  | `20`      | Items per page (max 100)                         |
| `query` | _(empty)_ | Case-insensitive substring filter on description |

### Create an item

```bash
curl -X POST http://localhost:8080/items \
  -H "Content-Type: application/json" \
  -d '{"description": "First item"}'
```

### Get an item by ID

```bash
curl http://localhost:8080/items/1
```

### Update an item

```bash
curl -X PUT http://localhost:8080/items/1 \
  -H "Content-Type: application/json" \
  -d '{"description": "Updated item"}'
```

### Delete an item

```bash
curl -X DELETE http://localhost:8080/items/1
```
