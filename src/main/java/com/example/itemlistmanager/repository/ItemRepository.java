package com.example.itemlistmanager.repository;

import com.example.itemlistmanager.model.Item;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ItemRepository extends JpaRepository<Item, Long> {

    Page<Item> findByDescriptionContainingIgnoreCase(String query, Pageable pageable);
}
