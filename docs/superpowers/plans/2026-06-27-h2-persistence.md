# H2 Persistence + Search Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the in-memory ArrayList store with H2 via Spring Data JPA, and add case-insensitive substring search to `GET /items`.

**Architecture:** `Item` becomes a JPA entity. `ItemRepository` extends `JpaRepository` and provides a derived query for search. `ItemService` delegates all persistence to the repository and builds `ItemPage` from Spring's `Page<Item>`. `ItemController` gains a `query` param passed through to the service. `ItemServiceTest` becomes `@DataJpaTest` with real H2; `ItemControllerTest` stays `@WebMvcTest` with updated mock signatures.

**Tech Stack:** Java 21, Spring Boot 3.5, Spring Data JPA, H2, JUnit 5, AssertJ, MockMvc

---

## File Map

| Action | File | Responsibility |
|--------|------|----------------|
| Modify | `pom.xml` | Add JPA + H2 dependencies |
| Modify | `src/main/resources/application.properties` | H2 datasource config |
| Modify | `src/main/java/com/example/itemlistmanager/model/Item.java` | Convert record → JPA entity |
| Create | `src/main/java/com/example/itemlistmanager/repository/ItemRepository.java` | JPA repository + search query |
| Modify | `src/main/java/com/example/itemlistmanager/service/ItemService.java` | Use repository, add query param to findAll |
| Modify | `src/main/java/com/example/itemlistmanager/controller/ItemController.java` | Add query param to getAll |
| Modify | `src/test/java/com/example/itemlistmanager/service/ItemServiceTest.java` | @DataJpaTest, real H2, search tests |
| Modify | `src/test/java/com/example/itemlistmanager/controller/ItemControllerTest.java` | Update mock signatures for query param |

---

### Task 1: Add JPA + H2 dependencies and configure datasource

**Files:**
- Modify: `pom.xml`
- Modify: `src/main/resources/application.properties`

- [ ] **Step 1: Add dependencies to `pom.xml`**

Add inside `<dependencies>`:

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

- [ ] **Step 2: Configure H2 in `application.properties`**

Replace the file contents:

```properties
spring.application.name=item-list-manager
spring.datasource.url=jdbc:h2:mem:itemdb
spring.h2.console.enabled=true
spring.jpa.hibernate.ddl-auto=create-drop
```

- [ ] **Step 3: Compile to verify dependencies resolve**

```bash
mvn compile -q
```

Expected: `BUILD SUCCESS`

---

### Task 2: Convert `Item` from record to JPA entity

**Files:**
- Modify: `src/main/java/com/example/itemlistmanager/model/Item.java`

- [ ] **Step 1: Replace `Item.java`**

```java
package com.example.itemlistmanager.model;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class Item {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String description;

    protected Item() { }

    public Item(String description) {
        this.description = description;
    }

    public Long id() {
        return id;
    }

    public String description() {
        return description;
    }
}
```

- [ ] **Step 2: Compile**

```bash
mvn compile -q
```

Expected: `BUILD SUCCESS` (service/tests will break — that's fine, fixed in later tasks)

---

### Task 3: Create `ItemRepository`

**Files:**
- Create: `src/main/java/com/example/itemlistmanager/repository/ItemRepository.java`

- [ ] **Step 1: Create the repository**

```java
package com.example.itemlistmanager.repository;

import com.example.itemlistmanager.model.Item;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ItemRepository extends JpaRepository<Item, Long> {

    Page<Item> findByDescriptionContainingIgnoreCase(String query, Pageable pageable);
}
```

- [ ] **Step 2: Compile**

```bash
mvn compile -q
```

Expected: `BUILD SUCCESS`

---

### Task 4: Rewrite `ItemService` to use `ItemRepository`

**Files:**
- Modify: `src/main/java/com/example/itemlistmanager/service/ItemService.java`

- [ ] **Step 1: Replace `ItemService.java`**

```java
package com.example.itemlistmanager.service;

import com.example.itemlistmanager.exception.InvalidItemException;
import com.example.itemlistmanager.exception.InvalidPaginationException;
import com.example.itemlistmanager.exception.ItemNotFoundException;
import com.example.itemlistmanager.model.Item;
import com.example.itemlistmanager.model.ItemPage;
import com.example.itemlistmanager.repository.ItemRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public final class ItemService {

    static final int MAX_SIZE = 100;

    private final ItemRepository repository;

    public ItemService(ItemRepository repository) {
        this.repository = repository;
    }

    public ItemPage findAll(int page, int size, String query) {
        if (page < 0) {
            throw new InvalidPaginationException("page must be >= 0");
        }
        if (size < 1) {
            throw new InvalidPaginationException("size must be >= 1");
        }
        if (size > MAX_SIZE) {
            throw new InvalidPaginationException("size must be <= " + MAX_SIZE);
        }
        PageRequest pageable = PageRequest.of(page, size);
        Page<Item> result = (query == null || query.isBlank())
                ? repository.findAll(pageable)
                : repository.findByDescriptionContainingIgnoreCase(query, pageable);
        return toItemPage(result, page, size);
    }

    public Item create(String description) {
        validate(description);
        return repository.save(new Item(description));
    }

    public Item findById(long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ItemNotFoundException(id));
    }

    public Item update(long id, String description) {
        validate(description);
        Item existing = findById(id);
        existing.setDescription(description);
        return repository.save(existing);
    }

    public void delete(long id) {
        if (!repository.existsById(id)) {
            throw new ItemNotFoundException(id);
        }
        repository.deleteById(id);
    }

    private void validate(String description) {
        if (description == null || description.isBlank()) {
            throw new InvalidItemException("description must not be blank");
        }
    }

    private ItemPage toItemPage(Page<Item> page, int pageNum, int size) {
        return new ItemPage(
                List.copyOf(page.getContent()),
                pageNum,
                size,
                page.getTotalElements(),
                page.getTotalPages());
    }
}
```

Note: `update` calls `existing.setDescription(description)` — add `setDescription` to `Item` in this step too:

```java
// Add to Item.java after the getters:
public void setDescription(String description) {
    this.description = description;
}
```

- [ ] **Step 2: Compile**

```bash
mvn compile -q
```

Expected: `BUILD SUCCESS`

---

### Task 5: Update `ItemController` to pass `query` param

**Files:**
- Modify: `src/main/java/com/example/itemlistmanager/controller/ItemController.java`

- [ ] **Step 1: Update `getAll` to accept and pass `query`**

Replace the `getAll` method:

```java
@GetMapping
public ItemPage getAll(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @RequestParam(defaultValue = "") String query) {
    return itemService.findAll(page, size, query);
}
```

- [ ] **Step 2: Compile**

```bash
mvn compile -q
```

Expected: `BUILD SUCCESS`

---

### Task 6: Rewrite `ItemServiceTest` as `@DataJpaTest`

**Files:**
- Modify: `src/test/java/com/example/itemlistmanager/service/ItemServiceTest.java`

- [ ] **Step 1: Replace `ItemServiceTest.java`**

```java
package com.example.itemlistmanager.service;

import com.example.itemlistmanager.exception.InvalidItemException;
import com.example.itemlistmanager.exception.InvalidPaginationException;
import com.example.itemlistmanager.exception.ItemNotFoundException;
import com.example.itemlistmanager.model.Item;
import com.example.itemlistmanager.model.ItemPage;
import com.example.itemlistmanager.repository.ItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
class ItemServiceTest {

    @Autowired
    private ItemRepository repository;

    private ItemService service;

    @BeforeEach
    void setUp() {
        service = new ItemService(repository);
    }

    // ============ findAll ============

    @Test
    void findAll_givenNoItems_returnsEmptyPage() {
        // when
        ItemPage result = service.findAll(0, 20, "");

        // then
        assertThat(result.items()).isEmpty();
        assertThat(result.totalItems()).isZero();
        assertThat(result.totalPages()).isZero();
    }

    @Test
    void findAll_givenItems_returnsCorrectPage() {
        // given
        for (int i = 0; i < 25; i++) {
            service.create("Item " + i);
        }

        // when
        ItemPage result = service.findAll(0, 10, "");

        // then
        assertThat(result.items()).hasSize(10);
        assertThat(result.totalItems()).isEqualTo(25);
        assertThat(result.totalPages()).isEqualTo(3);
    }

    @Test
    void findAll_givenQuery_returnsOnlyMatchingItems() {
        // given
        service.create("Buy milk");
        service.create("Buy bread");
        service.create("Take out trash");

        // when
        ItemPage result = service.findAll(0, 20, "buy");

        // then
        assertThat(result.items()).hasSize(2);
        assertThat(result.items()).allMatch(i -> i.description().toLowerCase().contains("buy"));
    }

    @Test
    void findAll_givenQueryWithNoMatch_returnsEmptyPage() {
        // given
        service.create("Buy milk");

        // when
        ItemPage result = service.findAll(0, 20, "xyz");

        // then
        assertThat(result.items()).isEmpty();
        assertThat(result.totalItems()).isZero();
    }

    @Test
    void findAll_givenNegativePage_throwsInvalidPaginationException() {
        // given / when / then
        assertThatThrownBy(() -> service.findAll(-1, 20, ""))
                .isInstanceOf(InvalidPaginationException.class)
                .hasMessageContaining("page");
    }

    @Test
    void findAll_givenSizeZero_throwsInvalidPaginationException() {
        // given / when / then
        assertThatThrownBy(() -> service.findAll(0, 0, ""))
                .isInstanceOf(InvalidPaginationException.class)
                .hasMessageContaining("size");
    }

    @Test
    void findAll_givenSizeExceedsMax_throwsInvalidPaginationException() {
        // given / when / then
        assertThatThrownBy(() -> service.findAll(0, 101, ""))
                .isInstanceOf(InvalidPaginationException.class)
                .hasMessageContaining("size");
    }

    // ============ create ============

    @Test
    void create_givenValidDescription_persistsAndAssignsId() {
        // when
        Item item = service.create("Buy milk");

        // then
        assertThat(item.id()).isNotNull();
        assertThat(item.description()).isEqualTo("Buy milk");
        assertThat(service.findAll(0, 20, "").totalItems()).isEqualTo(1);
    }

    @Test
    void create_givenBlankDescription_throwsInvalidItemException() {
        // given / when / then
        assertThatThrownBy(() -> service.create("  "))
                .isInstanceOf(InvalidItemException.class);
    }

    @Test
    void create_givenNullDescription_throwsInvalidItemException() {
        // given / when / then
        assertThatThrownBy(() -> service.create(null))
                .isInstanceOf(InvalidItemException.class);
    }

    // ============ findById ============

    @Test
    void findById_givenExistingId_returnsItem() {
        // given
        Item created = service.create("Buy milk");

        // when
        Item found = service.findById(created.id());

        // then
        assertThat(found.id()).isEqualTo(created.id());
        assertThat(found.description()).isEqualTo("Buy milk");
    }

    @Test
    void findById_givenUnknownId_throwsItemNotFoundException() {
        // given / when / then
        assertThatThrownBy(() -> service.findById(999L))
                .isInstanceOf(ItemNotFoundException.class)
                .hasMessageContaining("999");
    }

    // ============ update ============

    @Test
    void update_givenExistingId_replacesDescription() {
        // given
        Item created = service.create("Buy milk");

        // when
        Item updated = service.update(created.id(), "Buy oat milk");

        // then
        assertThat(updated.id()).isEqualTo(created.id());
        assertThat(updated.description()).isEqualTo("Buy oat milk");
    }

    @Test
    void update_givenUnknownId_throwsItemNotFoundException() {
        // given / when / then
        assertThatThrownBy(() -> service.update(999L, "New desc"))
                .isInstanceOf(ItemNotFoundException.class);
    }

    @Test
    void update_givenBlankDescription_throwsInvalidItemException() {
        // given
        Item created = service.create("Buy milk");

        // when / then
        assertThatThrownBy(() -> service.update(created.id(), ""))
                .isInstanceOf(InvalidItemException.class);
    }

    // ============ delete ============

    @Test
    void delete_givenExistingId_removesItem() {
        // given
        Item created = service.create("Buy milk");

        // when
        service.delete(created.id());

        // then
        assertThat(service.findAll(0, 20, "").totalItems()).isZero();
    }

    @Test
    void delete_givenUnknownId_throwsItemNotFoundException() {
        // given / when / then
        assertThatThrownBy(() -> service.delete(999L))
                .isInstanceOf(ItemNotFoundException.class);
    }
}
```

- [ ] **Step 2: Run service tests**

```bash
mvn test -Dtest=ItemServiceTest 2>&1 | grep "Tests run:"
```

Expected: `Tests run: 17, Failures: 0, Errors: 0`

---

### Task 7: Update `ItemControllerTest` for new `query` param

**Files:**
- Modify: `src/test/java/com/example/itemlistmanager/controller/ItemControllerTest.java`

- [ ] **Step 1: Update all `findAll` mock calls to include `query` param**

Replace every `when(itemService.findAll(x, y))` with `when(itemService.findAll(x, y, ""))` and add two new search tests. Full replacement:

```java
package com.example.itemlistmanager.controller;

import com.example.itemlistmanager.exception.GlobalExceptionHandler;
import com.example.itemlistmanager.exception.InvalidPaginationException;
import com.example.itemlistmanager.exception.ItemNotFoundException;
import com.example.itemlistmanager.model.Item;
import com.example.itemlistmanager.model.ItemPage;
import com.example.itemlistmanager.model.ItemRequest;
import com.example.itemlistmanager.service.ItemService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Objects;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {ItemController.class, GlobalExceptionHandler.class})
class ItemControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ItemService itemService;

    // ============ GET /items ============

    @Test
    void getAll_givenNoParams_returnsPageWithDefaults() throws Exception {
        // given
        ItemPage page = new ItemPage(List.of(new Item("Buy milk")), 0, 20, 1L, 1);
        when(itemService.findAll(0, 20, "")).thenReturn(page);

        // when / then
        mockMvc.perform(get("/items"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].description").value("Buy milk"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    @Test
    void getAll_givenQuery_returnsFilteredPage() throws Exception {
        // given
        ItemPage page = new ItemPage(List.of(new Item("Buy milk")), 0, 20, 1L, 1);
        when(itemService.findAll(0, 20, "milk")).thenReturn(page);

        // when / then
        mockMvc.perform(get("/items?query=milk"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].description").value("Buy milk"))
                .andExpect(jsonPath("$.totalItems").value(1));
    }

    @Test
    void getAll_givenExplicitPageAndSize_returnsCorrectPage() throws Exception {
        // given
        ItemPage page = new ItemPage(List.of(new Item("Buy bread")), 1, 10, 15L, 2);
        when(itemService.findAll(1, 10, "")).thenReturn(page);

        // when / then
        mockMvc.perform(get("/items?page=1&size=10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalItems").value(15))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void getAll_givenSizeExceedsMax_returns400() throws Exception {
        // given
        when(itemService.findAll(0, 101, ""))
                .thenThrow(new InvalidPaginationException("size must be <= 100"));

        // when / then
        mockMvc.perform(get("/items?page=0&size=101"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getAll_givenNegativePage_returns400() throws Exception {
        // given
        when(itemService.findAll(-1, 20, ""))
                .thenThrow(new InvalidPaginationException("page must be >= 0"));

        // when / then
        mockMvc.perform(get("/items?page=-1&size=20"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getAll_givenSizeZero_returns400() throws Exception {
        // given
        when(itemService.findAll(0, 0, ""))
                .thenThrow(new InvalidPaginationException("size must be >= 1"));

        // when / then
        mockMvc.perform(get("/items?page=0&size=0"))
                .andExpect(status().isBadRequest());
    }

    // ============ POST /items ============

    @Test
    @SuppressWarnings("null")
    void create_givenValidRequest_returns201WithItem() throws Exception {
        // given
        when(itemService.create("Buy milk")).thenReturn(new Item("Buy milk"));
        String body = Objects.requireNonNull(objectMapper.writeValueAsString(new ItemRequest("Buy milk")));

        // when / then
        mockMvc.perform(post("/items")
                        .contentType(Objects.requireNonNull(MediaType.APPLICATION_JSON))
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.description").value("Buy milk"));
    }

    // ============ GET /items/{id} ============

    @Test
    void getById_givenExistingId_returns200WithItem() throws Exception {
        // given
        Item item = new Item("Buy milk");
        when(itemService.findById(1L)).thenReturn(item);

        // when / then
        mockMvc.perform(get("/items/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Buy milk"));
    }

    @Test
    void getById_givenUnknownId_returns404() throws Exception {
        // given
        when(itemService.findById(99L)).thenThrow(new ItemNotFoundException(99L));

        // when / then
        mockMvc.perform(get("/items/99"))
                .andExpect(status().isNotFound());
    }

    // ============ PUT /items/{id} ============

    @Test
    @SuppressWarnings("null")
    void update_givenExistingId_returns200WithUpdatedItem() throws Exception {
        // given
        when(itemService.update(1L, "Buy oat milk")).thenReturn(new Item("Buy oat milk"));
        String body = Objects.requireNonNull(objectMapper.writeValueAsString(new ItemRequest("Buy oat milk")));

        // when / then
        mockMvc.perform(put("/items/1")
                        .contentType(Objects.requireNonNull(MediaType.APPLICATION_JSON))
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Buy oat milk"));
    }

    @Test
    @SuppressWarnings("null")
    void update_givenUnknownId_returns404() throws Exception {
        // given
        when(itemService.update(eq(99L), anyString())).thenThrow(new ItemNotFoundException(99L));
        String body = Objects.requireNonNull(objectMapper.writeValueAsString(new ItemRequest("X")));

        // when / then
        mockMvc.perform(put("/items/99")
                        .contentType(Objects.requireNonNull(MediaType.APPLICATION_JSON))
                        .content(body))
                .andExpect(status().isNotFound());
    }

    // ============ DELETE /items/{id} ============

    @Test
    void delete_givenExistingId_returns204() throws Exception {
        // given
        doNothing().when(itemService).delete(1L);

        // when / then
        mockMvc.perform(delete("/items/1"))
                .andExpect(status().isNoContent());
    }

    @Test
    void delete_givenUnknownId_returns404() throws Exception {
        // given
        doThrow(new ItemNotFoundException(99L)).when(itemService).delete(anyLong());

        // when / then
        mockMvc.perform(delete("/items/99"))
                .andExpect(status().isNotFound());
    }
}
```

- [ ] **Step 2: Run all tests**

```bash
mvn test 2>&1 | grep "Tests run:"
```

Expected: all tests pass (roughly 31 total)
