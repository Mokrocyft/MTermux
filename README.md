# MTermux

Терминал, SSH/SFTP-клиент и менеджер пакетов для Android (ARM64, API 37).

## Возможности

- **Терминал:** PTY-сессии, несколько вкладок, разделение экрана (split-view), буфер прокрутки, выделение текста, поиск, настраиваемая панель доп. клавиш, поддержка root-сессий.
- **SSH и SFTP:** профили серверов, пароли и приватные ключи (генерация, импорт, FileZilla XML), проброс портов (`-L`, `-D`), ProxyJump (`-J`), встроенный файловый менеджер (локальные файлы, SD, root, удалённый SFTP), просмотр и редактирование текстовых файлов с подсветкой синтаксиса, просмотр изображений и SVG.
- **Пакеты:** просмотр установленных `dpkg`-пакетов и управление через `pkg`/`apt` в окружении `com.mtermux`.
- **Фоновый режим:** foreground-сервис с опциональным WakeLock и автоматическим освобождением при простое.
- **Локализация:** русский, украинский, английский, немецкий, испанский, французский, польский, португальский, турецкий, китайский.

## Архитектура

- **Rust (`rust/`):**
  - `mtermux-core-rs` — статическая библиотека (`libmtermux_core_rs.a`): VT-парсер и упаковка строк рендера, подсветка синтаксиса, SSH/SFTP-команды и парсеры, `dpkg`-парсер, OKLCH-генератор палитры, статическая таблица переводов, root-демон, установщик bootstrap, перенаправление путей `LD_PRELOAD`.
  - `mtermux-bins` — CLI-утилиты (`mtermux-clip`, `mtermux-exec`, `mtermux-open`).
  - `mtermux-bootstrap` — сборка и патчинг `bootstrap-aarch64.zip` под префикс `com.mtermux`.
- **C++ (`app/src/main/cpp/`):**
  - `termux_core.cpp` — тонкий JNI-мост к Rust-ядру (`libmtermux_core_rs.a`).
  - `mtermux_redirect.cpp` — тонкий `LD_PRELOAD`-перехватчик libc/syscall, делегирующий логику в Rust (`redirect.rs`).
- **Kotlin (`app/src/main/java/com/mtermux/app/`):**
  - UI без внешних Java/AndroidX-зависимостей (только стандартный Android Framework).

## Сборка

Требования: JDK 25/27, Android SDK (API 37, Build-Tools 37.0.0, NDK 31.0.16996043), CMake 4.5.1, Rust (`aarch64-linux-android`).

```bash
# 1. Тесты Rust
cargo test --manifest-path rust/Cargo.toml --workspace

# 2. Сборка нативного ядра Rust под arm64-v8a (см. .github/workflows/build.yml)
# 3. Сборка APK
./gradlew assembleRelease
```

Автоматическая сборка настроена в `.github/workflows/build.yml` с кэшированием Rustup, Cargo/target, Bootstrap, CMake, NDK, Build-Tools и Gradle/`.cxx`.
