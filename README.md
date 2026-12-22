# detect_demo 开发规范

Kotlin + MVVM。界面用 XML 与 ViewBinding。数据用协程和 Flow：数据层只出冷流，ViewModel 把冷流转成热流给界面。

当前工程是单模块 `:app`，包名 `com.example.detect_demo`，`minSdk 33`。不引入 Jetpack Compose 和 Hilt。依赖通过构造函数传入。

## 分层

```
com.example.detect_demo
├── ui          Activity、ViewModel、UiState、一次性事件
├── domain      有业务规则时才加 UseCase
└── data
    ├── repository
    ├── source  本地 / 远程数据源
    └── model
```

依赖只能从上往下：

- `ui` 可以依赖 `domain` 和 `data` 的仓库接口。
- `domain` 只依赖仓库接口和领域模型，不知道界面。
- `data` 实现仓库，不知道 `ui`。
- Activity 不访问数据源，不写业务判断。点击和输入转成 ViewModel 的方法。

简单的读和写可以让 ViewModel 直接调用仓库。出现校验、组合多个数据源、或可单独测试的业务规则时，再抽 UseCase。UseCase 只做一件事，入口是 `operator fun invoke(...)`。

## 冷流和热流

冷流是 `Flow`。每次 `collect` 重新执行上游。数据源、仓库、UseCase 的对外结果用冷流，函数返回，不做成长期存活的属性。

热流是 `StateFlow` 和 `SharedFlow`。订阅者共享同一份数据。只有 ViewModel 对界面暴露热流。

| | 冷流 `Flow` | 热流 |
|---|---|---|
| 谁创建 | 数据源、Repository、UseCase | ViewModel |
| 怎么暴露 | 函数返回值 | 只读属性 |
| 收集次数 | 每次收集各自执行 | 多个收集者看同一份 |
| 典型用途 | 请求、查询、回调桥接 | 界面状态、一次性事件 |

ViewModel 是冷流转热流的唯一边界：

```kotlin
val uiState: StateFlow<XxxUiState> = repository.observe()
    .map { XxxUiState(data = it, isLoading = false, errorMessage = null) }
    .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = XxxUiState(),
    )
```

`WhileSubscribed(5_000)`：界面进入 `STARTED` 后才订阅上游，离开约 5 秒后取消。旋转屏幕期间上游不会重跑。

界面在 `STARTED` 之后收集，配置变化后会重新收集，状态由 `StateFlow` 重放最近一次值：

```kotlin
lifecycleScope.launch {
    repeatOnLifecycle(Lifecycle.State.STARTED) {
        viewModel.uiState.collect { state -> render(state) }
    }
}
```

不要用 `lifecycleScope.launch { flow.collect { } }` 裸收集。那样会在 `STOPPED` 之后继续收集。

### 数据层

- 网络、数据库、传感器、回调用 `flow { }`、`callbackFlow` 或 Room / Retrofit 自带的冷流。
- 在数据源末尾 `flowOn(Dispatchers.IO)`。界面和 ViewModel 不再切线程。
- 仓库对外返回冷 `Flow` 或 `suspend` 函数。一次请求用 `suspend`，持续观察用 `Flow`。
- 仓库不调用 `stateIn` / `shareIn`，不把 `MutableStateFlow` 交给界面。
- 必须在进程内共享的缓存（例如当前检测会话）可以留在数据层内部。对外只暴露只读 `StateFlow`，可变引用保持 `private`。

### ViewModel

- 屏幕状态一个 `StateFlow<XxxUiState>`。同一屏不要拆成多个互相拼装的状态流。
- 可变状态留在 ViewModel 内部。对外是只读 `StateFlow`。
- 用 `update { copy(...) }` 改状态，避免整份覆盖丢掉其他字段。
- 用户动作是 `fun`，内部 `viewModelScope.launch`。不要在 ViewModel 里 `collect` 一次再手动灌进另一个流；能用 `map`、`combine`、`flatMapLatest`、`stateIn` 表达的转换不要手写收集。
- 新的一次加载要取消上一次时，用 `flatMapLatest`。

### 一次性事件

跳转、Toast、Snackbar 用 `SharedFlow`，不放进 `UiState`：

```kotlin
private val _events = MutableSharedFlow<XxxEvent>(
    replay = 0,
    extraBufferCapacity = 1,
    onBufferOverflow = BufferOverflow.DROP_OLDEST,
)
val events: SharedFlow<XxxEvent> = _events.asSharedFlow()
```

`replay = 0`：新订阅者看不到旧事件，旋转屏幕不会把 Toast 再弹一次。这类事件允许漏一次。必须让用户看到的结果（失败原因、检测结论）写进 `UiState`。

界面用同一个 `repeatOnLifecycle(STARTED)` 收集 `events`。

## 界面状态

一个屏幕一个 `data class`：

```kotlin
data class XxxUiState(
    val isLoading: Boolean = false,
    val data: Xxx? = null,
    val errorMessage: String? = null,
)
```

- `isLoading` 表示进行中的请求。已有内容时可以继续显示旧 `data`。
- `errorMessage` 是给人看的句子。异常在数据层或 ViewModel 转成文案，不把异常类型抛到 Activity。
- 空数据用 `data == null` 或空集合，不用额外的空状态类，除非空状态有独立操作。

## 协程

- 界面：`lifecycleScope` + `repeatOnLifecycle`。
- ViewModel：`viewModelScope`。
- 数据层：调用方的协程里执行，用 `flowOn` 指定线程，不自己开全局作用域。
- 不用 `GlobalScope`。
- 不用 `LiveData`。
- `suspend` 函数默认主线程安全：阻塞和 IO 在函数内部切到 `Dispatchers.IO`。

## 命名

| 种类 | 名字 |
|---|---|
| 页面 | `XxxActivity` |
| 状态持有者 | `XxxViewModel` |
| 界面状态 | `XxxUiState` |
| 一次性事件 | `XxxEvent` |
| 仓库接口 / 实现 | `XxxRepository` / `XxxRepositoryImpl` |
| 数据源 | `XxxLocalDataSource`、`XxxRemoteDataSource` |
| 用例 | 动词短语，如 `StartDetectionUseCase` |

布局文件 `activity_xxx.xml`，ViewBinding 开启后由构建生成绑定类。新页面用 ViewBinding，不再 `findViewById`。

## 依赖方向示例

```kotlin
class XxxRemoteDataSource {
    fun observe(): Flow<Xxx> = flow {
        emit(fetch())
    }.flowOn(Dispatchers.IO)
}

class XxxRepositoryImpl(
    private val remote: XxxRemoteDataSource,
) : XxxRepository {
    override fun observe(): Flow<Xxx> = remote.observe()
}

class XxxViewModel(
    private val repository: XxxRepository,
) : ViewModel() {
    val uiState: StateFlow<XxxUiState> = repository.observe()
        .map { XxxUiState(data = it) }
        .catch { emit(XxxUiState(errorMessage = "加载失败")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), XxxUiState())
}
```

ViewModel 由界面用 `ViewModelProvider.Factory` 创建，在工厂里 new 出数据源和仓库。有第二处需要同一仓库时，再把构造集中到一处，仍然不用 Hilt。

## 禁止

- Activity 或 Fragment 里直接请求网络、读数据库、写业务分支。
- 在仓库或 UseCase 里 `stateIn` / `shareIn` 给界面用。
- 把 `MutableStateFlow` / `MutableSharedFlow` 暴露到 ViewModel 外面。
- 一个屏幕多份并列的 `StateFlow` 拼出同一块界面。
- `lifecycleScope.launch` 里裸 `collect`。
- `GlobalScope`、`LiveData`、在 ViewModel 里 `collect` 再塞回 `LiveData`。
- 在界面层 `flowOn` 或 `withContext` 做 IO。

## 以后再定的内容

检测业务（模型、相机、权限）有具体功能后再补到独立说明。多模块、Compose、Hilt 不在本规范里。
