# Railway Reservation System

A responsive railway reservation dashboard built with HTML, CSS, JavaScript, Java Spring Boot, and MySQL.

## Run

1. Install Java 17+ and Maven.
2. Run the SQL in `database/schema.sql` in MySQL.
3. Set `DB_USERNAME` and `DB_PASSWORD` if your local MySQL credentials differ.
4. Start the app:

```bash
mvn spring-boot:run
```

Open http://localhost:8080.

The search UI remains usable with demo results when MySQL is not running. When the database is available, `/api/trains/search` reads from the `trains` table.

## Data structure demonstration endpoints

- `POST /api/reservations/book` uses an array and greedy contiguous seat allocation. Full trains enter the FIFO waiting queue.
- `GET /api/reservations/pnr/{pnr}` uses the PNR hash table for constant-time lookup.
- `DELETE /api/reservations/{pnr}` removes a reservation from the linked list, returns its seats, promotes the queue, and pushes the cancellation onto the LIFO stack.
- `GET /api/reservations/search?query=Rajdhani` uses linear search.
- `GET /api/reservations/train/{trainNumber}` uses merge sort followed by binary search.
- `GET /api/reservations/algorithm-status` reports the live structure counts used by the dashboard.
