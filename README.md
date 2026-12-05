# Drew ⚡Speed

Agendador de treinos de corrida: um **app Android nativo** (Kotlin + Jetpack Compose) sobre um **backend Spring Boot + GraphQL**.
Você agenda os treinos, o app publica cada um no Health Connect e marca como concluídos os treinos que você já correu.

[![Android](https://github.com/itsdrews/drew-runner-android/actions/workflows/android.yml/badge.svg)](https://github.com/itsdrews/drew-runner-android/actions/workflows/android.yml)
[![Backend](https://github.com/itsdrews/drew-runner-android/actions/workflows/backend.yml/badge.svg)](https://github.com/itsdrews/drew-runner-android/actions/workflows/backend.yml)

## Documentação

| Documento | Conteúdo |
| --- | --- |
| [Arquitetura do app Android](docs/arquitetura-android.md) | Módulos, MVVM, navegação, sessão cifrada, Health Connect, testes |
| [Arquitetura do backend](docs/arquitetura-backend.md) | Camadas, contrato GraphQL, JWT, erros classificados, modelo de dados, configuração |
| [Guia de desenvolvimento](docs/desenvolvimento.md) | Como rodar tudo na sua máquina, roteiro de teste, CI e problemas comuns no Windows |
| [Especificação do port](Drew%20Speed%20Android%20—%20Especificação%20de%20portabilidade.md) | Requisitos e decisões da migração do Angular para o Android |

## Visão geral

```mermaid
flowchart LR
    subgraph Aparelho
        APP["App Android<br/>app · data · domain"]
        HC[("Health Connect")]
        KS[("Android Keystore")]
    end
    subgraph Servidor
        API["Backend Spring Boot<br/>POST /graphql"]
        DB[("PostgreSQL")]
    end
    APP -->|"GraphQL + JWT"| API
    API --> DB
    APP <-->|"corridas · treinos planejados"| HC
    APP -->|"cifra o token"| KS
```

| Pasta | O que tem |
| --- | --- |
| `android/` | App Android em três módulos: `domain` (regras em Kotlin puro), `data` (Apollo, sessão cifrada, Health Connect) e `app` (Compose, ViewModels, Hilt, navegação) |
| `backend/` | Spring Boot 3.5, Spring GraphQL, Spring Security com JWT, JPA e PostgreSQL |
| `docs/` | Documentação de arquitetura e de desenvolvimento |
| `.github/workflows/` | CI do app e do backend |

### App Android, em resumo

- **Clean Architecture + MVVM.** Cada tela é um Composable que só desenha um `StateFlow<UiState>` imutável vindo de um `@HiltViewModel`. Eventos de uma vez só (navegar, snackbar) saem por um `Channel`.
- **O contrato não sai de sincronia.** O Apollo gera o código a partir do `schema.graphqls` do backend. Se o schema mudar, o build do app acusa.
- **Sessão segura.** O JWT fica no DataStore, cifrado com AES-256/GCM numa chave do Android Keystore. Quando o backend responde `UNAUTHORIZED`, o app limpa a sessão e volta ao login com um aviso.
- **Health Connect.** Os treinos agendados viram sessões planejadas, e as corridas registradas por outros apps (Mi Fitness, Samsung Health, Strava…) marcam os treinos passados como concluídos. Os dados de saúde não saem do aparelho.

### Backend, em resumo

- **Um endpoint, `POST /graphql`.** `register` e `login` são públicos. `workouts`, `scheduleWorkout`, `updateWorkout` e `deleteWorkout` exigem `Authorization: Bearer <jwt>`.
- **Erros classificados.** `UNAUTHORIZED`, `BAD_REQUEST` e `NOT_FOUND` vêm em `errors[].extensions.classification`. Erros inesperados não vazam detalhes internos.
- **Cada usuário só vê os próprios treinos.** O treino de outro usuário responde `NOT_FOUND`.
- **Sem segredos no repositório.** Banco e JWT são configurados por variáveis de ambiente (`backend/.env.example`).

## Início rápido

```bash
# 1. Banco
psql -U postgres -c "CREATE DATABASE training;"

# 2. Backend (Git Bash / Linux / macOS)
cd backend
cp .env.example .env                       # preencha DB_PASSWORD e JWT_SECRET
set -a; . <(tr -d '\r' < .env); set +a
./mvnw spring-boot:run                     # http://localhost:8080/graphql

# 3. App (com um emulador aberto)
cd ../android
./gradlew installDebug                     # aponta para http://10.0.2.2:8080/graphql
```

Num aparelho físico, use `-PdrewSpeedDebugApiUrl=http://<ip-da-máquina>:8080/graphql`. O detalhe de cada passo está no [guia de desenvolvimento](docs/desenvolvimento.md).

> **Windows:** o Android Gradle Plugin recusa caminhos com acento (por exemplo `Área de Trabalho`).
> Mapeie a pasta numa unidade com `subst R: "C:\caminho\drew-runner-kotlin"` e rode o Gradle em `R:\android`.

## Testes

```bash
cd backend && ./mvnw test                                         # H2 em memória, não precisa de banco
cd android && ./gradlew test ktlintCheck :app:lintDebug :data:lintDebug
```

O CI roda os mesmos comandos a cada push e pull request, e publica o APK de debug como artefato.
