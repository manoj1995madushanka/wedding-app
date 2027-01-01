# Wedding app

One website for a Sri Lankan wedding: find a partner, match horoscopes, plan the budget together, and hire vendors.

- What to build: [docs/specs](docs/specs/README.md)
- What the words mean: [GLOSSARY.md](GLOSSARY.md)

## Run the backend

You need Java 21, Docker, and `heif-convert`, which reads photos from iPhones:

```sh
brew install libheif                                        # on a Mac
sudo apt install libheif-examples libheif-plugin-libde265   # on Debian or Ubuntu
```

Without the second package on Debian or Ubuntu, `heif-convert` starts but cannot read photos from iPhones.

```sh
docker compose up -d        # PostgreSQL, and a mail catcher at http://localhost:8025
cd backend
./mvnw spring-boot:run      # http://localhost:8080/actuator/health
```

To start it from an IDE, run `WeddingApplication` with the Spring profile `local`. Uploaded files go to a folder `local-files`, which git ignores.

Emails go to the mail catcher. SMS are not sent: the backend prints each one in its log. This works only with the profile `local`, and there is no real SMS sender yet, so the backend does not start without that profile.

## Test the backend

```sh
cd backend
./mvnw test
```

Docker must be running, because the tests start their own PostgreSQL and mail catcher. They do not touch your local data. The tests for iPhone photos need `heif-convert`.

## Run the frontend

You need Node 26.

```sh
cd frontend
npm ci
npm run dev                 # http://localhost:5173
```

The pages open without the backend, but signing up and logging in need it. Calls to `/api` go to the backend at port 8080.

To sign up, enter any phone number that could exist, such as 077 123 4567. No SMS is sent. The backend prints the code in its log:

```
SMS to +94771234567: Your Wedding App code is 123456. Never give it to anybody.
```

Logging in on another browser, or in a private window, also needs a code from the log, and so does a password reset. Each
number gets at most three codes an hour.

The code for an email address, which you can add in the settings, is in the mail catcher at http://localhost:8025.

## Make an administrator

Administrators see pages that other people do not, such as the open data requests. Only a command on the server can make
one. Sign up on the website first, and get an authenticator app, such as Google Authenticator, on your phone. Then run this
with your own number and reason. The backend can keep running meanwhile.

```sh
cd backend
./mvnw -q spring-boot:run -Dspring-boot.run.arguments='--administrator=add "--phone=077 123 4567" "--reason=Runs the website"'
```

It prints a key, only this once. In the app, choose "Enter a setup key", then "Time based". Reload the website, open
"Administration" in the menu, and enter the code that the app shows.

| Instead of `add` | What it does |
| --- | --- |
| `new-key` | Makes a new key, for somebody who lost the app. The old one stops working |
| `remove` | Takes the role away at once |

Everything that administrators do with the data of others, and each of these commands, is in the table `accounts.action_log`.

## Test the frontend

```sh
cd frontend
npx playwright install chromium-headless-shell   # once, the browser for the tests
npm run check
```

`check` runs everything: API types, code rules, types, `npm test`, and `npm run test:e2e` in a real browser at 360 and 1280 px.

## See the tests on GitHub

GitHub runs all tests of both sides after every push, on any branch. The results are at
[Actions](https://github.com/manoj1995madushanka/wedding-app/actions): a green tick means that everything passed, a red cross
that something failed. Click a run, then `Backend` or `Frontend`, to read why.

[tests.yml](.github/workflows/tests.yml) says what runs, and with which exact versions of Java and Node.

## Change the API

After changing a controller, or a request or response record, run this and commit both files it writes:

```sh
cd frontend
npm run api:update          # backend/openapi.json and frontend/src/shared/api/schema.d.ts
```

If you forget, `./mvnw test` or `npm run check` fails. Every field counts as always present unless the record marks it `@Nullable`.

## Add a language

Copy these two folders to a folder with the language code, such as `ta`, and translate the texts. Nothing else changes, and the tests on each side list any missing text.

- `frontend/src/i18n/en`: everything on the screen
- `backend/src/main/resources/i18n/en`: emails and SMS
