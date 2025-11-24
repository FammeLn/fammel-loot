# Отчет о развертывании и архитектуре (Post-Mortem)

**Дата:** 24 ноября 2025 г.
**Статус:** Проблема решена (v1.2 развернута)

## 1. Архитектура и Маршрутизация (Критически важно)

В проекте существуют два контейнера, но маршрутизация настроена неочевидным образом:

*   **`gacha-frontend` (Nginx)**:
    *   Служит только для внутренней разработки или прямого доступа через Azure URL (`gacha-frontend.*.azurecontainerapps.io`).
    *   **НЕ ИСПОЛЬЗУЕТСЯ** основным доменом `fammelloot.me`.
*   **`gacha-app` (Backend / Scala)**:
    *   Основной контейнер, к которому привязан домен `fammelloot.me`.
    *   **Особенность:** Backend самостоятельно раздает статические файлы фронтенда.
    *   **Механизм:** В `Main.scala` настроены маршруты `getFromDirectory("/app/frontend")`.
    *   **Сборка:** `Dockerfile` в корне проекта копирует папку `frontend/` внутрь образа бэкенда (`COPY frontend /app/frontend`).

## 2. Суть проблемы ("Почему я не вижу изменений?")

При обновлении кода в папке `frontend/`:
1.  Мы пересобирали и деплоили контейнер `gacha-frontend`.
2.  Это обновляло Nginx-версию, но **не влияло** на `gacha-app`.
3.  Пользователь, заходя на `fammelloot.me`, попадал на `gacha-app`, который отдавал **старую версию** файлов, "запеченную" в него при последней сборке бэкенда.

## 3. Инструкция по развертыванию (Deployment Guide)

Чтобы обновить фронтенд на `fammelloot.me`, необходимо пересобрать **БЭКЕНД**.

### Шаг 1: Внесение изменений
Внесите изменения в файлы в папке `frontend/` (js, css, html).

### Шаг 2: Сборка образа (из корня проекта)
Необходимо собрать образ `gacha-app`, так как он включает в себя фронтенд.

```powershell
# Находясь в корне проекта (gacha-simulator/)
docker build -t fammel/gacha-app:latest .
```

### Шаг 3: Тегирование и Пуш в ACR
```powershell
docker tag fammel/gacha-app:latest acr7w3c7cmgrpoom.azurecr.io/gacha-app:v<NEXT_VERSION>
docker push acr7w3c7cmgrpoom.azurecr.io/gacha-app:v<NEXT_VERSION>
```

### Шаг 4: Обновление Container App
```powershell
az containerapp update --name gacha-app --resource-group rg-fammelloot --image acr7w3c7cmgrpoom.azurecr.io/gacha-app:v<NEXT_VERSION>
```

## 4. Полезные команды для проверки

*   **Проверка привязки домена:**
    ```powershell
    az containerapp show --name gacha-app --resource-group rg-fammelloot --query properties.configuration.ingress.customDomains
    ```
*   **Проверка версии на сайте (PowerShell):**
    ```powershell
    (Invoke-WebRequest -Uri "https://fammelloot.me").Content | Select-String "v1.2"
    ```

## 5. Файлы конфигурации

*   `Dockerfile` (в корне): Отвечает за сборку бэкенда + копирование фронтенда.
*   `src/main/scala/com/gacha/Main.scala`: Содержит логику раздачи статики (`pathSingleSlash`, `getFromDirectory`).
*   `frontend/nginx.conf`: Используется только контейнером `gacha-frontend` (игнорируется на проде).
