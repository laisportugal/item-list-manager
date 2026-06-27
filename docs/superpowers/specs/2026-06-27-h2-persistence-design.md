# H2 Persistence + Search Design

## Goal

Replace the in-memory `ArrayList` store with H2 (in-memory) via Spring Data JPA. Add case-insensitive substring search to `GET /items`.

## Requirements

- `GET /items?page=0&size=20` — paginated list of all items
- `GET /items?page=0&size=20&query=milk` — paginated list filtered by description substring (case-insensitive)
- `POST /items` — add an item
- `DELETE /items/{id}` — remove an item
- Sensible handling of 1,000+ records (pagination already in place)

## Dependencies

Add to `pom.xml`:

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-data-jpa</artifactId>
</dependency>
<dependency>
    <groupId>com.h2database</groupId>
    <artifactId>h2</artifactId>
    <scope>runtime</scope>
</dependency>
```

## Data Model

`Item` converts from a record to a JPA `@Entity`:

```java
@Entity
public class Item {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String description;
    // no-arg constructor (JPA), all-args constructor, getters
}
```

## Repository

```java
public interface ItemRepository extends JpaRepository<Item, Long> {
    Page<Item> findByDescriptionContainingIgnoreCase(String query, Pageable pageable);
}
```

## Service

`findAll(int page, int size, String query)`:
- `query` blank → `repository.findAll(PageRequest.of(page, size))`
- `query` non-blank → `repository.findByDescriptionContainingIgnoreCase(query, PageRequest.of(page, size))`
- Returns `ItemPage` built from Spring's `Page<Item>`
- Validation: blank description → `InvalidItemException`, bad pagination params → `InvalidPaginationException`

Other methods delegate directly to `ItemRepository`.

## Controller

`getAll()` gains `@RequestParam(defaultValue = "") String query`, passed through to service.

## Configuration (`application.properties`)

```properties
spring.datasource.url=jdbc:h2:mem:itemdb
spring.h2.console.enabled=true
spring.jpa.hibernate.ddl-auto=create-drop
```

## Testing

### `ItemServiceTest` → `@DataJpaTest`

Real H2, real JPA. `ItemRepository` autowired and injected into `ItemService` in `@BeforeEach`. Each test runs in a transaction, auto-rolled back. GWT style.

Scenarios:
- `findAll` with no items returns empty page
- `findAll` returns correct page/totalItems/totalPages
- `findAll` with query returns only matching items
- `findAll` with query returns empty when no match
- `create` persists item and assigns ID
- `create` with blank description throws `InvalidItemException`
- `findById` returns item when exists
- `findById` throws `ItemNotFoundException` when missing
- `delete` removes item
- `delete` throws `ItemNotFoundException` when missing
- `findAll` with negative page throws `InvalidPaginationException`
- `findAll` with size > 100 throws `InvalidPaginationException`

### `ItemControllerTest` → `@WebMvcTest`

Stays mock-based. Updated to include `query` param in `getAll` mock signatures.

New scenarios:
- `GET /items?query=milk` returns filtered results
- `GET /items` (no query) returns all items
