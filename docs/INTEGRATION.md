# Подключение MJ Base

`dev.mjbase:mj-ui` содержит Kotlin-компоненты Compose. Для приложений на Android Views подключайте `dev.mjbase:mj-foundation` той же версии. Этот AAR предоставляет `dev.mjbase.foundation.MjDimensions` и `MjSettingsViews` без зависимостей на Compose и Kotlin.

Для настроек в стиле MJ Reader сочетайте `MjPreferenceCard`, `MjPreferenceLink`, `MjPreferenceToggle` и `MjPreferenceDivider` в Compose. Добавьте `MjUpdatesPreferenceLink` внутри карточки, чтобы показать состояние обновления. В Android Views используйте `MjSettingsViews.addCard`, `addHeading`, `addDivider` и `Link`. Обе версии используют размеры из `MjSettingsDimensions`. Приложение определяет палитру, иконки, маршруты и содержимое карточек. Для TV действуют правила фокуса и настройки MJ Watch.

## Из Maven

Координаты первого релиза — `dev.mjbase:mj-ui:0.1.0`. После публикации добавьте Maven-репозиторий в `dependencyResolutionManagement.repositories` приложения:

```kotlin
maven {
    url = uri("https://maven.pkg.github.com/MJSasha/mj-base")
    content { includeGroup("dev.mjbase") }
    credentials {
        username = providers.environmentVariable("GITHUB_ACTOR").orNull
        password = providers.environmentVariable("GITHUB_TOKEN").orNull
    }
}
```

Объявите версию в `gradle/libs.versions.toml`:

```toml
[versions]
mj-ui = "0.1.0"

[libraries]
mj-ui = { module = "dev.mjbase:mj-ui", version.ref = "mj-ui" }
```

В Compose-модуле подключите `implementation(libs.mj.ui)`. Пакет требует авторизацию GitHub Packages. Для локальной сборки обычно используется токен с `read:packages`, в Actions — токен рабочего процесса, которому разрешено читать пакет. Укажите токен через окружение. Библиотека поддерживает Android 26+, первая версия собрана с Android SDK 36, Kotlin 2.3 и Java 17.

## Локальная разработка

В приложении с объявленной зависимостью `dev.mjbase:mj-ui` выполните:

```shell
./gradlew --include-build ../mj-base :app:assembleDebug
```

Gradle подставит проекты `:mj-ui` и `:mj-foundation` вместо Maven-артефактов. Для воспроизводимой сборки можно закрепить ревизию MJ Base в Git submodule и включить его через `includeBuild("vendor/mj-base")`. В CI checkout должен загрузить submodule.

Для проверки опубликованных локально артефактов внутри MJ Base используйте два отдельных запуска:

```shell
./gradlew :mj-foundation:publishReleasePublicationToLocalBuildRepository :mj-ui:publishReleasePublicationToLocalBuildRepository
./gradlew -PusePublishedMjUi :sample:assembleDebug
```

## В приложении

1. Оберните Compose-контент в `MjTheme`. Если нужна своя палитра, передайте обе схемы Material 3. Сохраняйте контраст пар `primary/onPrimary`, `primaryContainer/onPrimaryContainer` и `surface/onSurface`.
2. Заменяйте компоненты по одному. Начать можно с theme, кнопок и настроек, затем подключить `MjBottomNavigation` с существующими маршрутами приложения. Для перехода Watch по свайпу передайте `rememberMjNavigationMotion(...).onSwipe` в `mjDestinationSwipe`, `contentModifier` примените к активному экрану, а `swipeTarget` и `onSelect` — к `MjBottomNavigation`. Для скрытия панели передайте `visible = false`. Храните выбранный маршрут и scroll state на стороне приложения.
3. Для заставки скопируйте структуру ресурсов из `sample/src/main/res`. Название, цвета и рисунок замените своими. Соберите системную иконку из тех же векторных слоёв. В `Activity.onCreate` вызовите `mjColdStartupWindow(savedInstanceState != null)` перед `setContent`, а затем показывайте `MjStartupBanner`, пока он не вызовет `onFinished`. Передайте `waiting` по готовности экрана. Пример целиком в `sample`.
4. Проверьте touch-области, крупный текст, светлую и тёмную темы, короткий landscape, открытый IME, системный Back и отключённые анимации. Сравнивайте с установленной сборкой той ревизии, которую выпускаете.

Поставки через GitHub Releases могут подключить [флоу обновлений](UPDATES.md). Порядок создания нового приложения и безопасной миграции собран в [гайде для агентов](AGENT-GUIDE.md).

## Каркас экранов и загрузка

Вызовите `enableEdgeToEdge()` в Activity и используйте `MjAppScaffold` внутри `MjTheme`. Передайте список `MjDestination`, активный идентификатор и callback выбора. До 600 dp каркас показывает нижнюю навигацию, от 600 dp — боковую. Нижняя панель скрывается при открытой клавиатуре. Для вложенного маршрута передайте `navigationVisible = false`, а для свайпа между корневыми разделами — `swipeEnabled = true` только когда экран доступен для взаимодействия. Маршруты, системный Back и состояние экранов ведите в приложении.

Слот контента получает полную ширину каркаса в dp. Используйте её вместе с доступной высотой и масштабом шрифта, если нужно решить, когда раскрывать две колонки. `MjBoundedPane` ограничивает саму панель задачи до 640 dp. Скролл и структуру экрана определяет содержимое слота. Каркас уже учитывает системные отступы и клавиатуру.

```kotlin
MjAppScaffold(
    destinations = destinations,
    active = rootDestination,
    onSelect = ::selectDestination,
    navigationVisible = isRootRoute,
    swipeEnabled = !dialogOpen,
) {
    MjBoundedPane {
        MjLoadingLayout(
            loading = loading,
            placeholder = {
                MjSkeleton(loadingLabel) {
                    MjSkeletonBlock(Modifier.fillMaxWidth(.8f).height(20.dp))
                    MjSkeletonBlock(Modifier.fillMaxWidth(.55f).height(16.dp))
                }
            },
        ) { Content() }
    }
}
```

Подберите геометрию блоков под будущий контент и передайте локализованную подпись о загрузке. `MjSkeleton` объявляет один индикатор прогресса для всей группы. При отключённых системных анимациях скелетон статичен, а содержимое заменяется сразу. Интерактивный пример находится в `sample` на вкладке «Компоновка».

При включённом свайпе `MjAppScaffold` ведёт экран за пальцем. Для собственного каркаса вызовите `rememberMjDestinationSwipeState`. Примените `input` к неподвижному контейнеру, `motion` к содержимому и передайте `previewDestination` в `MjBottomNavigation`. Вызывайте `onNavigate` через тот же обработчик маршрута, что и при обычном выборе раздела. Для существующей анимации входа проверяйте `arrivedBySwipe` при смене маршрута.
