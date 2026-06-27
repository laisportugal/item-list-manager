package com.example.itemlistmanager.service;

import com.example.itemlistmanager.exception.InvalidItemException;
import com.example.itemlistmanager.exception.InvalidPaginationException;
import com.example.itemlistmanager.exception.ItemNotFoundException;
import com.example.itemlistmanager.model.Item;
import com.example.itemlistmanager.model.ItemPage;
import com.example.itemlistmanager.repository.ItemRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public final class ItemService {

    private static final int MAX_SIZE = 100;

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

    @NonNull
    public Item findById(long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ItemNotFoundException(id));
    }

    public Item update(long id, String description) {
        Item existing = findById(id);
        validate(description);
        existing.setDescription(description);
        return repository.save(existing);
    }

    public void delete(long id) {
        repository.delete(findById(id));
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
