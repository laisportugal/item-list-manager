package com.example.itemlistmanager.service;

import com.example.itemlistmanager.exception.InvalidItemException;
import com.example.itemlistmanager.exception.InvalidPaginationException;
import com.example.itemlistmanager.exception.ItemNotFoundException;
import com.example.itemlistmanager.model.Item;
import com.example.itemlistmanager.model.ItemPage;
import com.example.itemlistmanager.repository.ItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
class ItemServiceTest {

    @Autowired
    ItemRepository repository;

    ItemService service;

    @BeforeEach
    void setUp() {
        service = new ItemService(repository);
    }

    private Item createItem(String description) {
        return service.create(description);
    }

    private void createItems(int count) {
        for (int i = 1; i <= count; i++) {
            service.create("Item " + i);
        }
    }

    // ============ findAll ============

    @Nested
    class FindAll {

        @Test
        void findAll_givenNoItems_returnsEmptyPage() {
            // when
            ItemPage result = service.findAll(0, 10, null);

            // then
            assertThat(result.items()).isEmpty();
            assertThat(result.totalItems()).isEqualTo(0L);
            assertThat(result.totalPages()).isEqualTo(0);
        }

        @Test
        void findAll_givenItems_returnsCorrectPage() {
            // given
            createItems(25);

            // when
            ItemPage result = service.findAll(0, 10, null);

            // then
            assertThat(result.items()).hasSize(10);
            assertThat(result.totalItems()).isEqualTo(25L);
            assertThat(result.totalPages()).isEqualTo(3);
        }

        @Test
        void findAll_givenQuery_returnsOnlyMatchingItems() {
            // given
            createItem("First item");
            createItem("Second item");
            createItem("Third thing");

            // when
            ItemPage result = service.findAll(0, 10, "item");

            // then
            assertThat(result.items()).hasSize(2);
            assertThat(result.items()).extracting("description")
                    .containsExactlyInAnyOrder("First item", "Second item");
        }

        @Test
        void findAll_givenQueryWithNoMatch_returnsEmptyPage() {
            // given
            createItem("First item");

            // when
            ItemPage result = service.findAll(0, 10, "xyz");

            // then
            assertThat(result.items()).isEmpty();
        }

        @Test
        void findAll_givenNegativePage_throwsInvalidPaginationException() {
            // given / when / then
            assertThatThrownBy(() -> service.findAll(-1, 10, null))
                    .isInstanceOf(InvalidPaginationException.class);
        }

        @Test
        void findAll_givenSizeZero_throwsInvalidPaginationException() {
            // given / when / then
            assertThatThrownBy(() -> service.findAll(0, 0, null))
                    .isInstanceOf(InvalidPaginationException.class);
        }

        @Test
        void findAll_givenSizeExceedsMax_throwsInvalidPaginationException() {
            // given / when / then
            assertThatThrownBy(() -> service.findAll(0, 101, null))
                    .isInstanceOf(InvalidPaginationException.class);
        }
    }

    // ============ create ============

    @Nested
    class Create {

        @Test
        void create_givenValidDescription_persistsAndAssignsId() {
            // when
            Item item = createItem("First item");

            // then
            assertThat(item.id()).isNotNull();
            assertThat(item.description()).isEqualTo("First item");
            assertThat(repository.count()).isEqualTo(1L);
        }

        @Test
        void create_givenBlankDescription_throwsInvalidItemException() {
            // given / when / then
            assertThatThrownBy(() -> createItem("   "))
                    .isInstanceOf(InvalidItemException.class);
        }

        @Test
        void create_givenNullDescription_throwsInvalidItemException() {
            // given / when / then
            assertThatThrownBy(() -> createItem(null))
                    .isInstanceOf(InvalidItemException.class);
        }
    }

    // ============ findById ============

    @Nested
    class FindById {

        @Test
        void findById_givenExistingId_returnsItem() {
            // given
            Item created = createItem("First item");

            // when
            Item found = service.findById(created.id());

            // then
            assertThat(found.id()).isEqualTo(created.id());
            assertThat(found.description()).isEqualTo("First item");
        }

        @Test
        void findById_givenUnknownId_throwsItemNotFoundException() {
            // given / when / then
            assertThatThrownBy(() -> service.findById(999L))
                    .isInstanceOf(ItemNotFoundException.class)
                    .hasMessageContaining("999");
        }
    }

    // ============ update ============

    @Nested
    class Update {

        @Test
        void update_givenExistingId_replacesDescription() {
            // given
            Item created = createItem("First item");

            // when
            Item updated = service.update(created.id(), "Second item");

            // then
            assertThat(updated.id()).isEqualTo(created.id());
            assertThat(updated.description()).isEqualTo("Second item");
        }

        @Test
        void update_givenUnknownId_throwsItemNotFoundException() {
            // given / when / then
            assertThatThrownBy(() -> service.update(999L, "Second item"))
                    .isInstanceOf(ItemNotFoundException.class);
        }

        @Test
        void update_givenBlankDescription_throwsInvalidItemException() {
            // given
            Item created = createItem("First item");

            // when / then
            assertThatThrownBy(() -> service.update(created.id(), "   "))
                    .isInstanceOf(InvalidItemException.class);
        }
    }

    // ============ delete ============

    @Nested
    class Delete {

        @Test
        void delete_givenExistingId_removesItem() {
            // given
            Item created = createItem("First item");

            // when
            service.delete(created.id());

            // then
            assertThat(service.findAll(0, 10, null).totalItems()).isEqualTo(0L);
        }

        @Test
        void delete_givenUnknownId_throwsItemNotFoundException() {
            // given / when / then
            assertThatThrownBy(() -> service.delete(999L))
                    .isInstanceOf(ItemNotFoundException.class);
        }
    }
}
