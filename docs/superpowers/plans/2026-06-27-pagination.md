# Pagination Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add offset-based pagination to `GET /items` so it handles 1000+ records responsively.

**Architecture:** Replace the flat list response with an `ItemPage` envelope. `ItemService.findAll(page, size)` slices the in-memory list. `ItemController.getAll()` accepts `page`/`size` query params (defaults: 0/20, max size: 100) and returns the envelope. Invalid params produce a 400 via `InvalidPaginationException`.

**Tech Stack:** Java 21, Spring Boot 3.5, JUnit 5, MockMvc, AssertJ

---

## File Map

| Action | File | Responsibility |
|--------|------|----------------|
| Create | `src/main/java/com/example/itemlistmanager/model/ItemPage.java` | Pagination envelope record |
| Create | `src/main/java/com/example/itemlistmanager/exception/InvalidPaginationException.java` | 400 exception for bad params |
| Modify | `src/main/java/com/example/itemlistmanager/exception/GlobalExceptionHandler.java` | Handle `InvalidPaginationException` |
| Modify | `src/main/java/com/example/itemlistmanager/service/ItemService.java` | Replace `findAll()` with `findAll(page, size)` |
| Modify | `src/main/java/com/example/itemlistmanager/controller/ItemController.java` | Add query params, validate, return `ItemPage` |
| Modify | `src/test/java/com/example/itemlistmanager/service/ItemServiceTest.java` | Replace old tests, add pagination tests |
| Modify | `src/test/java/com/example/itemlistmanager/controller/ItemControllerTest.java` | Replace old getAll test, add pagination tests |

---

### Task 1: Add `ItemPage` model

**Files:**
- Create: `src/main/java/com/example/itemlistmanager/model/ItemPage.java`
- Modify: `src/main/java/com/example/itemlistmanager/model/package-info.java` (no change needed)

- [ ] **Step 1: Create `ItemPage.java`**

```java
package com.example.itemlistmanager.model;

import java.util.List;

/** Paginated response envelope for items. */
public record ItemPage(
        List<Item> items,
        int page,
        int size,
        long totalItems,
        int totalPages) { }
```

- [ ] **Step 2: Compile to verify**

```bash
mvn compile -q
```

Expected: `BUILD SUCCESS`

- [ ] **Step 3: Commit**

```bash
git add src/main/java/com/example/itemlistmanager/model/ItemPage.java
git commit -m "feat: add ItemPage pagination envelope"
```

---

### Task 2: Add `InvalidPaginationException` and wire it to the exception handler

**Files:**
- Create: `src/main/java/com/example/itemlistmanager/exception/InvalidPaginationException.java`
- Modify: `src/main/java/com/example/itemlistmanager/exception/GlobalExceptionHandler.java`

- [ ] **Step 1: Write a failing test for the handler**

In `src/test/java/com/example/itemlistmanager/controller/ItemControllerTest.java`, add inside the class:

```java
@Test
void getAll_returns400_whenSizeExceedsMax() throws Exception {
    mockMvc.perform(get("/items?page=0&size=101"))
            .andExpect(status().isBadRequest());
}

@Test
void getAll_returns400_whenPageIsNegative() throws Exception {
    mockMvc.perform(get("/items?page=-1&size=20"))
            .andExpect(status().isBadRequest());
}

@Test
void getAll_returns400_whenSizeIsZero() throws Exception {
    mockMvc.perform(get("/items?page=0&size=0"))
            .andExpect(status().isBadRequest());
}
```

- [ ] **Step 2: Run new tests to verify they fail**

```bash
mvn test -pl . -Dtest=ItemControllerTest#getAll_returns400_whenSizeExceedsMax+getAll_returns400_whenPageIsNegative+getAll_returns400_whenSizeIsZero -q 2>&1 | tail -10
```

Expected: FAIL (controller doesn't validate yet)

- [ ] **Step 3: Create `InvalidPaginationException.java`**

```java
package com.example.itemlistmanager.exception;

/** Thrown when pagination parameters are invalid. */
public class InvalidPaginationException extends RuntimeException {

    /**
     * Constructs the exception with the given message.
     *
     * @param message description of the validation failure
     */
    public InvalidPaginationException(final String message) {
        super(message);
    }
}
```

- [ ] **Step 4: Add handler to `GlobalExceptionHandler.java`**

Replace the full file content:

```java
package com.example.itemlistmanager.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Global exception handler for REST controllers. */
@RestControllerAdvice
public final class GlobalExceptionHandler {

    /**
     * Handles ItemNotFoundException by returning a 404 response.
     *
     * @param ex the exception
     * @return the error message
     */
    @ExceptionHandler(ItemNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String handleNotFound(final ItemNotFoundException ex) {
        return ex.getMessage();
    }

    /**
     * Handles InvalidPaginationException by returning a 400 response.
     *
     * @param ex the exception
     * @return the error message
     */
    @ExceptionHandler(InvalidPaginationException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public String handleInvalidPagination(final InvalidPaginationException ex) {
        return ex.getMessage();
    }
}
```

- [ ] **Step 5: Run tests — still expect to fail** (controller doesn't validate yet)

```bash
mvn test -pl . -Dtest=ItemControllerTest#getAll_returns400_whenSizeExceedsMax -q 2>&1 | tail -5
```

Expected: FAIL

- [ ] **Step 6: Commit exception + handler**

```bash
git add src/main/java/com/example/itemlistmanager/exception/InvalidPaginationException.java \
        src/main/java/com/example/itemlistmanager/exception/GlobalExceptionHandler.java \
        src/test/java/com/example/itemlistmanager/controller/ItemControllerTest.java
git commit -m "feat: add InvalidPaginationException and 400 handler"
```

---

### Task 3: Update `ItemService` to support pagination

**Files:**
- Modify: `src/main/java/com/example/itemlistmanager/service/ItemService.java`
- Modify: `src/test/java/com/example/itemlistmanager/service/ItemServiceTest.java`

- [ ] **Step 1: Replace `ItemServiceTest.java` content**

```java
package com.example.itemlistmanager.service;

import com.example.itemlistmanager.exception.InvalidPaginationException;
import com.example.itemlistmanager.exception.ItemNotFoundException;
import com.example.itemlistmanager.model.Item;
import com.example.itemlistmanager.model.ItemPage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

class ItemServiceTest {

    private ItemService service;

    @BeforeEach
    void setUp() {
        service = new ItemService();
    }

    // ============ findAll(page, size) ============

    @Test
    void findAll_returnsEmptyPage_whenNoItems() {
        ItemPage result = service.findAll(0, 20);
        assertThat(result.items()).isEmpty();
        assertThat(result.totalItems()).isZero();
        assertThat(result.totalPages()).isZero();
        assertThat(result.page()).isZero();
        assertThat(result.size()).isEqualTo(20);
    }

    @Test
    void findAll_returnsFirstPage() {
        for (int i = 0; i < 25; i++) {
            service.create("Item " + i);
        }
        ItemPage result = service.findAll(0, 10);
        assertThat(result.items()).hasSize(10);
        assertThat(result.items().get(0).description()).isEqualTo("Item 0");
        assertThat(result.totalItems()).isEqualTo(25);
        assertThat(result.totalPages()).isEqualTo(3);
        assertThat(result.page()).isZero();
        assertThat(result.size()).isEqualTo(10);
    }

    @Test
    void findAll_returnsLastPageWithRemainder() {
        for (int i = 0; i < 25; i++) {
            service.create("Item " + i);
        }
        ItemPage result = service.findAll(2, 10);
        assertThat(result.items()).hasSize(5);
        assertThat(result.items().get(0).description()).isEqualTo("Item 20");
    }

    @Test
    void findAll_returnsEmptyItems_whenPageBeyondEnd() {
        for (int i = 0; i < 5; i++) {
            service.create("Item " + i);
        }
        ItemPage result = service.findAll(5, 10);
        assertThat(result.items()).isEmpty();
        assertThat(result.totalItems()).isEqualTo(5);
    }

    @Test
    void findAll_throwsInvalidPaginationException_whenPageNegative() {
        assertThatThrownBy(() -> service.findAll(-1, 20))
                .isInstanceOf(InvalidPaginationException.class);
    }

    @Test
    void findAll_throwsInvalidPaginationException_whenSizeZero() {
        assertThatThrownBy(() -> service.findAll(0, 0))
                .isInstanceOf(InvalidPaginationException.class);
    }

    @Test
    void findAll_throwsInvalidPaginationException_whenSizeExceedsMax() {
        assertThatThrownBy(() -> service.findAll(0, 101))
                .isInstanceOf(InvalidPaginationException.class);
    }

    // ============ create ============

    @Test
    void create_addsItemAndAssignsId() {
        Item item = service.create("Buy milk");
        assertThat(item.id()).isEqualTo(1L);
        assertThat(item.description()).isEqualTo("Buy milk");
        assertThat(service.findAll(0, 20).totalItems()).isEqualTo(1);
    }

    // ============ findById ============

    @Test
    void findById_returnsItem_whenExists() {
        Item created = service.create("Buy milk");
        Item found = service.findById(created.id());
        assertThat(found).isEqualTo(created);
    }

    @Test
    void findById_throwsItemNotFoundException_whenMissing() {
        assertThatThrownBy(() -> service.findById(99L))
                .isInstanceOf(ItemNotFoundException.class)
                .hasMessageContaining("99");
    }

    // ============ update ============

    @Test
    void update_replacesDescription_whenExists() {
        Item created = service.create("Buy milk");
        Item updated = service.update(created.id(), "Buy oat milk");
        assertThat(updated.id()).isEqualTo(created.id());
        assertThat(updated.description()).isEqualTo("Buy oat milk");
    }

    @Test
    void update_throwsItemNotFoundException_whenMissing() {
        assertThatThrownBy(() -> service.update(99L, "New desc"))
                .isInstanceOf(ItemNotFoundException.class)
                .hasMessageContaining("99");
    }

    // ============ delete ============

    @Test
    void delete_removesItem_whenExists() {
        Item created = service.create("Buy milk");
        service.delete(created.id());
        assertThat(service.findAll(0, 20).totalItems()).isZero();
    }

    @Test
    void delete_throwsItemNotFoundException_whenMissing() {
        assertThatThrownBy(() -> service.delete(99L))
                .isInstanceOf(ItemNotFoundException.class)
                .hasMessageContaining("99");
    }
}
```

- [ ] **Step 2: Run tests to verify they fail**

```bash
mvn test -pl . -Dtest=ItemServiceTest -q 2>&1 | tail -10
```

Expected: FAIL (compilation error — `findAll(int, int)` not defined yet)

- [ ] **Step 3: Replace `ItemService.java` content**

```java
package com.example.itemlistmanager.service;

import com.example.itemlistmanager.exception.InvalidPaginationException;
import com.example.itemlistmanager.exception.ItemNotFoundException;
import com.example.itemlistmanager.model.Item;
import com.example.itemlistmanager.model.ItemPage;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/** Service for managing items. */
@Service
public final class ItemService {

    /** Maximum allowed page size. */
    static final int MAX_SIZE = 100;

    /** In-memory store of items. */
    private final List<Item> items = new ArrayList<>();

    /** Auto-incrementing ID counter. */
    private final AtomicLong counter = new AtomicLong(0);

    /**
     * Returns a paginated slice of all items.
     *
     * @param page zero-based page index
     * @param size number of items per page (1–100)
     * @return paginated result
     * @throws InvalidPaginationException if page &lt; 0, size &lt; 1, or size &gt; 100
     */
    public ItemPage findAll(final int page, final int size) {
        if (page < 0) {
            throw new InvalidPaginationException("page must be >= 0");
        }
        if (size < 1) {
            throw new InvalidPaginationException("size must be >= 1");
        }
        if (size > MAX_SIZE) {
            throw new InvalidPaginationException("size must be <= " + MAX_SIZE);
        }
        int total = items.size();
        int totalPages = (total == 0) ? 0 : (int) Math.ceil((double) total / size);
        int from = Math.min(page * size, total);
        int to = Math.min(from + size, total);
        List<Item> slice = List.copyOf(items.subList(from, to));
        return new ItemPage(slice, page, size, total, totalPages);
    }

    /**
     * Creates a new item with the given description.
     *
     * @param description the item description
     * @return the created item
     */
    public Item create(final String description) {
        Item item = new Item(counter.incrementAndGet(), description);
        items.add(item);
        return item;
    }

    /**
     * Finds an item by ID.
     *
     * @param id the item ID
     * @return the found item
     * @throws ItemNotFoundException if no item exists with the given ID
     */
    public Item findById(final long id) {
        return items.stream()
                .filter(i -> i.id() == id)
                .findFirst()
                .orElseThrow(() -> new ItemNotFoundException(id));
    }

    /**
     * Updates the description of an existing item.
     *
     * @param id          the item ID
     * @param description the new description
     * @return the updated item
     * @throws ItemNotFoundException if no item exists with the given ID
     */
    public Item update(final long id, final String description) {
        int index = indexOf(id);
        Item updated = new Item(id, description);
        items.set(index, updated);
        return updated;
    }

    /**
     * Deletes an item by ID.
     *
     * @param id the item ID
     * @throws ItemNotFoundException if no item exists with the given ID
     */
    public void delete(final long id) {
        int index = indexOf(id);
        items.remove(index);
    }

    private int indexOf(final long id) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).id() == id) {
                return i;
            }
        }
        throw new ItemNotFoundException(id);
    }
}
```

- [ ] **Step 4: Run service tests — verify they pass**

```bash
mvn test -pl . -Dtest=ItemServiceTest -q 2>&1 | tail -10
```

Expected: `Tests run: 14, Failures: 0, Errors: 0`

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/example/itemlistmanager/service/ItemService.java \
        src/test/java/com/example/itemlistmanager/service/ItemServiceTest.java
git commit -m "feat: replace findAll() with paginated findAll(page, size)"
```

---

### Task 4: Update `ItemController` and its tests

**Files:**
- Modify: `src/main/java/com/example/itemlistmanager/controller/ItemController.java`
- Modify: `src/test/java/com/example/itemlistmanager/controller/ItemControllerTest.java`

- [ ] **Step 1: Replace `ItemControllerTest.java` content**

```java
package com.example.itemlistmanager.controller;

import com.example.itemlistmanager.exception.GlobalExceptionHandler;
import com.example.itemlistmanager.exception.InvalidPaginationException;
import com.example.itemlistmanager.exception.ItemNotFoundException;
import com.example.itemlistmanager.model.Item;
import com.example.itemlistmanager.model.ItemPage;
import com.example.itemlistmanager.service.ItemService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {ItemController.class, GlobalExceptionHandler.class})
class ItemControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ItemService itemService;

    // ============ GET /items (paginated) ============

    @Test
    void getAll_returnsPageWithDefaults() throws Exception {
        ItemPage page = new ItemPage(List.of(new Item(1L, "Buy milk")), 0, 20, 1L, 1);
        when(itemService.findAll(0, 20)).thenReturn(page);

        mockMvc.perform(get("/items"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(1))
                .andExpect(jsonPath("$.items[0].description").value("Buy milk"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    @Test
    void getAll_respectsExplicitPageAndSize() throws Exception {
        ItemPage page = new ItemPage(List.of(new Item(2L, "Buy bread")), 1, 10, 15L, 2);
        when(itemService.findAll(1, 10)).thenReturn(page);

        mockMvc.perform(get("/items?page=1&size=10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalItems").value(15))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void getAll_returns400_whenSizeExceedsMax() throws Exception {
        when(itemService.findAll(0, 101))
                .thenThrow(new InvalidPaginationException("size must be <= 100"));

        mockMvc.perform(get("/items?page=0&size=101"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getAll_returns400_whenPageIsNegative() throws Exception {
        when(itemService.findAll(-1, 20))
                .thenThrow(new InvalidPaginationException("page must be >= 0"));

        mockMvc.perform(get("/items?page=-1&size=20"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getAll_returns400_whenSizeIsZero() throws Exception {
        when(itemService.findAll(0, 0))
                .thenThrow(new InvalidPaginationException("size must be >= 1"));

        mockMvc.perform(get("/items?page=0&size=0"))
                .andExpect(status().isBadRequest());
    }

    // ============ POST /items ============

    @Test
    @SuppressWarnings("null")
    void create_returns201WithCreatedItem() throws Exception {
        when(itemService.create("Buy milk")).thenReturn(new Item(1L, "Buy milk"));

        String body = Objects.requireNonNull(objectMapper.writeValueAsString(Map.of("description", "Buy milk")));
        mockMvc.perform(post("/items")
                        .contentType(Objects.requireNonNull(MediaType.APPLICATION_JSON))
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.description").value("Buy milk"));
    }

    // ============ GET /items/{id} ============

    @Test
    void getById_returns200_whenFound() throws Exception {
        when(itemService.findById(1L)).thenReturn(new Item(1L, "Buy milk"));

        mockMvc.perform(get("/items/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.description").value("Buy milk"));
    }

    @Test
    void getById_returns404_whenNotFound() throws Exception {
        when(itemService.findById(99L)).thenThrow(new ItemNotFoundException(99L));

        mockMvc.perform(get("/items/99"))
                .andExpect(status().isNotFound());
    }

    // ============ PUT /items/{id} ============

    @Test
    void update_returns200WithUpdatedItem() throws Exception {
        when(itemService.update(1L, "Buy oat milk")).thenReturn(new Item(1L, "Buy oat milk"));

        String body = Objects.requireNonNull(objectMapper.writeValueAsString(Map.of("description", "Buy oat milk")));
        mockMvc.perform(put("/items/1")
                        .contentType(Objects.requireNonNull(MediaType.APPLICATION_JSON))
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Buy oat milk"));
    }

    @Test
    void update_returns404_whenNotFound() throws Exception {
        when(itemService.update(eq(99L), anyString())).thenThrow(new ItemNotFoundException(99L));

        String body = Objects.requireNonNull(objectMapper.writeValueAsString(Map.of("description", "X")));
        mockMvc.perform(put("/items/99")
                        .contentType(Objects.requireNonNull(MediaType.APPLICATION_JSON))
                        .content(body))
                .andExpect(status().isNotFound());
    }

    // ============ DELETE /items/{id} ============

    @Test
    void delete_returns204_whenFound() throws Exception {
        doNothing().when(itemService).delete(1L);

        mockMvc.perform(delete("/items/1"))
                .andExpect(status().isNoContent());
    }

    @Test
    void delete_returns404_whenNotFound() throws Exception {
        doThrow(new ItemNotFoundException(99L)).when(itemService).delete(99L);

        mockMvc.perform(delete("/items/99"))
                .andExpect(status().isNotFound());
    }
}
```

- [ ] **Step 2: Run controller tests — expect failures**

```bash
mvn test -pl . -Dtest=ItemControllerTest -q 2>&1 | tail -10
```

Expected: FAIL (controller still returns `List<Item>`, not `ItemPage`)

- [ ] **Step 3: Replace `ItemController.java` content**

```java
package com.example.itemlistmanager.controller;

import com.example.itemlistmanager.model.Item;
import com.example.itemlistmanager.model.ItemPage;
import com.example.itemlistmanager.service.ItemService;
import org.springframework.http.HttpStatus;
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

import java.util.Map;

/** REST controller for item CRUD operations. */
@RestController
@RequestMapping("/items")
public final class ItemController {

    /** The item service. */
    private final ItemService itemService;

    /**
     * Constructs the controller.
     *
     * @param service the item service
     */
    public ItemController(final ItemService service) {
        this.itemService = service;
    }

    /**
     * Returns a paginated list of items.
     * Defaults to page 0, size 20. Maximum size is 100.
     *
     * @param page zero-based page index (default 0)
     * @param size page size between 1 and 100 (default 20)
     * @return paginated item envelope
     */
    @GetMapping
    public ItemPage getAll(
            @RequestParam(defaultValue = "0") final int page,
            @RequestParam(defaultValue = "20") final int size) {
        return itemService.findAll(page, size);
    }

    /**
     * Creates a new item.
     *
     * @param body request body containing description
     * @return the created item
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Item create(@RequestBody final Map<String, String> body) {
        return itemService.create(body.get("description"));
    }

    /**
     * Finds an item by ID.
     *
     * @param id the item ID
     * @return the found item
     */
    @GetMapping("/{id}")
    public Item getById(@PathVariable final long id) {
        return itemService.findById(id);
    }

    /**
     * Updates an existing item.
     *
     * @param id   the item ID
     * @param body request body containing new description
     * @return the updated item
     */
    @PutMapping("/{id}")
    public Item update(
            @PathVariable final long id,
            @RequestBody final Map<String, String> body) {
        return itemService.update(id, body.get("description"));
    }

    /**
     * Deletes an item by ID.
     *
     * @param id the item ID
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable final long id) {
        itemService.delete(id);
    }
}
```

- [ ] **Step 4: Run all tests — verify they all pass**

```bash
mvn test -q 2>&1 | tail -10
```

Expected: `Tests run: 22, Failures: 0, Errors: 0`

- [ ] **Step 5: Run checkstyle**

```bash
mvn checkstyle:check -q 2>&1 | tail -5
```

Expected: `BUILD SUCCESS`

- [ ] **Step 6: Commit**

```bash
git add src/main/java/com/example/itemlistmanager/controller/ItemController.java \
        src/test/java/com/example/itemlistmanager/controller/ItemControllerTest.java
git commit -m "feat: add pagination to GET /items with query params page and size"
```
