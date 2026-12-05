# Arquitetura do app Android

App nativo em Kotlin com Jetpack Compose. Ele substitui o antigo frontend Angular e conversa com o mesmo backend GraphQL.

## Visão geral

O app segue a **Clean Architecture** em três módulos Gradle, com **MVVM** na camada de interface.
A dependência entre módulos vai sempre para dentro: `app` conhece `data` e `domain`, `data` conhece `domain`, e o `domain` não conhece ninguém.

```mermaid
flowchart LR
    subgraph app [":app — interface"]
        UI[Telas Compose] --> VM[ViewModels]
        NAV[NavHost + SessionViewModel]
    end
    subgraph data [":data — infraestrutura"]
        REPO[Repositórios]
        APOLLO[Apollo GraphQL]
        SESSION[Sessão cifrada]
        HC[Health Connect]
    end
    subgraph domain [":domain — Kotlin puro"]
        MODEL[Modelos]
        IFACE[Interfaces de repositório]
        RULES[Validação e casos de uso]
    end
    VM --> IFACE
    VM --> RULES
    REPO -. implementa .-> IFACE
    REPO --> APOLLO
    REPO --> SESSION
    REPO --> HC
    APOLLO -->|"POST /graphql"| BACKEND[(Backend Spring)]
```

| Módulo | Tipo | Depende de | Responsabilidade |
| --- | --- | --- | --- |
| `domain` | Biblioteca JVM, sem Android | nada | Modelos, contratos dos repositórios, regras de validação e de linha do tempo |
| `data` | Biblioteca Android | `domain` | Rede (Apollo), sessão (DataStore + Keystore), Health Connect e as implementações dos repositórios |
| `app` | Aplicação Android | `domain`, `data` | Telas Compose, ViewModels, navegação, tema, injeção de dependência e `BuildConfig` |

Como o `domain` é Kotlin puro, as regras de negócio são testadas na JVM, sem emulador e sem Robolectric.

## Stack

| Assunto | Escolha |
| --- | --- |
| Linguagem / build | Kotlin 2.2, Android Gradle Plugin 8.13, Gradle 8.13, catálogo de versões em `gradle/libs.versions.toml` |
| SDK | `minSdk` 26, `targetSdk` 35, `compileSdk` 36 (exigido pelo Health Connect 1.1) |
| Interface | Jetpack Compose (BOM 2025.10), Material 3, tema escuro próprio |
| Navegação | Navigation Compose 2.9 com rotas tipadas (`@Serializable`) |
| Injeção de dependência | Hilt 2.57 (via KSP) |
| Rede | Apollo Kotlin 4.3, com código gerado a partir do schema do backend |
| Persistência | DataStore Preferences, com o token cifrado por AES-GCM numa chave do Android Keystore |
| Saúde | Health Connect (`androidx.health.connect:connect-client` 1.1.0) |
| Assincronia | Coroutines e Flow |
| Testes | JUnit 5, MockK, Turbine, Apollo MockServer |
| Qualidade | ktlint (plugin Gradle), Android Lint |

## Módulo `domain`

`android/domain/src/main/kotlin/com/drew/speed/domain/`

| Pacote | Conteúdo |
| --- | --- |
| `model` | `Workout` e `WorkoutDraft` (treino salvo e treino ainda não salvo), `User`, `CompletedRun` (corrida lida do Health Connect) e `DomainError` |
| `repository` | `AuthRepository`, `WorkoutRepository`, `HealthRepository` (com `HealthAvailability`) |
| `validation` | `AuthValidator` (nome com 3+ caracteres, e-mail, senha com 6+) e `WorkoutValidator` (título, data/hora no futuro, distância ≥ 0,1 km, duração ≥ 1 min; aceita vírgula ou ponto) |
| `usecase` | `WorkoutTimeline` (divide em "Próximos", do mais perto ao mais longe, e "Anteriores", do mais recente ao mais antigo) e `MatchCompletedRuns` (liga cada treino passado à corrida do mesmo dia que começou mais perto do horário agendado, usando cada corrida no máximo uma vez) |

**Erros.** O `DomainError` é uma *sealed interface* com `Unauthorized`, `InvalidData`, `NotFound`, `Network` e `Unknown`.
Os repositórios devolvem `Result<T>`. Em caso de falha, a exceção é uma `DomainException` que carrega o `DomainError`, e a interface converte esse erro em texto.

**Datas.** O `Workout.dateTime` é um `LocalDateTime`, sem fuso, igual ao do backend. A decisão entre "passado" e "futuro" usa um `Clock` injetado, o que deixa os testes determinísticos.

## Módulo `data`

`android/data/src/main/kotlin/com/drew/speed/data/`

### Rede: Apollo GraphQL

- As operações ficam em `src/main/graphql/.../Auth.graphql` e `Workouts.graphql`. O fragmento `WorkoutFields` é compartilhado entre a query e as mutations.
- O Apollo lê o schema direto de `../backend/src/main/resources/graphql/schema.graphqls`. **Se o contrato mudar no backend, o build do app quebra**, em vez de falhar só em tempo de execução.
- `AuthInterceptor` coloca `Authorization: Bearer <token>` em todas as operações, menos `Login` e `Register`.
- `ErrorMapper` (`toResult`) converte a resposta em `Result`. O backend responde HTTP 200 com `errors[].extensions.classification`:

  | Classificação GraphQL | `DomainError` |
  | --- | --- |
  | `UNAUTHORIZED`, `FORBIDDEN` | `Unauthorized` |
  | `BAD_REQUEST` | `InvalidData` |
  | `NOT_FOUND` | `NotFound` |
  | falha de rede (`ApolloNetworkException`) | `Network` |
  | qualquer outra | `Unknown` |

- A URL vem do módulo `app` por meio do qualificador `@ApiUrl` (`BuildConfig.API_URL`).

### Sessão

- `SessionStorage` expõe o token como `Flow<String?>`. A implementação, `EncryptedSessionStorage`, grava o token no DataStore (arquivo `session`).
- `KeystoreTokenCipher` cifra o token com **AES-256/GCM**. A chave (alias `drew_speed_session`) é gerada dentro do Android Keystore e nunca sai dele. O valor salvo é `IV (12 bytes) + texto cifrado`, em Base64.
- Se a decifragem falhar (porque a chave foi apagada ou o dado está corrompido), o token é tratado como ausente e o usuário volta ao login.
- O backup do Android está desligado (`allowBackup="false"` e regras de extração), já que um token cifrado com uma chave do aparelho não serve em outro aparelho.

### Repositórios

| Classe | O que faz |
| --- | --- |
| `AuthRepositoryImpl` | `login` e `register` salvam o token e devolvem o `User`. `logout` apaga o token. `isLoggedIn` é derivado do Flow do token |
| `WorkoutRepositoryImpl` | Guarda a lista em memória num `Snapshot` marcado com o token que a buscou, para que uma sessão nunca veja os treinos da anterior. Depois de cada escrita, faz `refresh()` (como o `refetchQueries` do Angular) e sincroniza com o Health Connect. Se o backend responder `Unauthorized`, apaga a sessão, e a navegação leva ao login |
| `HealthConnectRepository` | Veja abaixo |

### Health Connect

O Health Connect substitui o "Apple Saúde" do plano original. **Os dados de saúde ficam no aparelho e não vão para o backend.**

| Operação | Detalhe |
| --- | --- |
| Disponibilidade | `getSdkStatus` devolve `AVAILABLE`, `NEEDS_UPDATE` (abre a Play Store) ou `NOT_SUPPORTED` (a integração fica escondida) |
| Ler corridas | Lê `ExerciseSessionRecord` dos tipos `RUNNING` e `RUNNING_TREADMILL`. A distância de cada sessão vem do *aggregate* de `DistanceRecord.DISTANCE_TOTAL`, que evita contar duas vezes quando dois apps registram a mesma corrida |
| Publicar treino | Grava um `PlannedExerciseSessionRecord` (corrida, meta de distância, duração do treino) com `clientRecordId = "drew-speed-workout-<id>"`. Com esse id, o insert vira *upsert*: editar o treino substitui a sessão planejada |
| Remover | Ao excluir o treino, apaga pelo mesmo `clientRecordId` |
| Pré-condições | Para escrever, `FEATURE_PLANNED_EXERCISE` precisa estar disponível e a permissão concedida. Sem isso, a operação simplesmente não faz nada |

Permissões declaradas no `AndroidManifest.xml`: `READ_EXERCISE`, `READ_DISTANCE` e `WRITE_PLANNED_EXERCISE`.
A tela que explica o uso dos dados é a `HealthPrivacyActivity`. Ela é aberta pela ação `ACTION_SHOW_PERMISSIONS_RATIONALE` (Android ≤ 13) e pelo alias `VIEW_PERMISSION_USAGE` (Android 14+).

Uma falha no Health Connect **não desfaz** um treino já salvo no backend (`runCatching` em `afterWrite`).

## Módulo `app`

`android/app/src/main/kotlin/com/drew/speed/`

### Padrão das telas (MVVM com fluxo de dados em uma só direção)

```mermaid
flowchart LR
    S[Screen Composable] -- "eventos: onXChange, onSubmit" --> V[ViewModel]
    V -- "StateFlow&lt;UiState&gt; imutável" --> S
    V -- "Channel: eventos de uma vez (navegar, snackbar)" --> S
    V --> R[Repositórios do domain]
```

- Cada tela tem um `@HiltViewModel` que expõe um `StateFlow` de uma `data class ...UiState`, sempre imutável e alterado com `update { it.copy(...) }`.
- Eventos de uma vez só, como "salvou, volte" ou uma mensagem de erro, saem por um `Channel` consumido como `Flow`. Por isso não reaparecem quando a tela gira.
- Os textos de erro são `UiText` (recurso de string ou texto do servidor), resolvidos só no Composable.
- Os argumentos de rota são lidos com `savedStateHandle[Route.ARG_*]`, e não com `toRoute()`, porque o `toRoute()` precisa de um `Bundle` real e quebraria os testes na JVM. O `RoutesTest` garante que os nomes batem com as propriedades das rotas.

### Telas

| Tela | ViewModel | Destaques |
| --- | --- | --- |
| Login | `LoginViewModel` | Validação local antes de chamar o backend. Mostra o aviso "sessão expirada" quando chega por expiração (`LoginRoute(sessionExpired = true)`) |
| Cadastro | `RegisterViewModel` | Mesmas regras do backend. Depois de cadastrar, já entra logado |
| Meus Treinos | `WorkoutListViewModel` | Seções "Próximos" e "Anteriores". O cabeçalho de "Próximos" só aparece quando também há anteriores. Tem *pull-to-refresh*, banner do Health Connect (conectar ou atualizar, com opção de dispensar) e selo "concluído" nos treinos passados que têm corrida correspondente |
| Agendar / Editar treino | `WorkoutFormViewModel` | Seletores de data e hora. Erros por campo vêm do `WorkoutValidator`. Excluir pede confirmação. Sem `id`, cria; com `id`, edita |

### Navegação e guarda de sessão

Rotas tipadas em `navigation/Routes.kt`: `LoginRoute(sessionExpired)`, `RegisterRoute`, `WorkoutsRoute` e `WorkoutFormRoute(id?)`.

O `SessionViewModel` faz o papel do `authGuard` do Angular. O `DrewSpeedNavHost` observa `isLoggedIn`:

```mermaid
stateDiagram-v2
    [*] --> Lendo: abre o app
    Lendo --> Login: sem token
    Lendo --> Treinos: token salvo
    Login --> Cadastro
    Cadastro --> Treinos: cadastrou
    Login --> Treinos: login ok
    Treinos --> Formulario: + ou toque no card
    Formulario --> Treinos: salvou ou excluiu
    Treinos --> Login: Sair (limpa a pilha)
    Formulario --> Login: backend respondeu UNAUTHORIZED (aviso de sessão expirada)
```

Entrar tira o login da pilha, e perder a sessão limpa a pilha inteira. Enquanto o DataStore ainda não foi lido (`isLoggedIn == null`), só o fundo é desenhado, o que evita piscar a tela de login.

### Injeção de dependência

- `data/di/DataModule.kt`: `DataBindings` liga interfaces a implementações (`@Binds`), e `DataProviders` cria o `ApolloClient` e o `DataStore`, ambos singleton.
- `app/di/AppModule.kt`: fornece `@ApiUrl` (do `BuildConfig`) e o `Clock`.

### Build types e segurança de rede

| Build | URL da API | Tráfego HTTP |
| --- | --- | --- |
| `debug` | `-PdrewSpeedDebugApiUrl`, padrão `http://10.0.2.2:8080/graphql` (o `localhost` da máquina visto do emulador) | Texto puro liberado para qualquer host, para alcançar o backend local pelo emulador ou pela rede de casa (`src/debug/res/xml/network_security_config.xml`) |
| `release` | `-PdrewSpeedReleaseApiUrl`, **obrigatório e com HTTPS** (o build falha sem ele) | Só HTTPS. R8 ligado (`isMinifyEnabled`) |

### Ferramenta de debug: corrida falsa

O build `debug` tem um botão 🐞 na barra da tela "Meus Treinos" (`src/debug/kotlin/com/drew/speed/debug/DebugActions.kt`). Ele grava no Health Connect uma `ExerciseSessionRecord` RUNNING e um `DistanceRecord` para cada treino passado que ainda não tem corrida. Os registros usam o horário, a distância e a duração do treino e terminam no máximo em "agora". Depois disso a lista é recarregada. Serve para testar a marcação de concluído no emulador, onde nenhum app registra corridas.

- As permissões `WRITE_EXERCISE` e `WRITE_DISTANCE` são pedidas só quando você toca no botão e só existem no manifesto de debug (`src/debug/AndroidManifest.xml`).
- No `release`, `DebugFakeRunAction` é uma função vazia (`src/release/...`), e o app não declara essas permissões.

## Testes

```bash
cd android
./gradlew test          # unitários de todos os módulos (JUnit 5)
./gradlew ktlintCheck   # estilo
./gradlew :app:lintDebug :data:lintDebug
```

| Módulo | O que cobre |
| --- | --- |
| `domain` | `WorkoutValidatorTest`, `AuthValidatorTest`, `WorkoutTimelineTest` (inclui `MatchCompletedRuns`) |
| `data` | `AuthRepositoryImplTest` e `WorkoutRepositoryImplTest` contra o **Apollo MockServer**: cabeçalho de autenticação, mapeamento de erros, expiração de sessão, cache por token e sincronização com a saúde. Os mocks precisam de `__typename` nos objetos com fragmento |
| `app` | Testes de todos os ViewModels com repositórios falsos (`TestSupport.kt`) e `Clock` fixo, mais o `RoutesTest` e o `SessionViewModelTest` |

## Limitações conhecidas

- **Treinos passados não podem ser editados.** O backend recusa data no passado tanto na criação quanto na edição, e o formulário aplica a mesma regra. Excluir funciona.
- **A lista de treinos não é paginada.** O backend devolve todos os treinos do usuário.
- **Marcar como concluído** depende de outro app (Mi Fitness, Samsung Health, Strava…) gravar a corrida no Health Connect. No emulador, o fluxo foi testado com a [corrida falsa de debug](#ferramenta-de-debug-corrida-falsa), mas ainda não com um app real num aparelho.
