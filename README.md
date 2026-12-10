# Заявки на пропуск

Командный Android-клиент для сотрудников. В приложении можно войти по коду, создать заявку на посещение, найти её в списке и отменить до решения охраны. Новый статус появляется после обновления списка или деталей.

Клиент использует Kotlin, Jetpack Compose, Material 3, Ktor CIO и DataStore. [Условие задания](TASK.md) · [OpenAPI командного backend](openapi.yaml) · [Результаты проверок](docs/verification.md)

## Запуск связки

1. В каталоге проекта `nto-team-backend` поднимите учебную PostgreSQL и запустите backend на порту 8080. Пример для PowerShell:

   ```powershell
   docker compose -p nto_team_local -f compose.yml up -d --wait
   $env:ADMIN_KEY = 'local-admin-key'
   .\gradlew.bat bootRun
   ```

   Backend использует локальную базу на порту 5435. Liquibase создаст схему и учебных сотрудников при первом запуске. Проверьте запуск командой `curl.exe http://localhost:8080/api/1111/auth`. Ожидается `200` с именем сотрудника.

2. Откройте корень `nto-team-android` в Android Studio с JDK 17 и Android SDK 36. Запустите конфигурацию `app` на эмуляторе API 26 или новее. Адрес `http://10.0.2.2:8080` из `Constants.HOST` ведёт на порт 8080 компьютера.

3. Войдите в приложение с учебным кодом `1111`. Создайте заявку на будущее время по Москве. Для проверки решения используйте ID с экрана деталей и служебный маршрут backend. [Пошаговая демонстрация](docs/verification.md#демонстрация-на-локальной-связке)

## Сборка APK

В корне Android-проекта выполните `./gradlew assembleDebug`. В PowerShell используйте `.\gradlew.bat assembleDebug`. APK появится в `app/build/outputs/apk/debug/app-debug.apk`. Если Android Gradle Plugin останавливает сборку из-за кириллицы в пути Windows, соберите проект из каталога с латиницей.

Спецификация в корне совпадает с `openapi.yaml` командного backend. Ключ охраны вводится только при вызове служебного маршрута с компьютера. [Контракт](openapi.yaml)
