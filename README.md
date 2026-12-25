# Player auction

Register leagues, players and teams, then run a spin-the-wheel player auction.

- **Backend:** Java 21, Spring Boot (`backend/`)
- **Frontend:** Angular (`frontend/`)
- **Database:** PostgreSQL on Neon. Flyway creates the tables on first start.
- **Hosting:** one Docker web service on Render (`Dockerfile`, `render.yaml`). It serves both the API and the Angular app.

## Run it on your computer

You need Java 21, Maven, Node 24 and a PostgreSQL database.

```bash
# the API, on http://localhost:8080
cd backend
DATABASE_URL=postgresql://postgres@localhost:5432/player_auction mvn spring-boot:run

# the Angular app, on http://localhost:4200, in a second window
cd frontend
npm install
npm start
```

## Tests

They need an empty PostgreSQL database.

```bash
cd backend
TEST_DATABASE_URL=postgresql://postgres@localhost:5432/player_auction_test mvn test
```

## Settings

| Variable | What it is |
| --- | --- |
| `DATABASE_URL` | Neon's connection string, as Neon shows it. Use the direct one, not the pooled one. |
| `ALLOW_SIGNUP` | `false` stops new accounts from being created. Existing ones keep working. |

## Deploy

Render builds and deploys every push to the main branch. To set it up from scratch, create a **Blueprint** in Render
from this repository and paste the Neon connection string when it asks for `DATABASE_URL`.

## How it fits together

- Every change goes through `LeagueService`, which locks the league, checks the rules in `AuctionRules`, and returns the whole league.
- The server picks the player. The wheel in the browser only turns to the number the server chose.
- Open auction pages ask for changes every 4 seconds, so several devices can follow one auction.
- Photos are shrunk in the browser and kept in the database, because files on Render's free servers do not last.
