package com.example.itemlistmanager.exception;

public final class ItemNotFoundException extends RuntimeException {

    public ItemNotFoundException(final long id) {
        super("Item not found: " + id);
    }
}
