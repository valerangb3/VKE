# Архитектура VKE

Один Android-модуль `app`, Kotlin и Jetpack Compose. Корневой пакет — `com.vgb3.vke`. Навигация построена на Navigation 3, зависимости — на Hilt, сеть — на Retrofit, локальная карточка и список желаний — на Room. Изображения загружает Coil 3.

## Пакеты

| Пакет | Ответственность и примеры |
| --- | --- |
| `presentation` | Composable, ViewModel и UI-состояния списка и карточки. [DetailsScreen](../app/src/main/java/com/vgb3/vke/presentation/details/DetailsScreen.kt), [DetailsViewModel](../app/src/main/java/com/vgb3/vke/presentation/details/DetailsViewModel.kt). |
| `domain` | Модели без UI/DTO/Room, интерфейс репозитория и UseCase. [AppDetails](../app/src/main/java/com/vgb3/vke/domain/model/AppDetails.kt), [AppRepository](../app/src/main/java/com/vgb3/vke/domain/repository/AppRepository.kt), [GetAppDetailsUseCase](../app/src/main/java/com/vgb3/vke/domain/usecase/GetAppDetailsUseCase.kt). |
| `data` | Реализация репозитория, API и DTO, Room, преобразования в доменные модели. [AppRepositoryImpl](../app/src/main/java/com/vgb3/vke/data/repository/AppRepositoryImpl.kt), [CatalogApi](../app/src/main/java/com/vgb3/vke/data/network/CatalogApi.kt), [мапперы DTO](../app/src/main/java/com/vgb3/vke/data/mapper/AppMapper.kt), [мапперы Room](../app/src/main/java/com/vgb3/vke/data/mapper/AppDetailsEntityMapper.kt). |
| `di` | Конфигурация графа Hilt: [NetworkModule](../app/src/main/java/com/vgb3/vke/di/NetworkModule.kt), [DatabaseModule](../app/src/main/java/com/vgb3/vke/di/DatabaseModule.kt), [RepositoryModule](../app/src/main/java/com/vgb3/vke/di/RepositoryModule.kt). |

`navigation` связывает экраны и аргументы, `ui/theme` содержит тему. Контейнер Hilt запускает [VkeApplication](../app/src/main/java/com/vgb3/vke/VkeApplication.kt), точка входа UI — [MainActivity](../app/src/main/java/com/vgb3/vke/MainActivity.kt).

## Как карточка получает данные

1. [AppNav](../app/src/main/java/com/vgb3/vke/navigation/AppNav.kt) добавляет `AppDetailKey(id)` при выборе приложения. Для этой записи навигации создаётся `DetailsViewModel` с выбранным `appId`.
2. В `init` [DetailsViewModel](../app/src/main/java/com/vgb3/vke/presentation/details/DetailsViewModel.kt) вызывает `loadDetails()`: запускает `observeDetails()` и `GetAppDetailsUseCase(appId)`.
3. [GetAppDetailsUseCase](../app/src/main/java/com/vgb3/vke/domain/usecase/GetAppDetailsUseCase.kt) делегирует загрузку `AppRepository.getAppDetails(id)`. [AppRepositoryImpl](../app/src/main/java/com/vgb3/vke/data/repository/AppRepositoryImpl.kt) вызывает `CatalogApi.getCatalogAppDetails(id)`, то есть `GET catalog/{id}`, преобразует DTO в `AppDetails` и сохраняет в Room. При ошибке сети возвращает сохранённую карточку, если она существует; иначе пробрасывает ошибку. Отмена корутины пробрасывается всегда.
4. [AppDetailsDao.saveAppDetails](../app/src/main/java/com/vgb3/vke/data/local/AppDetailsDao.kt) сохраняет карточку транзакционно, не затирая локальное `isInWishlist` ответом сервера. Репозиторий возвращает модель, прочитанную из Room.
5. Важно: ViewModel не присваивает результат `getAppDetails(appId)` в UI напрямую. [ObserveAppDetailsUseCase](../app/src/main/java/com/vgb3/vke/domain/usecase/ObserveAppDetailsUseCase.kt) подписывает её на `AppRepositoryImpl.observeAppDetails(id)` → `AppDetailsDao.getAppDetails(id): Flow<AppDetailsEntity?>`. Репозиторий пропускает null и преобразует Entity в доменную модель. `observeDetails()` обновляет `_state` в `DetailsUiState.Content`.
6. Дополнительно `GetSimilarAppsUseCase` загружает другие приложения. Этот запрос начинается после основной загрузки; его ошибка не скрывает уже доступную карточку.

## Как Compose узнаёт об изменениях

`DetailsViewModel` хранит `MutableStateFlow<DetailsUiState>` и публикует его через `asStateFlow()`. [DetailsUiState](../app/src/main/java/com/vgb3/vke/presentation/details/DetailsUiState.kt) содержит `Loading`, `Error` или `Content` с карточкой, другими приложениями и состоянием установки.

[DetailsScreen(viewModel)](../app/src/main/java/com/vgb3/vke/presentation/details/DetailsScreen.kt) вызывает `collectAsStateWithLifecycle()`. Новая эмиссия Flow изменяет Compose State и вызывает рекомпозицию читающих его участков. Перегрузка `DetailsScreen(state, ...)` рисует экран и передаёт `state.details` в [DetailsContent](../app/src/main/java/com/vgb3/vke/presentation/details/DetailsContent.kt). Она передаёт `AppDetails.screenshotItems` в [ScreenshotsList](../app/src/main/java/com/vgb3/vke/presentation/details/ScreenshotsList.kt).

Состояние раскрытия описания и выбранный снимок относятся к отображению карточки и хранятся в `DetailsContent` через `rememberSaveable`. Просмотр не запрашивает карточку повторно: использует готовые URL и Coil. [ScreenshotViewer](../app/src/main/java/com/vgb3/vke/presentation/details/ScreenshotViewer.kt) показывает полноэкранный Dialog; закрытие и системный Back сбрасывают выбранный индекс, оставляя карточку в навигации.

## Пример внедрения зависимостей

Фрагмент из [DetailsViewModel](../app/src/main/java/com/vgb3/vke/presentation/details/DetailsViewModel.kt):

```kotlin
@HiltViewModel(assistedFactory = DetailsViewModel.Factory::class)
class DetailsViewModel @AssistedInject constructor(
    @Assisted private val appId: String,
    private val getAppDetails: GetAppDetailsUseCase,
    private val getSimilarApps: GetSimilarAppsUseCase,
    private val observeAppDetails: ObserveAppDetailsUseCase,
    private val toggleWishlistUseCase: ToggleWishlistUseCase,
) : ViewModel()
```

`appId` известен во время навигации, поэтому передаётся через assisted-фабрику. Остальные параметры Hilt создаёт из `@Inject`-конструкторов UseCase. Их `AppRepository` связан с `AppRepositoryImpl` через `@Binds` в `RepositoryModule`; API и DAO предоставляет граф из модулей сети и базы данных.

В [AppNav](../app/src/main/java/com/vgb3/vke/navigation/AppNav.kt):

```kotlin
hiltViewModel<DetailsViewModel, DetailsViewModel.Factory>(
    creationCallback = { factory -> factory.create(key.id) },
)
```

`rememberViewModelStoreNavEntryDecorator()` привязывает ViewModel к записи Navigation 3, а `rememberSaveableStateHolderNavEntryDecorator()` сохраняет состояние Compose для этой записи.

## Проверка документации агентом

Запрос: «Прочитай AGENTS.md и docs/architecture.md. Найди, где карточка получает данные, и проверь объяснение по исходникам».

Сверены `DetailsViewModel.loadDetails()/observeDetails()`, `GetAppDetailsUseCase`, `ObserveAppDetailsUseCase`, `AppRepositoryImpl`, `AppDetailsDao`, `DetailsScreen` и `AppNav`. Уточнение, существенное для текущей реализации: источником UI является наблюдение за Room; сам результат сетевого UseCase напрямую в состояние не записывается. Скриншоты приходят из `screenshotUrlList` DTO через `AppDetails.screenshotItems` и Room.
