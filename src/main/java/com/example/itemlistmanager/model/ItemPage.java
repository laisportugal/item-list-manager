package com.example.itemlistmanager.model;

import java.util.List;

public record ItemPage(
        List<Item> items,
        int page,
        int size,
        long totalItems,
        int totalPages) { }
