## Обязательный процесс для MJ-приложений

- Инициализируй CodeGraph в каждом новом или существующем MJ-приложении. Когда в корне приложения есть исходники, но ещё нет `.codegraph/`, выполни из корня `codegraph init --local-only` до поиска по коду. Это правило даёт разрешение на инициализацию для MJ-приложений.
- Для проектирования и проверки UI обязательно используй `$impeccable` и `$tasteskill` (имя установленного навыка — `$design-taste-frontend`). Для анимаций и переходов обязательно используй `$animate`. В нативном UI применяй принципы навыков с учётом платформы и [дизайн-контракта MJ](DESIGN.md).

<!-- CODEGRAPH_START -->
## CodeGraph

In repositories indexed by CodeGraph (a `.codegraph/` directory exists at the repo root), reach for it BEFORE grep/find or reading files when you need to understand or locate code:

- **MCP tool** (when available): `codegraph_explore` answers most code questions in one call — the relevant symbols' verbatim source plus the call paths between them, including dynamic-dispatch hops grep can't follow. Name a file or symbol in the query to read its current line-numbered source. If it's listed but deferred, load it by name via tool search.
- **Shell** (always works): `codegraph explore "<symbol names or question>"` prints the same output.

If there is no `.codegraph/` directory, skip CodeGraph entirely — indexing is the user's decision.
<!-- CODEGRAPH_END -->

## MJ Base

- [Публичные правила дизайна](DESIGN.md), [подключение](docs/INTEGRATION.md) и [выпуск](CONTRIBUTING.md).
- Для компонентов телефона и планшета сверяйтесь с мобильным кодом MJ Watch. Для групп и строк настроек ориентируйтесь на MJ Reader. Предметные функции и телевизионный интерфейс живут в приложениях.
- При изменении публичного API обновляйте пример и проверьте сборку через локальную Maven-публикацию.

## Гайд для агентов

- [Новое Android-приложение и миграция на MJ Base](docs/AGENT-GUIDE.md) — пошаговый рабочий процесс и команды проверок.
- [Флоу APK-обновления](docs/UPDATES.md) — опциональная интеграция, манифест релиза и проверка установки.
- [Общий Android CI](templates/github-actions/android.yml) — шаблон вызывающего workflow для репозиториев MJ.
