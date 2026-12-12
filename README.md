# MTermux

Терминал, SSH/SFTP-клиент и менеджер пакетов для Android (ARM64, API 37).

## Возможности

- **Терминал:** PTY-сессии, вкладки, разделение экрана (split-view), буфер прокрутки, выделение текста, поиск по буферу, кликабельные URL и OSC 8 гиперссылки, настраиваемая панель доп. клавиш, поддержка root-сессий.
- **SSH и SFTP:** профили серверов, пароли и приватные ключи (генерация, импорт, FileZilla XML), проброс портов (`-L`, `-D`), ProxyJump (`-J`), встроенный файловый менеджер (локальные файлы, SD, root, удалённый SFTP), просмотр и редактирование кода с подсветкой синтаксиса, просмотр изображений и SVG, экспорт/импорт настроек и SSH-профилей в JSON.
- **Пакеты:** просмотр установленных `dpkg`-пакетов и управление через `pkg`/`apt` в окружении `com.mtermux`.
- **Фоновый режим:** foreground-сервис с опциональным WakeLock и автоматическим освобождением при простое.
- **Локализация:** русский, украинский, английский, немецкий, испанский, французский, польский, португальский, турецкий, китайский.

## Архитектура

- **Rust (`rust/`):**
  - `mtermux-core-rs` — статическая библиотека (`libmtermux_core_rs.a`): PTY и менеджер сессий, VT100/xterm-парсер с OSC 8 гиперссылками, поиск по буферу, упаковка строк рендера, подсветка синтаксиса, SSH/SFTP-команды и парсеры, `dpkg`-парсер, OKLCH-генератор палитры, таблица переводов, root-демон, установщик bootstrap, логика перенаправления путей и `execve`.
  - `mtermux-bins` — CLI-утилиты (`mtermux-clip`, `mtermux-exec`, `mtermux-open`).
  - `mtermux-bootstrap` — сборка и патчинг `bootstrap-aarch64.zip` под префикс `com.mtermux`.
- **C11 (`app/src/main/cpp/`, 0 строк C++ и без `libc++_static`):**
  - `termux_core.c` — тонкий JNI-мост к Rust-ядру.
  - `mtermux_redirect.c` — тонкий `LD_PRELOAD`-перехватчик libc/syscall, делегирующий логику в Rust (`redirect.rs`).
- **Kotlin (`app/src/main/java/com/mtermux/app/`):**
  - UI без внешних Java/AndroidX-зависимостей (только стандартный Android Framework).

## Сборка

Требования: JDK 25/27, Android SDK (API 37, Build-Tools 37.0.0, NDK 31.0.16996043), CMake 4.5.1, Rust (`aarch64-linux-android`).

```bash
# 1. Тесты и Clippy
RUSTFLAGS="-D warnings" cargo test --manifest-path rust/Cargo.toml --workspace
cargo clippy --manifest-path rust/Cargo.toml --workspace --all-targets -- -D warnings

# 2. Сборка нативного ядра Rust под arm64-v8a и APK (см. .github/workflows/build.yml)
./gradlew assembleRelease
```

Автоматическая сборка и публикация релизов по тегам `v*` настроены в `.github/workflows/build.yml`.
