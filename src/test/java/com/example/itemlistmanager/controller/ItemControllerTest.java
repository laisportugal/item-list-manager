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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;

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

    private ItemPage buildPage(List<Item> items, int page, int size, long total, int totalPages) {
        return new ItemPage(items, page, size, total, totalPages);
    }

    private MockHttpServletRequestBuilder jsonBody(
            MockHttpServletRequestBuilder builder,
            Object body) throws Exception {
        return builder
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body));
    }

    // ============ GET /items ============

    @Test
    void getAll_givenNoParams_returnsPageWithDefaults() throws Exception {
        // given
        ItemPage page = buildPage(List.of(new Item("First item")), 0, 20, 1L, 1);
        when(itemService.findAll(0, 20, "")).thenReturn(page);

        // when / then
        mockMvc.perform(get("/items"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].description").value("First item"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    @Test
    void getAll_givenExplicitPageAndSize_returnsCorrectPage() throws Exception {
        // given
        ItemPage page = buildPage(List.of(new Item("Second item")), 1, 10, 15L, 2);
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
    void getAll_givenQuery_returnsFilteredPage() throws Exception {
        // given
        ItemPage page = buildPage(List.of(new Item("First item")), 0, 20, 1L, 1);
        when(itemService.findAll(0, 20, "first")).thenReturn(page);

        // when / then
        mockMvc.perform(get("/items?query=first"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].description").value("First item"))
                .andExpect(jsonPath("$.totalItems").value(1));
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
    void create_givenValidRequest_returns201WithItem() throws Exception {
        // given
        when(itemService.create("First item")).thenReturn(new Item("First item"));

        // when / then
        mockMvc.perform(jsonBody(post("/items"), new ItemRequest("First item")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.description").value("First item"));
    }

    // ============ GET /items/{id} ============

    @Test
    void getById_givenExistingId_returns200WithItem() throws Exception {
        // given
        when(itemService.findById(1L)).thenReturn(new Item("First item"));

        // when / then
        mockMvc.perform(get("/items/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("First item"));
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
    void update_givenExistingId_returns200WithUpdatedItem() throws Exception {
        // given
        when(itemService.update(1L, "Updated item")).thenReturn(new Item("Updated item"));

        // when / then
        mockMvc.perform(jsonBody(put("/items/1"), new ItemRequest("Updated item")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Updated item"));
    }

    @Test
    void update_givenUnknownId_returns404() throws Exception {
        // given
        when(itemService.update(eq(99L), anyString())).thenThrow(new ItemNotFoundException(99L));

        // when / then
        mockMvc.perform(jsonBody(put("/items/99"), new ItemRequest("X")))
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
