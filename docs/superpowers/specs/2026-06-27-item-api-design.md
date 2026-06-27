# Item REST API — Design Spec

Date: 2026-06-27

## Overview

A Spring Boot 3.5.3 REST API managing a collection of `Item` resources stored in memory. No database. Java 21.

## Data Model

`Item` — Java record

| Field         | Type     | Notes                           |
| ------------- | -------- | ------------------------------- |
| `id`          | `long`   | Auto-incremented by the service |
| `description` | `String` | Required, non-blank             |

**Why `record` and not `class`:** `Item` is pure data with no behavior or inheritance needs. A record auto-generates `equals`, `hashCode`, `toString`, and accessors with no boilerplate. Immutability is intentional — the service replaces items on update (`items.set(index, new Item(id, description))`) rather than mutating state, which is safer with an in-memory list.

## Architecture

Controller + Service layering. Three classes beyond the main application entry point.

| Class            | Package                       | Responsibility                                                        |
| ---------------- | ----------------------------- | --------------------------------------------------------------------- |
| `Item`           | `com.example.demo.model`      | Immutable record holding id and description                           |
| `ItemService`    | `com.example.demo.service`    | Owns the in-memory `List<Item>`, generates IDs, implements CRUD logic |

**Why `AtomicLong` for the ID counter:** With no database to auto-increment IDs, the service maintains its own counter. `AtomicLong` is used instead of a plain `long` to be thread-safe — concurrent requests will each get a unique ID without race conditions.
| `ItemController` | `com.example.demo.controller` | Maps HTTP endpoints to `ItemService` calls, handles HTTP status codes |

## Endpoints

| Method | Path          | Request body               | Success            | Error |
| ------ | ------------- | -------------------------- | ------------------ | ----- |
| GET    | `/items`      | —                          | 200 + list         | —     |
| POST   | `/items`      | `{ "description": "..." }` | 201 + created item | —     |
| GET    | `/items/{id}` | —                          | 200 + item         | 404   |
| PUT    | `/items/{id}` | `{ "description": "..." }` | 200 + updated item | 404   |
| DELETE | `/items/{id}` | —                          | 204                | 404   |

## Error Handling

404 responses are returned when an item with the given `id` does not exist. A custom `ItemNotFoundException` (extending `RuntimeException`) is thrown by the service and mapped to HTTP 404 via `@ControllerAdvice`.

## Tests

| Test class           | Type                                    | Covers                                                                   |
| -------------------- | --------------------------------------- | ------------------------------------------------------------------------ |
| `ItemServiceTest`    | Unit (plain JUnit, no Spring context)   | All CRUD methods — list, create, get (found + not found), update, delete |
| `ItemControllerTest` | `@WebMvcTest` with mocked `ItemService` | All endpoints — happy path + 404 cases                                   |

## README

A `README.md` at the project root explaining:

- What the project is
- Prerequisites (Java 21, Maven)
- How to run: `./mvnw spring-boot:run` (or `mvn spring-boot:run`)
- How to run tests: `./mvnw test`
- A list of available endpoints with example `curl` commands

## Project Cleanup

Remove the following generated files that are not needed:

- `HELP.md`
- `mvnw`
- `mvnw.cmd`
