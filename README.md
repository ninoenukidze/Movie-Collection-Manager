# Movie Collection Manager

A secured, documented RESTful web service built on the Spring Boot midterm project. Users add **directors**,
add **movies** for them, organize movies with **genres** and upload a **poster image** for each movie.

The final project adds:

- **Spring Security:** HTTP Basic authentication against users stored in the database, with BCrypt passwords.
- **Centralized exception handling:** every error is returned as a structured JSON problem detail.
- **Swagger / OpenAPI documentation:** every endpoint, including the secured ones, can be tried from the browser.
- **Logging:** console and rolling file appenders, a separate error log, and dev/prod profiles. Log entries are
  written for CRUD, security and exception flows, and never contain passwords.
- **Localization (i18n):** Georgian is the primary language and English is the second. Error, validation and
  status messages are all translated.

**Tech:** Java 21, Spring Boot 4.1 (Web MVC, Data JPA, Validation, Security), springdoc-openapi 3.2, H2 database.

## Running

```bash
./mvnw spring-boot:run
```

The app runs on `http://localhost:8080`.

| What                | Where                                                                       |
|---------------------|-----------------------------------------------------------------------------|
| **Swagger UI**      | `http://localhost:8080/swagger-ui.html`                                     |
| OpenAPI JSON        | `http://localhost:8080/v3/api-docs`                                         |
| H2 database console | `http://localhost:8080/h2-console` (JDBC URL `jdbc:h2:file:./data/movies-db`, user `sa`, no password) |
| HTML upload form    | `http://localhost:8080/upload.html` (the browser asks you to sign in)       |
| Uploaded posters    | `./uploads` folder                                                          |
| Log files           | `./logs` folder (`movie-collection-manager.log`, `movie-collection-manager-error.log`) |
| Service status      | `http://localhost:8080/api/status` (try `?lang=en`)                          |

### Profiles

| Profile           | How to run                                              | What changes                                         |
|-------------------|---------------------------------------------------------|------------------------------------------------------|
| `dev` (default)   | `./mvnw spring-boot:run`                                | Colored console, app logs at DEBUG, SQL logged, H2 console on |
| `prod`            | `./mvnw spring-boot:run -Dspring-boot.run.profiles=prod` | Plain console, app at INFO, libraries at WARN, H2 console off, passwords from `ADMIN_PASSWORD` / `USER_PASSWORD`, log folder from `LOG_DIR` |

### Default accounts

These are created on startup if they don't exist yet. You can change them in `application.properties`.

| Username | Password   | Role  |
|----------|------------|-------|
| `admin`  | `admin123` | ADMIN |
| `user`   | `user123`  | USER  |

You can create more accounts with `POST /api/auth/register`.

## Security

Configured in `config/SecurityConfig.java`, which replaces Spring Boot's default security setup.

| Who can call it      | Endpoints                                                                                     |
|----------------------|-----------------------------------------------------------------------------------------------|
| Anyone (public)      | every `GET` under `/api/directors`, `/api/movies`, `/api/genres`; `POST /api/auth/register`; Swagger UI and `/v3/api-docs` |
| Authenticated users  | `GET /api/profile` and every write operation (`POST`, `PUT`, `DELETE`)                         |

- **Authentication:** HTTP Basic, with no HTML login form. The client sends `Authorization: Basic base64(username:password)`
  with each request.
- **Stateless:** `SessionCreationPolicy.STATELESS`, so no HTTP session or cookie is created.
- **CSRF:** disabled (`csrf.disable()`) because this is a pure REST API that doesn't use cookies or HTML forms.
- **Logout:** `POST /logout` clears the security context and returns `200 OK` instead of redirecting to a login page.
  With stateless HTTP Basic, the client logs out simply by no longer sending the `Authorization` header.
- **Users in the database:** `AppUser` entity (table `app_users`) → `AppUserRepository` →
  `security/DatabaseUserDetailsService` (implements `UserDetailsService`). Spring Security calls it on every
  authenticated request and compares the password with the stored hash using the `BCryptPasswordEncoder` bean.
- **401/403 as JSON:** security errors happen in servlet filters, before any controller runs. The custom
  `AuthenticationEntryPoint` and `AccessDeniedHandler` pass them to `GlobalExceptionHandler`, so they use the same
  JSON format as every other error.

```bash
# Public: no credentials needed
curl localhost:8080/api/movies

# Protected: without credentials -> 401
curl -i -X POST localhost:8080/api/genres -H "Content-Type: application/json" -d '{"name": "Drama"}'

# Protected: with credentials -> 201
curl -u admin:admin123 -X POST localhost:8080/api/genres -H "Content-Type: application/json" -d '{"name": "Drama"}'

# Register an account and view its profile
curl -X POST localhost:8080/api/auth/register -H "Content-Type: application/json" \
     -d '{"username": "alice", "password": "secret123"}'
curl -u alice:secret123 localhost:8080/api/profile
```

## Swagger UI

Open `http://localhost:8080/swagger-ui.html`:

1. Public endpoints can be tried right away with **Try it out → Execute**.
2. Secured endpoints have a **lock** icon. Click **Authorize**, enter `admin` / `admin123` (or your own account) and
   click **Authorize** again. Swagger UI then sends the credentials with every request.

Every operation has an `@Operation` summary and description. Secured operations are marked with
`@SecurityRequirement(name = "basicAuth")`, and the `basicAuth` scheme is defined in `config/OpenApiConfig.java`.
Paged endpoints show `page`, `size` and `sort` as separate fields (`@ParameterObject`).

## Logging

Logging uses Spring Boot's built-in setup (SLF4J + Logback). Appenders, patterns and rolling are configured in
`src/main/resources/logback-spring.xml`, and profile-specific settings in `application-dev.properties` /
`application-prod.properties`.

| Appender     | Where                                         | Level / filter                 | Rolling policy                                   |
|--------------|-----------------------------------------------|--------------------------------|--------------------------------------------------|
| `CONSOLE`    | standard output                               | dev: everything; prod: INFO+   | none                                             |
| `FILE`       | `logs/movie-collection-manager.log`           | everything at the logger level | daily **and** at 10 MB → `logs/archive/*.log.gz`, keep 30 days, max 1 GB |
| `ERROR_FILE` | `logs/movie-collection-manager-error.log`     | ERROR only (`ThresholdFilter`) | daily and at 10 MB, keep 90 days, max 500 MB     |

Every line carries a **request id** and the **signed-in user**, so all lines of one request can be found together:

```
2026-12-27 10:15:02.118 DEBUG [http-nio-8080-exec-3] [req:4f2a9c1e] [user:admin] c.m.l.AuthenticationEventLogger - Authentication succeeded for user 'admin'
2026-12-27 10:15:02.131 INFO  [http-nio-8080-exec-3] [req:4f2a9c1e] [user:admin] c.m.service.DirectorService - Director created: id=7, name='Christopher Nolan'
2026-12-27 10:15:02.135 INFO  [http-nio-8080-exec-3] [req:4f2a9c1e] [user:admin] c.m.logging.RequestLoggingFilter - POST /api/directors -> 201 (17 ms)
2026-12-27 10:15:09.402 WARN  [http-nio-8080-exec-5] [req:91bd03aa] [user:anonymous] c.m.l.AuthenticationEventLogger - Authentication failed for user 'admin': BadCredentialsException
2026-12-27 10:15:09.404 WARN  [http-nio-8080-exec-5] [req:91bd03aa] [user:anonymous] c.m.e.GlobalExceptionHandler - POST /api/genres -> 401: Authentication required (BadCredentialsException)
2026-12-27 10:15:20.877 WARN  [http-nio-8080-exec-7] [req:c03e5f12] [user:anonymous] c.m.e.GlobalExceptionHandler - GET /api/movies/99 -> 404: Movie not found with id 99
```

What is logged:

| Flow       | Entries                                                                                              |
|------------|------------------------------------------------------------------------------------------------------|
| Requests   | `RequestLoggingFilter`: one line per request with method, path, status and duration. API requests are INFO (4xx WARN, 5xx ERROR); Swagger and static files are DEBUG. The id is returned in the `X-Request-Id` response header. |
| CRUD       | Services: created / updated / deleted directors, movies and genres, genre assignment, poster upload (INFO); list and search calls (DEBUG) |
| Security   | `AuthenticationEventLogger`: failed logins (WARN, username and reason), successful logins (DEBUG); registrations, logout, and 401/403 responses |
| Exceptions | `GlobalExceptionHandler`: client errors as one WARN line; unexpected errors as ERROR with the stack trace, which also puts them in the error file |

**Safe entries:**
- Passwords, password hashes and the `Authorization` header are never logged.
- Request bodies and submitted field values are not logged; validation errors log only the field names.
- Request logs contain the path only, never the query string.
- SQL is logged without bound values.
- Line breaks in messages are replaced (`%replace(%msg){'[\r\n]+', ' '}`), so user input can't forge log lines.
- A client-supplied `X-Request-Id` is reused only if it is short and alphanumeric.
- Log text is always English, whatever language the client asked for, so logs stay searchable.

Tests use `src/test/resources/logback-test.xml` (console only), so running the tests doesn't create log files.

## Localization (i18n)

The API answers in **Georgian (ka)** by default and in **English (en)** on request.

| Piece             | Where                                                                                     |
|-------------------|-------------------------------------------------------------------------------------------|
| `MessageSource`   | `config/I18nConfig`: `ResourceBundleMessageSource` reading `messages*.properties` (UTF-8), without falling back to the server's own language |
| Message files     | `messages.properties` = Georgian (primary language **and fallback** for any missing key), `messages_en.properties` = English |
| Locale resolution | `i18n/ApiLocaleResolver`: 1) `?lang=en`, 2) `Accept-Language` header (`en-US,en;q=0.9` works), 3) default `ka`. Unsupported languages (e.g. `fr`) get Georgian |
| Settings          | `app.i18n.default-locale=ka`, `app.i18n.supported-locales=ka,en` in `application.properties` |
| Validation        | DTO annotations use keys (`@NotBlank(message = "{validation.director.name.required}")`); the `LocalValidatorFactoryBean` reads them from the same `MessageSource` |
| Error responses   | Own exceptions carry a message key + arguments (`LocalizedException`); `GlobalExceptionHandler` translates `title` and `detail`. Spring MVC errors (405, 415, missing parameter, ...) are translated with the `problemDetail.<exception class>` codes. 401/403 are translated too |
| Status messages   | `GET /api/status`, the registration response (`message`) and `POST /logout` return localized messages |
| Swagger UI        | Every operation has an `Accept-Language` dropdown (`ka` / `en`)                          |

```bash
curl localhost:8080/api/movies/99
# {"title":"ვერ მოიძებნა","status":404,"detail":"ფილმი id-ით 99 ვერ მოიძებნა", ...}

curl -H "Accept-Language: en" localhost:8080/api/movies/99      # or: localhost:8080/api/movies/99?lang=en
# {"title":"Not Found","status":404,"detail":"Movie not found with id 99", ...}

curl -u admin:admin123 -X POST localhost:8080/api/directors -H "Content-Type: application/json" -d '{}'
# {"title":"არასწორი მოთხოვნა","detail":"მონაცემების ვალიდაცია ვერ მოხერხდა","errors":{"name":"რეჟისორის სახელი სავალდებულოა"}, ...}

curl localhost:8080/api/status
# {"status":"UP","message":"Movie Collection Manager სერვისი მუშაობს","language":"ka","languageName":"ქართული","supportedLanguages":["ka","en"], ...}
```

To add another language (e.g. German), create `messages_de.properties` with the same keys and add `de` to
`app.i18n.supported-locales`. Any key you leave out falls back to Georgian. `MessageBundlesTest` checks that the
Georgian and English files have the same keys.

## Error responses

`exception/GlobalExceptionHandler` (`@RestControllerAdvice`) turns every exception into an RFC 9457
`application/problem+json` response in the client's language (example with `Accept-Language: en`):

```json
{
  "type": "about:blank",
  "title": "Not Found",
  "status": 404,
  "detail": "Movie not found with id 99",
  "instance": "/api/movies/99",
  "timestamp": "2026-12-21T17:30:00.123Z"
}
```

Validation errors also list every invalid field:

```json
{ "title": "Bad Request", "status": 400, "detail": "Validation failed",
  "errors": { "rating": "Rating must be between 1 and 10" }, "instance": "/api/movies/1", "timestamp": "..." }
```

| Status | When                                                                                         |
|--------|----------------------------------------------------------------------------------------------|
| 400    | `@Valid` failed, invalid JSON body, wrong parameter type (`/api/movies/abc`, `?watchStatus=WRONG`), missing parameter, unknown sort field, upload that isn't an image |
| 401    | no credentials or wrong username/password                                                    |
| 403    | signed in but not allowed                                                                    |
| 404    | director/movie/genre/user id doesn't exist, or unknown URL                                   |
| 405    | HTTP method not supported for the URL                                                        |
| 409    | username already taken, or another database constraint was violated                         |
| 413    | uploaded file is larger than 10 MB                                                           |
| 415    | request body isn't JSON (only JSON is accepted, except for the multipart poster upload)       |
| 500    | unexpected error (details are logged on the server, not sent to the client)                  |

## Project structure

```
com.moviecollection
├── config        SecurityConfig, OpenApiConfig, I18nConfig, FileStorageConfig, DefaultUsersInitializer
├── security      DatabaseUserDetailsService (UserDetailsService backed by the app_users table)
├── logging       RequestLoggingFilter, MdcUserFilter, AuthenticationEventLogger
├── i18n          ApiLocaleResolver (?lang= / Accept-Language / default Georgian)
├── controller    Director/Movie/Genre/Auth/StatusController (@RestController, JSON only)
├── service       Director/Movie/Genre/User/FileStorageService (@Service, @Transactional)
├── repository    Director/Movie/Genre/AppUserRepository (@Repository, extend JpaRepository)
├── entity        Director, Movie, Genre, WatchStatus, AppUser, Role (@Entity)
├── dto           request/response records with validation annotations
└── exception     LocalizedException and subclasses + GlobalExceptionHandler (@RestControllerAdvice)

src/main/resources
├── application.properties, application-dev.properties, application-prod.properties
├── logback-spring.xml                                     logging appenders, patterns, rolling, profiles
└── messages.properties (ka), messages_en.properties (en)  translations
```

## Data model

| Entity   | Fields                                                                                  |
|----------|-----------------------------------------------------------------------------------------|
| Director | id, name, country, createdAt                                                            |
| Movie    | id, title, description, releaseYear, rating (1–10, optional), watchStatus, posterPath, director |
| Genre    | id, name                                                                                |
| AppUser  | id, username (unique), password (BCrypt hash), role (`USER` / `ADMIN`), createdAt       |

- `Director` **@OneToMany** `Movie`: deleting a director deletes their movies.
- `Movie` **@ManyToOne** `Director`.
- `Movie` **@ManyToMany** `Genre` (join table `movie_genres`): deleting a genre removes it from its movies first.
- `watchStatus` is one of `WANT_TO_WATCH`, `WATCHING`, `WATCHED`.

## API

🔒 = requires authentication (HTTP Basic). All request and response bodies are JSON, except the poster upload,
which sends `multipart/form-data`.

### Authentication

| Method | URL                  | Description                                          |
|--------|----------------------|------------------------------------------------------|
| POST   | `/api/auth/register` | Create an account (`{ "username", "password" }`), role USER; returns `{ "message", "user" }` |
| GET    | `/api/profile` 🔒    | The signed-in user's profile                         |
| POST   | `/logout`            | Returns a localized `{ "message" }`                  |
| GET    | `/api/status`        | Service status with a localized message              |

### Directors

| Method | URL                                     | Description                                    |
|--------|-----------------------------------------|------------------------------------------------|
| POST   | `/api/directors` 🔒                     | Create a director                              |
| GET    | `/api/directors?page=0&size=10&sort=name,asc` | List directors (paged, newest first by default) |
| GET    | `/api/directors/{id}`                   | Get one director                               |
| PUT    | `/api/directors/{id}` 🔒                | Update a director                              |
| DELETE | `/api/directors/{id}` 🔒                | Delete a director and their movies             |
| POST   | `/api/directors/{directorId}/movies` 🔒 | Add a movie for a director                     |
| GET    | `/api/directors/{directorId}/movies?watchStatus=WATCHED` | Movies of a director (watch status is optional) |

### Movies

| Method | URL                                                   | Description                                      |
|--------|-------------------------------------------------------|--------------------------------------------------|
| GET    | `/api/movies?page=0&size=10&sort=releaseYear,desc`    | List movies (paged and sorted, by title by default) |
| GET    | `/api/movies/{id}`                                    | Get one movie                                    |
| PUT    | `/api/movies/{id}` 🔒                                 | Update a movie                                   |
| DELETE | `/api/movies/{id}` 🔒                                 | Delete a movie                                   |
| GET    | `/api/movies/search?title=matrix&watchStatus=WATCHED` | Search by title, optionally by watch status (paged) |
| GET    | `/api/movies/top-rated?minRating=8`                   | Movies rated at least `minRating` (default 8), best first |
| GET    | `/api/movies/by-genre?name=drama`                     | Movies that have the given genre                 |
| PUT    | `/api/movies/{id}/genres` 🔒                          | Assign genres, body `{ "genreIds": [1, 2] }`     |
| POST   | `/api/movies/{id}/poster` 🔒                          | Upload a poster image (`multipart/form-data`, field `file`, images only) |

### Genres

| Method | URL                   | Description                                   |
|--------|-----------------------|-----------------------------------------------|
| POST   | `/api/genres` 🔒      | Create a genre                                |
| GET    | `/api/genres`         | List all genres (by name)                     |
| GET    | `/api/genres/{id}`    | Get one genre                                 |
| PUT    | `/api/genres/{id}` 🔒 | Rename a genre                                |
| DELETE | `/api/genres/{id}` 🔒 | Delete a genre (also removes it from movies)  |

### Example requests

```bash
# Create a director
curl -u admin:admin123 -X POST localhost:8080/api/directors -H "Content-Type: application/json" \
     -d '{"name": "Christopher Nolan", "country": "UK"}'

# Add a movie for director 1
curl -u admin:admin123 -X POST localhost:8080/api/directors/1/movies -H "Content-Type: application/json" \
     -d '{"title": "Inception", "releaseYear": 2010, "rating": 9, "watchStatus": "WATCHED"}'

# Create a genre and assign it to movie 1
curl -u admin:admin123 -X POST localhost:8080/api/genres -H "Content-Type: application/json" -d '{"name": "Sci-Fi"}'
curl -u admin:admin123 -X PUT localhost:8080/api/movies/1/genres -H "Content-Type: application/json" -d '{"genreIds": [1]}'

# Upload a poster for movie 1
curl -u admin:admin123 -X POST localhost:8080/api/movies/1/poster -F "file=@/path/to/poster.png"
```

## Tests

```bash
./mvnw test
```

- **Controller tests** (`@WebMvcTest` + `@Import(SecurityConfig.class)`): endpoints, validation and error JSON, run
  as a mock user (`@WithMockUser`). Also checks that writes return 401 for anonymous users (`@WithAnonymousUser`).
- **`SecurityIntegrationTest`** (`@SpringBootTest`): starts the whole app and uses real HTTP Basic headers against
  the users in the database. It covers public reads, 401 without credentials or with a wrong password, register
  and profile, 409 for a duplicate username, and the Swagger docs.
- **`LocalizationIntegrationTest`**: Georgian by default, English via `Accept-Language` and `?lang=`, `fr` falling
  back to Georgian. Covers error, validation, 401, status, registration and logout messages.
- **`MessageBundlesTest`**: both message files have the same keys, placeholders are filled in, and unsupported
  languages fall back to the Georgian file.
- **`LoggingIntegrationTest`**: CRUD lines carry the request id and user, failed logins are logged without the
  password, 404s are logged as WARN, and a safe `X-Request-Id` from the client is reused.
- **Service and repository tests:** business logic, BCrypt hashing, `DatabaseUserDetailsService`, queries.

The controller tests set `app.i18n.default-locale=en` so their assertions can stay in English. The integration
tests use the real default, Georgian.

### Postman

`postman/Movie-Collection-Manager.postman_collection.json` has 59 requests, each with tests. The collection uses
HTTP Basic with the `username` / `password` collection variables (`admin` / `admin123`). Every request inherits
those credentials, except the requests in **0. Security & Swagger**, which deliberately send no credentials or a
wrong password. A collection-level script sends `Accept-Language: {{language}}` (`en`) unless a request sets its
own, so the English checks pass; folder **0b. Localization (i18n)** checks Georgian, English, `?lang=` and the
fallback for unsupported languages. Run the whole collection in order: it checks security, creates data, tests every feature, then
deletes what it created.

- **Postman app:** Import the file → open the collection → **Run**. If an upload request shows its file as
  missing, select `postman/sample-poster.png` (or `postman/sample-not-image.txt`) in its Body tab.
- **Postman CLI** (from the project folder): `postman collection run postman/Movie-Collection-Manager.postman_collection.json`

## Logging & localization requirements → implementation

| Requirement                                         | Where                                                               |
|-----------------------------------------------------|---------------------------------------------------------------------|
| Spring Boot's built-in logging                      | SLF4J + Logback (Spring Boot default), `logback-spring.xml`         |
| Console + file appenders (level, pattern, path, name) | `CONSOLE`, `FILE`; `logging.file.path` → `logs/movie-collection-manager.log` |
| Rolling policy                                      | `SizeAndTimeBasedRollingPolicy`: daily + 10 MB, 30 days, 1 GB cap, gzip |
| Separate error logging                              | `ERROR_FILE` → `logs/movie-collection-manager-error.log` (`ThresholdFilter` ERROR) |
| Profiles (dev/prod)                                 | `<springProfile>` blocks + `application-dev/prod.properties`, `spring.profiles.default=dev` |
| Meaningful entries: CRUD                            | `DirectorService`, `MovieService`, `GenreService`, `UserService`, `FileStorageService` |
| Meaningful entries: Security                        | `AuthenticationEventLogger`, `MdcUserFilter`, logout handler, 401/403 in `GlobalExceptionHandler` |
| Meaningful entries: Exceptions                      | `GlobalExceptionHandler` (WARN for 4xx, ERROR + stack trace for 5xx), `RequestLoggingFilter` |
| No passwords or tokens                              | Only usernames/ids logged, no bodies, query strings or bound SQL values; tested in `LoggingIntegrationTest` |
| `MessageSource`                                     | `I18nConfig.messageSource()`                                        |
| Locale resolution                                   | `I18nConfig.localeResolver()` → `ApiLocaleResolver`                 |
| Georgian primary + another language                 | `messages.properties` (ka, default), `messages_en.properties` (en)  |
| Fallback                                            | Missing key → Georgian base file; unsupported language → Georgian; system locale ignored |
| Localized validation messages                       | `{validation.*}` keys in the DTOs + `LocalValidatorFactoryBean`     |
| Localized error responses                           | `LocalizedException` keys + `GlobalExceptionHandler`, `problemDetail.*` codes |
| Localized status messages                           | `GET /api/status`, registration `message`, logout `message`         |

## Final project requirements → implementation

| Requirement                                   | Where                                                                    |
|-----------------------------------------------|--------------------------------------------------------------------------|
| `@RestController`, JSON only                  | `Director/Movie/Genre/AuthController`; `produces`/`consumes = application/json` |
| CRUD (GET, POST, PUT, DELETE)                 | Directors, Movies and Genres all have create, read, update and delete     |
| `SecurityConfig` overriding defaults          | `config/SecurityConfig` (`@Configuration`, `@EnableWebSecurity`, `SecurityFilterChain` bean) |
| Protected endpoints / public endpoints        | `authorizeHttpRequests`: public GETs, Swagger and register; `/api/profile` and POST/PUT/DELETE authenticated |
| REST-friendly authentication                  | `httpBasic(...)`, `formLogin` disabled, `SessionCreationPolicy.STATELESS` |
| Logout                                        | `logout(...)` with `HttpStatusReturningLogoutSuccessHandler` (`POST /logout` → 200) |
| CSRF disabled                                 | `csrf(csrf -> csrf.disable())`                                           |
| `UserDetailsService` backed by the database   | `security/DatabaseUserDetailsService` + `AppUser` / `AppUserRepository`  |
| `BCryptPasswordEncoder`                       | `SecurityConfig.passwordEncoder()`; used by `UserService` and Spring Security |
| `@RestControllerAdvice` with structured JSON  | `exception/GlobalExceptionHandler`: 400/401/403/404/405/409/413/415/500 as problem-detail JSON |
| Swagger / OpenAPI                             | `springdoc-openapi-starter-webmvc-ui`; `config/OpenApiConfig` (`@OpenAPIDefinition`, `@SecurityScheme`) |
| Secured endpoints testable in Swagger UI      | `basicAuth` scheme → **Authorize** button; `@SecurityRequirement` on secured operations |
| `@Operation` annotations                      | Every controller method                                                  |

### Midterm requirements (still in place)

| Requirement                         | Where                                                                 |
|-------------------------------------|-----------------------------------------------------------------------|
| Layered packages + stereotypes      | `controller`, `service`, `repository`, `entity`, `config` packages    |
| Constructor injection only          | Every controller/service receives dependencies through its constructor |
| 3+ entities, 2 relationship types   | `Director`, `Movie`, `Genre`: `@OneToMany`/`@ManyToOne` and `@ManyToMany` |
| 2+ method-name queries              | `MovieRepository`: `findByTitleContainingIgnoreCase`, `findByTitleContainingIgnoreCaseAndWatchStatus`, `findByDirectorId`, `findByDirectorIdAndWatchStatus`, `findByGenresId`; `AppUserRepository.findByUsername` |
| 2+ `@Query` queries                 | `MovieRepository`: `findTopRated`, `findByGenreName`                  |
| `@Transactional`                    | All service methods that change data (read methods use `readOnly = true`) |
| HTTP method annotations             | `@GetMapping`, `@PostMapping`, `@PutMapping`, `@DeleteMapping` in controllers |
| `@PathVariable` / `@RequestParam` / `@RequestBody` | e.g. `MovieController.uploadPoster`, `searchMovies`, `updateMovie` |
| Validation + `@Valid`               | `dto` records (`@NotBlank`, `@NotNull`, `@Size`, `@Min`, `@Max`, `@NotEmpty`, `@Pattern`) |
| File upload (`MultipartFile`)       | `MovieController.uploadPoster` → `FileStorageService`; path saved in `Movie.posterPath`; `upload.html` form uses `enctype="multipart/form-data"` |
| Pagination & sorting                | `Pageable` + `@PageableDefault` on list/search endpoints, `Sort` in `GenreService` and `findTopRated` |
