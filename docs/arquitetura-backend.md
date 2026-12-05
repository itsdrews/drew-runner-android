# Arquitetura do backend

API em Spring Boot que expõe um único endpoint GraphQL (`POST /graphql`) para cadastro, login e o CRUD de treinos de cada usuário.

## Stack

| Assunto | Escolha |
| --- | --- |
| Linguagem / build | Java 17, Maven (wrapper `./mvnw`) |
| Framework | Spring Boot 3.5 (Web, GraphQL, Security, Data JPA, Validation) |
| Banco | PostgreSQL em execução, H2 em memória nos testes |
| Autenticação | JWT stateless (`com.auth0:java-jwt` 4.4, HMAC-SHA256) e senhas com BCrypt |
| Outros | Lombok |

## Camadas

O código fica em `backend/src/main/java/com/runner/training/` e é organizado em camadas:

```mermaid
flowchart TB
    C[Cliente: app Android] -->|"POST /graphql + Bearer JWT"| F[SecurityFilter]
    F --> CTRL[api: UserController, WorkoutController]
    CTRL --> SVC[application.service: AuthService, WorkoutService, TokenService]
    SVC --> DOM[domain.model: User, Workout]
    SVC --> REPO[domain.repository: UserRepository, WorkoutRepository]
    REPO --> DB[(PostgreSQL)]
    CTRL -. exceções .-> ERR[api.error: GraphQlExceptionResolver]
```

| Pacote | Conteúdo |
| --- | --- |
| `api` | Controllers GraphQL (`@QueryMapping` e `@MutationMapping`) |
| `api.error` | `GraphQlExceptionResolver`, que converte exceções em erros GraphQL classificados |
| `application.dto` | Records de entrada e saída: `UserInput`, `LoginInput`, `WorkoutInput`, `AuthResponse` |
| `application.exception` | `UnauthorizedException`, `NotFoundException`, `BusinessRuleException` |
| `application.service` | Regras de aplicação: autenticação, emissão e validação de token, treinos do usuário logado |
| `domain.model` | Entidades JPA. `Workout` valida seus próprios dados |
| `domain.repository` | Interfaces Spring Data JPA |
| `infrastructure` | `SecurityConfig` (cadeia de filtros, BCrypt) e `SecurityFilter` (lê o JWT) |

## Contrato GraphQL

O schema fica em `src/main/resources/graphql/schema.graphqls`. **O app Android gera o código cliente a partir deste arquivo.**

```graphql
type Query {
  workouts: [Workout]                                   # treinos do usuário logado, por data (crescente)
}

type Mutation {
  register(input: UserInput!): AuthResponse             # público
  login(input: LoginInput!): AuthResponse               # público
  scheduleWorkout(input: WorkoutInput!): Workout
  updateWorkout(id: ID!, input: WorkoutInput!): Workout
  deleteWorkout(id: ID!): Boolean
}

input WorkoutInput {
  title: String!
  dateTime: String!        # ISO-8601 sem fuso, ex.: "2026-12-10T07:00:00"
  distanceInKm: Float!
  durationInMinutes: Int!
}
```

`AuthResponse` devolve `token` e `user { id name email }`. A senha nunca aparece no schema.

## Autenticação

```mermaid
sequenceDiagram
    participant App
    participant Filter as SecurityFilter
    participant Svc as WorkoutService
    participant Token as TokenService
    App->>Svc: login(email, senha)
    Svc->>Token: generateToken(user)
    Token-->>App: JWT (iss=runner-training-api, sub=email, exp=+2 h)
    App->>Filter: POST /graphql + Authorization: Bearer JWT
    Filter->>Token: validateToken(jwt)
    Token-->>Filter: e-mail, ou "" se inválido ou expirado
    Filter->>Filter: põe o User no SecurityContext
    Filter->>Svc: segue a requisição
    Svc->>Svc: getAuthenticatedUser(), ou UNAUTHORIZED se anônimo
```

- `/graphql` (e `/graphiql/**`) fica liberado na cadeia do Spring Security. **Quem protege as operações é a camada de serviço**: `WorkoutService.getAuthenticatedUser()` lança `UnauthorizedException` quando o contexto é anônimo. Assim o mesmo endpoint atende tanto as mutations públicas (login e cadastro) quanto as privadas.
- A sessão é *stateless*, sem cookie, e o CSRF está desligado.
- O token assinado com HMAC-SHA256 traz `iss = runner-training-api`, `sub = e-mail` e `exp` configurável (padrão de 2 h).
- Login com e-mail inexistente ou senha errada dá a **mesma mensagem** ("E-mail ou senha inválidos."), para não revelar quais e-mails existem.
- As senhas são guardadas com BCrypt.

## Regras de negócio

| Onde | Regra |
| --- | --- |
| `AuthService.register` | Nome com 3+ caracteres, e-mail válido, senha com 6+ caracteres, e-mail único ("Este e-mail já está cadastrado.") |
| `Workout` (construtor **e** `update`) | Título obrigatório, distância > 0, duração > 0, data/hora não pode estar no passado |
| `WorkoutService` | Cada usuário só vê e altera os próprios treinos (`findAllByUserOrderByDateTimeAsc` e `findByIdAndUser`). Um treino de outro usuário dá `NOT_FOUND`, sem revelar que ele existe |

## Erros

O `GraphQlExceptionResolver` converte as exceções na classificação em `errors[].extensions.classification`. A resposta HTTP é sempre 200, como é padrão no GraphQL:

| Exceção | Classificação |
| --- | --- |
| `UnauthorizedException` | `UNAUTHORIZED` |
| `NotFoundException` | `NOT_FOUND` |
| `BusinessRuleException`, `IllegalArgumentException` | `BAD_REQUEST` |
| qualquer outra | `INTERNAL_ERROR` genérico. O detalhe só vai para o log, nunca para o cliente |

Exemplo:

```json
{
  "errors": [{
    "message": "Sessão expirada. Faça login novamente.",
    "path": ["workouts"],
    "extensions": { "classification": "UNAUTHORIZED" }
  }],
  "data": { "workouts": null }
}
```

## Modelo de dados

```mermaid
erDiagram
    users ||--o{ workouts : "possui"
    users {
        bigint id PK
        varchar name
        varchar email UK
        varchar password "hash BCrypt"
    }
    workouts {
        bigint id PK
        varchar title
        timestamp date_time "hora local, sem fuso"
        double distance_in_km
        int duration_in_minutes
        bigint user_id FK
    }
```

O Hibernate cria e atualiza as tabelas sozinho (`spring.jpa.hibernate.ddl-auto=update`). Não há ferramenta de migração (Flyway/Liquibase).

## Configuração

Toda a configuração sensível vem de **variáveis de ambiente** (veja `backend/.env.example`):

| Variável | Padrão | Uso |
| --- | --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/training` | Conexão JDBC |
| `DB_USERNAME` | `postgres` | Usuário do banco |
| `DB_PASSWORD` | (obrigatória) | Senha do banco |
| `JWT_SECRET` | (obrigatória, o app não sobe sem ela) | Segredo HMAC. Use 32+ bytes aleatórios |
| `JWT_EXPIRATION_MS` | `7200000` (2 h) | Validade do token |
| `GRAPHIQL_ENABLED` | `false` | Liga a interface `/graphiql` (só em desenvolvimento) |

O arquivo `backend/.env` está no `.gitignore`. O Spring **não** lê o `.env` sozinho: exporte as variáveis antes de subir (veja o [guia de desenvolvimento](desenvolvimento.md)).

## Testes

`./mvnw test` usa H2 em memória e um segredo de teste (`src/test/resources/application.properties`), então não precisa de banco nem de segredo real.

| Classe | O que cobre |
| --- | --- |
| `AuthServiceTest` | Validações do cadastro, e-mail duplicado, mensagem única para credenciais inválidas |
| `TokenServiceTest` | Emissão, validação e expiração (com `Clock` fixo) |
| `WorkoutServiceTest` | Isolamento por usuário, `NOT_FOUND` e `UNAUTHORIZED` |
| `WorkoutTest` | Regras da entidade na criação e na edição |
| `WorkoutRepositoryTest` | Consultas JPA por usuário e por ordem |
| `WorkoutControllerTest` | Testes GraphQL de ponta a ponta, com a classificação dos erros |

## Histórico das mudanças (B1–B6)

Ajustes feitos para o port Android (commit `2dd3ba6`), conforme a [especificação](../Drew%20Speed%20Android%20—%20Especificação%20de%20portabilidade.md):

| # | Mudança |
| --- | --- |
| B1 | Segredos saíram do `application.properties` e viraram variáveis de ambiente. Criado o `.env.example` |
| B2 | Erros classificados com `GraphQlExceptionResolver` e exceções próprias. Acesso anônimo dá `UNAUTHORIZED` |
| B3 | `Workout.update()` aplica as mesmas validações da criação |
| B4 | Removida a query `users`, que expunha todos os usuários |
| B5 | O cadastro recusa e-mail duplicado |
| B6 | `TokenService` com `Instant` e expiração configurável (padrão 2 h) |

> ⚠️ Os segredos antigos continuam no histórico do git. A senha do banco e o segredo JWT de antes precisam ser trocados.

## Pontos de atenção

- `CorsConfig` e o `@CrossOrigin` do `WorkoutController` ainda liberam `http://localhost:4200`, a origem do Angular removido. O app Android não usa CORS, então dá para apagar.
- `src/main/resources/graphql/text.txt` é um arquivo vazio que sobrou e pode ser removido.
- Não há paginação em `workouts` nem limite de tentativas no login.
