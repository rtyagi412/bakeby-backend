# Intent: find stores near a location
Author: rtyagi412 (backend). Status: approved.
## Problem
Customers can list stores by city or locality, but cannot ask "which stores are near me".
A customer in Gurugram has to scan the whole list and guess which store is closest.
The future AI ordering agent has the same gap: given a customer's location, it cannot find the nearest store.
## Proposed outcome
Anyone, without logging in, can call GET /api/v1/stores/nearby with latitude, longitude and an optional radiusKm,
and get the active stores within that radius, nearest first (ties by name).
radiusKm defaults to 5 and can be at most 25. A store exactly on the radius edge counts as inside.
Each store shows the same summary as GET /api/v1/stores, plus distanceKm, the straight-line distance rounded to 1 decimal.
Results are paged like GET /api/v1/stores: 20 per page by default, at most 100.
Customers can narrow the result to stores that support pickup or delivery.
No store within the radius returns an empty list.
Missing or invalid latitude, longitude or radiusKm (latitude outside -90..90, longitude outside -180..180,
radiusKm not above 0 or above 25) returns a 400 error.
The same capability can later be offered to an AI agent as a "find nearby stores" tool.
## Affected users and systems
Customers (anonymous), a future AI ordering agent, the catalog module, the stores table.
## Constraints
Public, no login. Inactive stores are never shown.
Distance is straight-line, not road or travel distance. No maps provider.
A customer's coordinates are never logged or stored; logs may only say which parameters were present.
City and locality filters are not offered on this endpoint.
Catalog stays read-only: no admin or write API.
## Open questions
None.
