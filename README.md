# Wedding app

One website for a Sri Lankan wedding: find a partner, match horoscopes, plan the budget together, and hire vendors.

- What to build: [docs/specs](docs/specs/README.md)
- What the words mean: [GLOSSARY.md](GLOSSARY.md)

## Run the backend

You need Java 21 and Docker.

```sh
docker compose up -d        # PostgreSQL, and a mail catcher at http://localhost:8025
cd backend
./mvnw spring-boot:run      # http://localhost:8080/actuator/health
```

To start it from an IDE, run `WeddingApplication` with the Spring profile `local`.

## Test the backend

```sh
cd backend
./mvnw test
```

Docker must be running, because the tests start their own PostgreSQL. They do not touch your local data.
