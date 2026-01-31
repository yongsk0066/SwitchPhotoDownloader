## 코드 리뷰: Refactor architecture with Hilt DI, domain/data layers, and UI component

안녕하세요 @ParkJin0318! 매우 잘 구조화된 리팩토링 PR입니다. 상세한 PR 설명과 함께 아키텍처 개선이 체계적으로 이루어진 점이 인상적입니다.

---

## ✅ 긍정적인 변경사항

### 1. Hilt DI 도입 (매우 좋음)
- `AndroidViewModel` → `ViewModel` 전환으로 테스트 용이성 대폭 향상
- Constructor injection을 통한 명확한 의존성 표현
- Module 분리 (`AppModule`, `DispatcherModule`, `NetworkModule`)가 잘 되어 있음

### 2. Interface 기반 아키텍처 (좋음)
- `PhotoDataSource`, `WifiManager` 인터페이스 도입으로 구현체 교체 용이
- 테스트 시 Mock 객체 주입 가능

### 3. 네트워킹 레이어 개선 (좋음)
- `HttpURLConnection` + 수동 JSON 파싱 → `Retrofit` + `Moshi`
- 타입 안전성 확보 및 에러 핸들링 개선
- `OkHttp` 인터셉터를 통한 로깅 기능 추가

### 4. UI 컴포넌트 분리 (좋음)
- MainActivity 493줄 → 20줄로 대폭 감소
- 재사용 가능한 컴포넌트로 분리 (`WifiActionButton`, `SwitchPhotosDialog`)

### 5. 테스트 추가 (좋음)
- 10개의 ViewModel 테스트 케이스
- `MockK`, `Turbine` 활용한 Flow 테스트

### 6. Kotlin Modern Patterns
- `object` → `data object` 전환 (Kotlin 1.9+ 권장 패턴)
- Constants 중앙 관리로 하드코딩 제거

---

## 🔍 검토 의견 및 제안사항

### 1. WifiManager 네이밍 충돌 주의 ⚠️

```kotlin
// domain/WifiManager.kt
interface WifiManager { ... }
```

Android SDK의 `android.net.wifi.WifiManager`와 이름이 동일합니다. 다음과 같이 변경을 권장합니다:

```kotlin
// 제안
interface SwitchWifiManager { ... }
// 또는
interface WifiConnectionManager { ... }
```

이렇게 하면 import 충돌을 방지하고 명확한 의도를 전달할 수 있습니다.

### 2. Error Handling 패턴 도입 검토 💡

현재 코드에서 예외 처리가 try-catch로 분산되어 있습니다. PR 본문에서 언급하신 `Result` 패턴 도입을 적극 권장합니다:

```kotlin
// 권장 패턴
sealed interface Result<out T> {
    data class Success<T>(val data: T) : Result<T>
    data class Error(val exception: Throwable) : Result<Nothing>
}

// 사용 예시
suspend fun fetchSwitchImageUrls(): Result<List<String>>
```

이를 통해:
- ViewModel에서 일관된 에러 핸들링 가능
- UI에서 에러 상태 명확히 표현 가능
- 테스트 시 에러 케이스 검증 용이

### 3. DispatcherModule 개선 제안 💡

테스트에서 Dispatcher를 교체하려면 Qualifier 추가가 좋습니다:

```kotlin
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

@Module
@InstallIn(SingletonComponent::class)
object DispatcherModule {
    @Provides
    @Singleton
    @IoDispatcher
    fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO
}

// 사용
class PhotoDataSourceImpl @Inject constructor(
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ...
)
```

### 4. Constants 구조 검토 💡

`NetworkConstants`와 `StorageConstants`가 하나의 파일에 있는데, 규모가 커지면 분리를 고려해주세요:

```
util/
├── NetworkConstants.kt
└── StorageConstants.kt
```

### 5. API 응답 모델 확인 필요 📝

`SwitchPhotoApi`의 응답 모델인 `SwitchPhotoResponse`의 구조가 PR 설명에 없습니다. 다음 형태인지 확인 부탁드립니다:

```kotlin
data class SwitchPhotoResponse(
    @Json(name = "FileNames")
    val fileNames: List<String>
)
```

### 6. 테스트 Coverage 확대 권장 💡

현재 ViewModel 테스트만 있는데, 다음 테스트도 추가하면 좋겠습니다:
- `PhotoDataSourceImplTest` - MediaStore 쿼리 로직
- `SwitchPhotoApiTest` - API 응답 파싱 검증 (MockWebServer 활용)

---

## ❓ 질문사항

1. **WifiManagerImpl의 Context 참조**: `@ApplicationContext`를 사용하고 있는데, Activity lifecycle과 관련된 WiFi 콜백에서 메모리 누수 가능성은 없는지 확인 부탁드립니다.

2. **minSdk 36**: 현재 minSdk가 36으로 설정되어 있는데, 이는 상당히 높은 버전입니다. 의도된 것인지 확인 부탁드립니다. (일반적으로 minSdk 24~26 사용)

---

## 📊 결론

**전체 평가: Approve with minor suggestions** 👍

이 PR은 프로젝트의 아키텍처를 크게 개선하는 훌륭한 리팩토링입니다. 제안된 사항들은 선택적이며, 현재 상태로도 머지해도 무방합니다.

주요 성과:
- ✅ 테스트 가능한 아키텍처 구축
- ✅ Clean Architecture 원칙 적용
- ✅ 코드 모듈화 및 가독성 향상
- ✅ 모던 안드로이드 개발 패턴 적용

수고하셨습니다! 🎉
