# 🎲 Gacha Simulator - Scala + Docker Project

[![Live Demo](https://img.shields.io/badge/demo-online-green.svg)](https://fammelloot.me)

**Gacha Simulator** - это полнофункциональный симулятор gacha-механики (лутбокс-системы) с REST API и веб-интерфейсом, реализованный на Scala и упакованный в Docker контейнеры.

## 🔔 Changelog (последние изменения — 25.11.2025)
- UI: полная переработка фронтенда — тема "Deep Space", glassmorphism, анимации и улучшенная отзывчивость.
- Favicon: добавлен кастомный значок `frontend/camel.png`.
- Производительность: регистрация — асинхронная отправка писем (Azure) в `blocking {}`; сократилось время отклика при реге с ~5s до <1s.
- Gacha: пакетная обработка (`processGachaPull`) — 10-pull выполняется одним транзакционным батчем вместо множества запросов.
- Snake: полная переработка `frontend/snake.js` — `requestAnimationFrame`, 60 FPS, интерполяция, буфер ввода и улучшенные визуальные модели.
- Leaderboard: исправлена логика — в топ попадает лучшая попытка каждого пользователя (выполнена агрегация/фильтрация).
- Деплой: изменения задеплоены в Azure и результаты запушены в репозиторий.

## 🌐 Живое демо

Проект развернут и доступен по адресу: **[https://fammelloot.me](https://fammelloot.me)**

## 📋 Описание проекта

Проект представляет собой full-stack приложение для симуляции gacha (лутбокс) механики, похожей на ту, что используется в популярных играх (Genshin Impact, Honkai Star Rail и др.). Система включает:

- **Веб-интерфейс** для взаимодействия с системой
- **Вероятностную систему выпадения предметов** с 4 уровнями редкости
- **Pity систему** (гарантированный SSR через определенное количество попыток)
- **Soft pity** (увеличение шанса перед гарантированным drop)
- **Коллекционирование** предметов
- **Статистику** pulls для пользователей
- **REST API** для взаимодействия

## 🎯 Цели и обучение

Проект создан для изучения:

### Scala (Главы 1-18):
- ✅ Case classes и pattern matching
- ✅ Collections и функциональное программирование
- ✅ Futures и асинхронность
- ✅ Enumeration и ADT
- ✅ Работа с JSON (Circe)
- ✅ HTTP сервер (Akka HTTP)
- ✅ Организация кода (пакеты, объекты, классы)

### Docker (Главы 1-14):
- ✅ Dockerfile и multi-stage builds
- ✅ Docker Compose для оркестрации
- ✅ Контейнерные сети (networks)
- ✅ Volumes для персистентности данных
- ✅ Health checks
- ✅ Работа с PostgreSQL и Redis в контейнерах
- ✅ Environment variables

## 🏗️ Архитектура

```
┌─────────────────┐
│  Web Browser    │
│ (HTML/JS/CSS)   │
└────────┬────────┘
         │
         ▼
┌─────────────────────────┐
│   Scala Application     │
│  (Akka HTTP + Services) │
│   Port: 8080            │
│  (Serves API + Static)  │
└───┬─────────────────┬───┘
    │                 │
    ▼                 ▼
┌──────────┐    ┌──────────┐
│PostgreSQL│    │  Redis   │
│ Port:5432│    │Port: 6379│
└──────────┘    └──────────┘
```

### Компоненты:

1. **Scala Application**: REST API сервер + Static File Server (Frontend)
2. **PostgreSQL**: База данных (пользователи, предметы, история)
3. **Redis**: Кеширование (future use)

## 📂 Структура проекта

```
gacha-simulator/
├── src/
│   ├── main/
│   │   ├── scala/com/gacha/
│   │   │   ├── models/         # Модели данных
│   │   │   │   ├── Models.scala
│   │   │   │   └── DTOs.scala
│   │   │   ├── services/       # Бизнес-логика
│   │   │   │   ├── GachaService.scala
│   │   │   │   └── UserService.scala
│   │   │   ├── routes/         # HTTP маршруты
│   │   │   │   └── GachaRoutes.scala
│   │   │   └── Main.scala      # Точка входа
│   │   └── resources/
│   │       └── application.conf
│   └── test/scala/
├── docker/
│   └── init-db.sql            # SQL инициализация
├── project/
│   ├── build.properties
│   └── plugins.sbt
├── build.sbt                  # SBT конфигурация
├── Dockerfile                 # Docker образ для Scala app
├── docker-compose.yml         # Оркестрация сервисов
└── README.md
```

## 🚀 Быстрый старт

### Требования

- Docker & Docker Compose
- (Опционально) SBT и JDK 17 для локальной разработки

### Запуск проекта

1. **Клонируйте или перейдите в папку проекта**

2. **Запустите все сервисы через Docker Compose:**

```bash
docker-compose up --build
```

3. **Откройте приложение в браузере:**

Перейдите по адресу: [http://localhost:8080](http://localhost:8080)

4. **Проверьте работу API (опционально):**

```bash
curl http://localhost:8080/health
```

Ожидаемый результат: `OK`

## 🎮 API Endpoints

### 1. Создать пользователя

```bash
POST http://localhost:8080/api/users/create
Content-Type: application/json

{
  "username": "player1",
  "email": "player1@example.com"
}
```

**Ответ:**
```json
{
  "id": 1,
  "username": "player1",
  "email": "player1@example.com",
  "currency": 1600
}
```

### 2. Получить пользователя

```bash
GET http://localhost:8080/api/users/1
```

### 3. Выполнить Pull (вытянуть предметы)

```bash
POST http://localhost:8080/api/gacha/pull
Content-Type: application/json

{
  "userId": 1,
  "count": 10,
  "bannerType": "standard"
}
```

**Ответ:**
```json
{
  "results": [
    {
      "item": {
        "id": 12,
        "name": "Wooden Sword",
        "rarity": "COMMON",
        ...
      },
      "isNew": true,
      "pityCounter": 1,
      "wasPityTrigger": false
    },
    ...
  ],
  "remainingCurrency": 0,
  "currentPityCounter": 10
}
```

### 4. Получить коллекцию пользователя

```bash
GET http://localhost:8080/api/collection/1
```

### 5. Получить статистику

```bash
GET http://localhost:8080/api/stats/1
```

### 6. Симуляция pulls (для тестирования вероятностей)

```bash
GET http://localhost:8080/api/gacha/simulate/1000
```

### 7. Получить все доступные предметы

```bash
GET http://localhost:8080/api/gacha/items
```

## ☁️ Деплой в Azure

Проект настроен для деплоя в **Azure Container Apps**.

### Используемые ресурсы:
- **Azure Container Apps**: Хостинг приложения (Serverless Containers)
- **Azure Container Registry**: Хранение Docker образов
- **Custom Domain**: Привязка домена `fammelloot.me`
- **Managed Certificates**: Автоматические SSL сертификаты

### Команды для деплоя:

```bash
# Сборка и деплой одной командой
az containerapp up --name gacha-app --resource-group rg-fammelloot --source .
```

## 🎲 Gacha механика

### Вероятности редкости:

| Редкость   | Вероятность | Описание        |
|-----------|-------------|-----------------|
| LEGENDARY | 1%          | SSR (самый редкий) |
| EPIC      | 5%          | SR              |
| RARE      | 20%         | R               |
| COMMON    | 74%         | N               |

### Pity система:

- **Hard Pity**: Гарантированный LEGENDARY на **90-м** pull
- **Soft Pity**: Увеличение шанса начинается с **75-го** pull
- После получения LEGENDARY счетчик pity сбрасывается

### Стоимость pulls:

- 1 pull = **160 валюты**
- 10 pulls = **1600 валюты**

## 🛠️ Доработка и развитие

### Возможности для улучшения (TODO):

#### 🟢 Легкий уровень:
- [ ] Добавить ежедневные бесплатные pulls
- [ ] Добавить систему достижений
- [x] Создать простой веб-интерфейс (HTML/CSS/JS)
- [ ] Добавить больше предметов в пул

#### 🟡 Средний уровень:
- [ ] Реализовать работу с реальной БД через Slick
- [ ] Добавить систему баннеров с ротацией
- [ ] Реализовать "featured items" с повышенным шансом
- [ ] Добавить систему обмена/торговли между пользователями
- [ ] Реализовать "pity tracking" визуализацию
- [ ] Добавить WebSocket для real-time уведомлений

#### 🔴 Сложный уровень:
- [ ] Добавить систему "Weapon/Character banner" с раздельным pity
- [ ] Реализовать "Epitomized Path" (гарантия конкретного предмета)
- [ ] ML анализ для балансировки вероятностей
- [ ] Создать систему "Events" с временными баннерами
- [ ] Добавить "Wish simulator" с визуализацией анимации
- [ ] Интеграция с Discord bot
- [ ] Масштабирование с использованием Akka Cluster

### Идеи для расширения:

1. **Dust система**: Дубликаты → валюта для обмена
2. **Wishlist**: Выбор желаемых предметов
3. **Battle Pass**: Seasonal progression система
4. **Gacha History**: Детальная история всех pulls
5. **Leaderboard**: Рейтинг по редким предметам
6. **Multi-currency**: Разные типы валют (free/paid)

## 📚 Используемые технологии

### Backend:
- **Scala 2.13**: Основной язык
- **Akka HTTP**: HTTP сервер и маршрутизация
- **Circe**: JSON сериализация/десериализация
- **Slick**: SQL абстракция (TODO)
- **SBT**: Система сборки

### Infrastructure:
- **Docker**: Контейнеризация
- **Docker Compose**: Оркестрация
- **PostgreSQL**: Реляционная БД
- **Redis**: Кеширование

## 🧪 Тестирование

Запуск симуляции для проверки вероятностей:

```bash
# Симуляция 10000 pulls
curl http://localhost:8080/api/gacha/simulate/10000
```

Ожидаемый результат (примерно):
```json
[
  {"rarity": "LEGENDARY", "count": 100},  // ~1%
  {"rarity": "EPIC", "count": 500},       // ~5%
  {"rarity": "RARE", "count": 2000},      // ~20%
  {"rarity": "COMMON", "count": 7400}     // ~74%
]
```

## 📖 Полезные команды

### Docker:

```bash
# Запуск в фоновом режиме
docker-compose up -d

# Просмотр логов
docker-compose logs -f gacha-app

# Остановка всех сервисов
docker-compose down

# Остановка с удалением volumes
docker-compose down -v

# Пересборка образов
docker-compose build --no-cache
```

### PostgreSQL (подключение):

```bash
docker exec -it gacha-postgres psql -U gacha_user -d gacha_db
```

### SBT (локальная разработка):

```bash
# Компиляция
sbt compile

# Запуск
sbt run

# Тесты
sbt test

# REPL
sbt console
```

## 🎓 Обучающие ресурсы

Этот проект покрывает следующие темы из книг:

### Scala (первые 18 глав):
- Основы синтаксиса и типы данных
- Классы и объекты
- Паттерн-матчинг
- Коллекции и функциональное программирование
- Futures и асинхронность
- Case classes и ADT
- Организация больших проектов

### Docker in Action (первые 14 глав):
- Основы контейнеризации
- Создание образов (Dockerfile)
- Multi-stage builds для оптимизации
- Docker Compose
- Сети и volumes
- Environment variables
- Health checks и зависимости

## 📝 Лицензия

Проект создан в образовательных целях.

## 👨‍💻 Автор

Студенческий проект для курса Scala + Docker

---

**Удачи в разработке! 🚀**

*Помните: gacha - это весело, но в реальной жизни лучше не злоупотреблять! 😄*
