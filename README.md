# igodating

Бэкенд сервиса знакомств. Пользователь заполняет анкету, система подбирает похожих людей по ответам, люди общаются в чатах.

Этот файл — быстрый вход в проект для разработчика или ИИ-модели: что где лежит, как запустить, какие правила неочевидны из кода.

**Стек:** Java 21, Spring Boot 4.1.0-RC1 (Spring Security 7, Hibernate 7, Jackson 3 — пакеты `tools.jackson`, а не `com.fasterxml`), PostgreSQL 18 с pgvector, Liquibase, Maven, Lombok, MapStruct. Фронтенда в репозитории нет.

## Из чего состоит

| Модуль | Что это | Порт | Схема БД |
|---|---|---|---|
| `igodating-user-service` | пользователи, роли, вход, выдача токенов | 9002 | `users` |
| `igodating-chat-service` | чаты: REST и WebSocket (STOMP) | 9003 | `chats` |
| `igodating-questionary-service` | типы анкет, анкеты, рекомендации | 9000 | `questionary` |
| `igodating-user-api` | DTO, маршруты и `UserServiceConnector` — клиент к user-service | — | — |
| `igodating-commons` | общее: security, обёртка ответов, ошибки, базовый HTTP-клиент | — | — |

`igodating-chat-service` состоит из четырёх модулей: `chat-api` (DTO, маршруты, `ChatServiceConnector`), `chat-db-api` (интерфейс репозитория), `chat-postgres` (его реализация и миграции), `chat-service` (приложение).

Как сервисы связаны:

- База одна, у каждого сервиса своя схема. В чужую схему сервисы не ходят.
- chat-service берёт имена и статус пользователей из user-service через `UserServiceConnector`.
- questionary-service знает только `id` пользователя из токена и к другим сервисам не обращается.

## Запуск

Нужны JDK 21, Maven (wrapper'а в репозитории нет) и Docker. Все команды — из корня репозитория.

1. Собрать и положить jar-файлы рядом с `docker-compose.yml`, он берёт их оттуда:

   ```sh
   mvn clean package
   cp igodating-user-service/target/igodating-user-service-1.0-SNAPSHOT.jar .
   cp igodating-chat-service/chat-service/target/chat-service.jar .
   cp igodating-questionary-service/target/igodating-questionary-service-1.0-SNAPSHOT.jar .
   docker compose up -d
   ```

   Схемы и таблицы создаются сами при старте. questionary-service при первом запуске скачивает языковую модель, поэтому ему нужен интернет.

2. Создать первого администратора. Открытой регистрации нет: `POST /api/users` доступен только вошедшему пользователю или другому сервису. Только для локальной разработки:

   ```sh
   docker exec postgres psql -U postgres -d igodating -c "with u as (insert into users.users (first_name, second_name, phone, email, password) values ('Dev', 'Admin', '+70000000000', 'admin@example.com', '{noop}admin') returning id) insert into users.users_roles (user_id, role_id) select u.id, r.id from u, users.roles r where r.name = 'ADMIN'"
   ```

3. Войти и получить токен (он в `value.token`):

   ```http
   POST http://localhost:9002/api/users/generateToken
   Content-Type: application/json

   {"login": "admin@example.com", "password": "admin"}
   ```

OpenAPI каждого сервиса — `/v3/api-docs`, Swagger UI — `/swagger-ui/index.html`.

**Без Docker.** В настройках user-service и chat-service прописаны имена хостов из compose, поэтому адреса надо передать явно:

```sh
java -jar igodating-user-service/target/igodating-user-service-1.0-SNAPSHOT.jar --spring.datasource.url=jdbc:postgresql://localhost:5432/igodating
java -jar igodating-chat-service/chat-service/target/chat-service.jar "--spring.datasource.url=jdbc:postgresql://localhost:5432/igodating?currentSchema=chats" --igodating.services.user-service-url=http://localhost:9002
```

questionary-service по умолчанию идёт в `localhost`, хост меняется переменной `DB_HOST`.

## Безопасность

Общий код — `igodating-commons`, пакет `com.igodating.commons.security`. Сервис подключает его через `@Import(JwtSecurityConfiguration.class)` и описывает доступ в своём `SecurityConfig`.

- **Токен пользователя:** заголовок `Authorization: Bearer …`. Его выдаёт user-service, проверяют все сервисы одним ключом `jwt.keys.secret-key`. Живёт 1 час. Внутри лежит карточка пользователя с ролями, поэтому новая роль или блокировка действует только после нового входа.
- **Токен сервиса:** заголовок `Backend-Authorization: Bearer …`, ключ `jwt.keys.back-2-back-key`, живёт 1 минуту. `WebClient` добавляет его сам и вкладывает пользователя, от имени которого идёт вызов.
- **Кто текущий пользователь:** в обоих случаях principal реализует `JwtUserWrapper`. `getJwtUser()` вернёт `null`, если сервис действует от своего имени.
- **Подмена `userId` в запросе:** DTO с аннотацией `@SecurityRequestModify` получают `id` из токена при валидации, значение от клиента затирается. Работает только с `@Validated` на параметре контроллера.

Права ролей заданы в миграции user-service. У `USER` и `ADMIN` одинаковые привилегии, но только `ADMIN` создаёт типы анкет и читает чужие чаты (писать в них он не может).

## user-service

| Запрос | Что делает |
|---|---|
| `POST /api/users/generateToken` | вход по email и паролю, без токена |
| `POST /api/users` | создать пользователя, он получает роль `USER` |
| `GET /api/users/{id}` | карточка пользователя |

Логин — это email, регистр не важен. Обновления токена (refresh) пока нет.

## chat-service

REST, нужен токен. Слэш в конце адреса не ставить:

| Запрос | Что делает |
|---|---|
| `POST /api/external/chats` | создать чат: `title`, `type` (`PRIVATE`, `GROUP`, `SUPPORT`), `opponentIdSet` |
| `GET /api/external/chats?paginationRequest.num=1&paginationRequest.size=10` | свои чаты, не больше 100 на странице |
| `GET /api/external/chats/{id}` | чат с последними и непрочитанными сообщениями |
| `GET /api/external/chats/{id}/messages` | сообщения постранично |
| `POST /api/external/chats/{id}/members` | добавить людей, тело — массив `id` |
| `DELETE /api/external/chats/{id}/leave` | выйти из чата |
| `GET /api/external/chats/summary` | счётчики непрочитанных |

`PRIVATE` — ровно два человека. Повторное создание вернёт уже существующий чат, добавить третьего нельзя.

### WebSocket

Адрес `ws://localhost:9003/ws`, протокол STOMP, **без SockJS**. Токен передаётся заголовком `Authorization` в кадре `CONNECT`, а не при открытии соединения. Отправлять сообщения можно только через WebSocket.

| Куда | Направление | Что |
|---|---|---|
| `/app/chats/{id}/message/create` | клиент → сервер | `{"guid": "…", "messageText": "…"}`; `guid` придумывает клиент, он вернётся в событии |
| `/app/chats/{id}/message/read` | клиент → сервер | массив `id` прочитанных сообщений |
| `/topic/chats/{id}/message/create/event` | подписка | новое сообщение |
| `/topic/chats/{id}/member/add/event` | подписка | имена добавленных |
| `/topic/chats/{id}/member/leave/event` | подписка | имя вышедшего |
| `/user/queue/errors` | подписка | почему не выполнилось последнее сообщение |
| `/user/queue/chats/{id}/message/create/check-restrictions/event` | подписка | сработал лимит сообщений |

Ошибки бывают двух видов:

- **Соединение закрывается.** Плохой токен, подписка на чужой чат или отправка прямо в `/topic`: приходит кадр `ERROR` с `message: UNAUTHORIZED` (войти заново) или `message: ACCESS_DENIED` (этому пользователю нельзя), затем закрытие с кодом 1002. Клиент должен переподключиться.
- **Соединение остаётся.** Ошибка обработки сообщения приходит в `/user/queue/errors`, превышение лимита — в свою очередь.

Лимит — 30 сообщений в минуту от человека в один чат, хранится в `chats.chat_restrictions` и читается при старте.

Порядок перехватчиков в `WebSocketConfiguration` важен: `RefusalInterceptor` стоит первым, иначе клиент не узнает об отказах остальных. `ChatTopicOutboundInterceptor` проверяет доступ при каждой доставке, поэтому вышедший из чата перестаёт получать сообщения даже по старой подписке.

## questionary-service

Всё под `/api/v1`.

| Запрос | Что делает |
|---|---|
| `POST /questionary-type` | создать тип анкеты (`ADMIN`) |
| `GET /questionary-type`, `GET /questionary-type/{id}` | список типов, тип с вопросами |
| `GET /similarity-factor` | справочник 16 факторов схожести |
| `POST /questionary` | создать черновик |
| `POST /questionary/answers` | записать ответы в черновик |
| `POST /questionary/publication/{id}` | опубликовать: нужны ответы на все вопросы, менять их потом нельзя |
| `GET /questionary/{id}` | анкета; черновик видит только автор |
| `POST /questionary/recommendations` | подбор по своей анкете |

**Термины.** Тип анкеты — шаблон: блоки, вопросы, варианты ответов, фильтры. Анкета — ответы одного человека на вопросы типа. Виды вопросов: `FREE_FORM`, `CHOICE`, `MULTIPLE_CHOICE`, `NUMBER`.

**Как считается похожесть:**

1. После публикации фоновая задача (раз в 10 секунд) считает анкете два вектора. До этого анкета в рекомендации не попадает.
   - `semantic_vector` (384) — смысл свободных ответов, модель `all-MiniLM-L6-v2` через DJL. Участвуют только вопросы с `forSemanticSimilarity`.
   - `raw_factor_vector` (16) — сумма `influence` выбранных вариантов с учётом веса вопроса. Позиция в `influence` — номер фактора из справочника.
2. `factor_vector` — тот же вектор после отбеливания (whitening): оно убирает связь между факторами. Сравнивается именно он. Матрица строится по последним 50 000 анкет и обновляется примерно раз в 2,8 часа, при этом `factor_vector` пересчитывается **у всех**: сравнивать можно только векторы, полученные одной матрицей. Пока анкет с векторами меньше 50 000, `factor_vector` равен исходному.
3. `score` = (доля смысла × близость `semantic_vector` + доля факторов × близость `factor_vector`)³ × 100. Доля факторов — `factorLambdaPart` типа, остальное — смысл. Если у анкеты заполнен только один вектор, он решает всё.

**Фильтры.** Публичный клиент передаёт сам (`filterId` и значения). Скрытый (`isPublic: false`) применяется всегда со значениями из типа.

Главные классы: `RecommendationServiceImpl`, `VectorInitializationServiceImpl`, `WhiteningMatrixServiceImpl`.

## Ответы и ошибки

Форматы у сервисов разные, это частая ловушка:

- **user-service и chat-service** отвечают обёрткой `ResponseWrapper`: `{"success": …, "value": …, "errorCode": …, "message": …}`. Бизнес-ошибка приходит **с HTTP 200** и `success: false`, коды — в `ApiErrorCode`. Проверять надо `success`, а не статус. Нет токена — 401, нет доступа — 403.
- **questionary-service** отвечает без обёртки и обычными статусами: 400 — ошибка проверки, 404 — не найдено, тело `{"errorMessage": …, "dateTime": …}`.

## База данных

- Структура меняется только через Liquibase, файлы — в `src/main/resources/liquibase/changelog` каждого сервиса (у чата — в `chat-postgres`). Применённый changeSet не править, добавлять новый и подключать его в `db.changelog-master.xml`.
- chat-service работает без JPA: `JdbcTemplate` и шаблоны запросов `chat-postgres/src/main/resources/sql/*.ql.ftl`. Два других сервиса — на JPA.
- Непрочитанные сообщения создаёт триггер базы `add_unread_messages_trigger`, в Java этого кода нет.

## Проверка изменений

Тест в проекте один — `SwaggerGenerateApiTest`. Он при сборке перезаписывает `chat-service/docs/swagger/chat-service-swagger.json`; если API чата изменился, файл надо закоммитить. Поведение он не проверяет, поэтому после правок запускайте сервисы и проверяйте их вживую.

## Решения, которые выглядят как ошибки

Приняты владельцем проекта, без его просьбы не менять:

- У роли `USER` есть `READ_USERS` и `WRITE_USERS`.
- В чатах нет картинок и других вложений.
- Ключи токенов лежат в `application.yaml`. Это временно, для разработки; перед продакшеном их надо заменить и вынести.

## Что не доделано

- Рекомендации не ограничены типом: в выдачу попадают анкеты других типов.
- Создание типа анкеты с занятым именем отвечает 500, а не 400.
- Скрытые фильтры видны клиенту в `GET /questionary-type/{id}`.
- Длина не проверяется заранее: ключ варианта — до 2 символов, названия типа, блока, вопроса и анкеты — до 50, `influence` — до 16 чисел.
- `all-MiniLM-L6-v2` обучена в основном на английских текстах, качество на русских ответах не измерялось.
- chat-service рассчитан на один экземпляр: рассылка и кэш участников живут в памяти процесса. Для нескольких нужен внешний брокер.
- Не используются: Keycloak (`KeycloakLogoutHandler`, `docker/local/keycloack`), ShedLock, `client-private-key` и `client-public-key` в настройках user-service.
