# RigLab ⚙️

PC Configuration Web Platform - Уеб платформа за конфигуриране на персонални компютри с автоматична проверка за съвместимост.

## 📋 Описание

RigLab е уеб приложение, което позволява на потребителите да:
- Разглеждат каталог от PC хардуерни компоненти (CPU, GPU, RAM, Motherboard, PSU, Case, Storage, Cooler)
- Получават **до три готови конфигурации** според бюджет, употреба и любими игри, с очаквани FPS и причина за всеки избор
- Конфигурират PC с интерактивен конфигуратор и **жива проверка за съвместимост** (CPU/MB сокет, RAM тип и капацитет, M.2 слотове, PSU мощност, габарити на корпуса, **TDP на охладителя спрямо CPU**)
- Регистрират потребителски акаунт и **запазват билдове към своя профил**
- Сравняват компоненти от една категория един до друг
- Ползват сайта на български или английски, на компютър или телефон
- Управляват каталога чрез защитен администраторски панел (само администратори)

## 🛠 Технологии

| Категория | Технология |
|---|---|
| Backend | Java 23, Spring Boot 4.0.2 |
| ORM | Spring Data JPA, Hibernate 7.2 |
| Database | MySQL 8.x |
| Security | Spring Security - session-cookie (JSESSIONID), DAO authentication, BCrypt, CSRF защита, ограничение на заявките, Google reCAPTCHA v3 + v2 |
| API Docs | SpringDoc OpenAPI / Swagger UI |
| Frontend | React 19, TypeScript, React Router, Vite, Golos Text, Lucide icons |
| Build Tool | Maven, npm |

## 🚀 Стартиране

### Предварителни изисквания
- Java 23+
- MySQL 8.x (работещ на `localhost:3306`)
- Maven
- Node.js 24+

### Стъпки

1. Клонирайте хранилището:
   ```bash
   git clone https://github.com/Kaloyanov5/riglab.git
   cd riglab
   ```

2. Конфигурирайте базата данни в `backend/src/main/resources/application.yaml` или чрез environment variables:
   ```
   DB_USERNAME=root
   DB_PASSWORD=your_password
   ADMIN_USERNAME=admin
   ADMIN_PASSWORD=change_me
   CAPTCHA_ENABLED=false
   ```
   При първоначално стартиране се създава администраторски акаунт от тези променливи и автоматично се зарежда seed-ът от компоненти (`backend/src/main/resources/seed/catalog.sql`).

   Входът и регистрацията са защитени с Google reCAPTCHA. С `CAPTCHA_ENABLED=true` (по подразбиране) са нужни две двойки ключове, описани в `.env.example`; без тях приложението не стартира.

3. Изградете потребителския интерфейс и стартирайте приложението:
   ```bash
   cd frontend && npm ci && npm run build
   cd ../backend && ./mvnw spring-boot:run
   ```

   При работа по интерфейса: `npm run dev` в `frontend/` го отваря на http://localhost:5173 и препраща заявките към приложението на порт 8080.

4. Отворете в браузъра:
   - Приложение: http://localhost:8080
   - Препоръки по бюджет: формата на началната страница, резултатите са на http://localhost:8080/results
   - Конфигуратор: http://localhost:8080/configurator
   - Каталог: http://localhost:8080/catalog
   - Сравнение: http://localhost:8080/compare
   - Вход / Регистрация: http://localhost:8080/login
   - Запазени билдове: http://localhost:8080/builds
   - Swagger UI: http://localhost:8080/swagger-ui.html
   - Admin панел: http://localhost:8080/admin

## 🐳 Стартиране с Docker

Целият стек (приложение + база данни) се вдига с една команда чрез Docker Compose — **не** са нужни локално инсталирани Java, Maven или MySQL.

### Предварителни изисквания
- Docker Engine 20+
- Docker Compose v2

### Бърз старт

```bash
git clone https://github.com/Kaloyanov5/riglab.git
cd riglab
cp .env.example .env      # после попълнете паролите и ключовете
docker compose up -d --build
```

След като контейнерите се вдигнат, приложението е достъпно на http://localhost:8080 (Swagger UI: http://localhost:8080/swagger-ui.html). В `.env` задайте собствени пароли и попълнете ключовете за reCAPTCHA (или задайте `CAPTCHA_ENABLED=false`).

Спиране:
```bash
docker compose down        # спира контейнерите
docker compose down -v     # + изтрива тома с данните на базата
```

### Структура на Docker конфигурацията

| Файл | Роля |
|---|---|
| `Dockerfile` | Multi-stage build: Node изгражда интерфейса, Maven + JDK 23 компилира fat-jar заедно с него, който се копира в лек Temurin 23 JRE образ (стартиран като non-root потребител). |
| `compose.yml` | Дефинира и свързва двете услуги — `app` и `db` — заедно с обща мрежа и том за данните. |
| `.dockerignore` | Изключва `backend/target/`, `.git`, документи и др. от build контекста за по-малък и бърз build. |
| `.env.example` | Примерни environment променливи (копира се като `.env`). |

### Услуги (компоненти)

| Услуга | Образ | Порт | Роля |
|---|---|---|---|
| `app` | `kaloyanov5/riglab` (собствен) | `8080` | Spring Boot бекенд, който обслужва REST API-то **и** React интерфейса от един fat-jar. |
| `db` | `mysql:8.4` (официален) | `3306` | MySQL база данни за компоненти, потребители и билдове. Зарежда seed-а от `seed/catalog.sql`, когато каталогът е празен. |

### Комуникация между услугите

- Двете услуги са в обща Docker bridge мрежа, която Compose създава автоматично. В нея `app` достига базата **по име на услугата** — `db:3306` — без нужда от IP адреси.
- Връзката е конфигурирана чрез `SPRING_DATASOURCE_URL=jdbc:mysql://db:3306/riglab_db...`, която Spring Boot прихваща през relaxed binding и припокрива `application.yaml` **без промяна в кода**.
- `app` изчаква `db` чрез `depends_on: condition: service_healthy` в комбинация с MySQL `healthcheck`, така че бекендът стартира едва когато базата е готова да приема връзки.
- Данните на MySQL се пазят в именован том (`riglab-db-data`), който преживява рестарт на контейнерите.

### Docker Hub

Образът на бекенда е публично достъпен:

➡️ **https://hub.docker.com/r/kaloyanov5/riglab**

```bash
docker pull kaloyanov5/riglab:latest
```

#### Изграждане и качване на образа

```bash
docker login
docker compose build                 # изгражда kaloyanov5/riglab:latest
docker push kaloyanov5/riglab:latest
```

## 🔐 Автентикация и роли

- **USER** - може да създава, преглежда, променя, споделя и трие собствените си билдове.
- **ADMIN** - има пълен достъп до администраторския панел и CRUD операциите върху компоненти, и вижда всички запазени билдове през API-то.

Сесиите се поддържат чрез `JSESSIONID` cookie. Всяка заявка, която променя данни, трябва да върне стойността на cookie-то `XSRF-TOKEN` в хедър `X-XSRF-TOKEN`. Грешките съдържат код (например `BAD_CREDENTIALS`), който интерфейсът превежда. Endpoints:

| Метод | Път | Описание |
|---|---|---|
| `POST` | `/api/auth/register` | Регистрация на нов потребител |
| `POST` | `/api/auth/login` | Вход |
| `POST` | `/api/auth/logout` | Изход |
| `GET`  | `/api/auth/me` | Текущ потребител |

## 💡 Препоръки по бюджет

- `POST /api/recommendations` - бюджет, употреба (`GAMING`, `STREAMING`, `EDITING`, `OFFICE`), резолюция, до 5 игри и целеви FPS. Връща най-изгодната, балансираната и най-бързата конфигурация или минималната нужна сума.
- `GET /api/recommendations/examples` - готовите примери за началната страница.
- `GET /api/games` - игрите, за които има данни.

Всички правила и числа, по които се избират частите, са в `backend/src/main/java/github/kaloyanov5/riglab/recommendation/BuildRules.java`.

## 🧩 Конфигуратор и съвместимост

- `POST /api/builds` - запазва билд към профила (изисква вход; името на билд е уникално в рамките на потребителя).
- `GET /api/builds/me` - връща билдовете на текущия потребител.
- `GET /api/performance?cpuId=&gpuId=` - очаквани FPS в 21 игри за 1080p, 1440p и 4K. Числата и източниците им са в `backend/src/main/resources/performance/games.json`.
- `POST /api/builds/check-compatibility/batch` - батчова проверка: изпраща текущия билд и списък от кандидат-компоненти за конкретен слот, връща съвместимост и предупреждения наведнъж (използва се при избор на част в конфигуратора, за да се избегнат N HTTP заявки).

## 📁 Структура на проекта

```
backend/                 # Сървър (Java, Spring Boot, Maven)
├── pom.xml
└── src/
    ├── main/java/github/kaloyanov5/riglab/
    │   ├── config/          # SecurityConfig, OpenAPI, зареждане на каталога
    │   ├── controller/      # REST API и адресите на страниците
    │   ├── dto/             # Заявки и отговори, кодове на съобщенията
    │   ├── entity/          # User, Role, Build, Component + component_details/
    │   ├── exception/       # GlobalExceptionHandler
    │   ├── performance/     # Очаквани FPS
    │   ├── recommendation/  # Препоръки по бюджет
    │   ├── repository/      # JPA repositories
    │   ├── security/        # Ограничение на заявките, reCAPTCHA
    │   └── service/         # Потребители, билдове, компоненти, съвместимост
    ├── main/resources/
    │   ├── application.yaml     # DB и init настройки
    │   ├── performance/         # Данни за игрите
    │   ├── seed/catalog.sql     # Каталог с компоненти, зарежда се само при празна база
    │   └── static/images/       # Илюстрации и снимки на частите
    └── test/                # Автоматични тестове

frontend/                # Потребителски интерфейс (React, TypeScript, Vite)
└── src/
    ├── i18n/                # Текстове на български и английски
    └── pages/               # Страниците на сайта

Dockerfile, compose.yml  # Изграждат двете части в един образ и го пускат с базата
```

