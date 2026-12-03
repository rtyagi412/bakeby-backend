# Intent: list stores for customers and agents
Author: rtyagi412 (backend). Status: approved.
## Problem
Customers cannot see which Bake By stores exist, so they cannot pick one to order from.
Products, availability, cart and checkout all depend on a chosen store, so nothing else in the customer flow can start.
An AI ordering agent has the same gap: it has no way to find the stores.
The app also cannot start right now: the stores schema was reworked (UUID ids, Gurugram seed),
the schema and seed migrations both use version V001, and the code that reads stores was removed.
## Proposed outcome
Anyone, without logging in, can call GET /api/v1/stores and get the active stores.
Each store shows a summary: id, name, slug, locality, city, short address, phone,
whether it supports pickup and delivery, and latitude/longitude.
Customers can narrow the list by city, by locality, and by pickup or delivery support.
Results are paged: 20 per page by default, at most 100, sorted by name.
No match returns an empty list. A bad filter or paging value returns a 400 error.
The same capability can later be offered to an AI agent as a "list stores" tool.
The app starts on an empty database with the reworked stores table and its 5 seed stores.
## Affected users and systems
Customers (anonymous), a future AI ordering agent, the catalog module, the stores table and its seed data.
## Constraints
Public, no login. Inactive stores are never shown.
No store code, audit dates or active flag in the response.
Catalog stays read-only: no admin or write API.
## Open questions
None.
