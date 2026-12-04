# Drew Speed Android — Especificação de portabilidade

Dec 3, 2026 · @Andrews

## Visão geral

Vamos criar um app Android nativo (Kotlin + Jetpack Compose) que substitui o frontend Angular do [drew-angular-graphql](https://github.com/itsdrews/drew-angular-graphql) e consome o mesmo backend Spring Boot + GraphQL. O backend continua o mesmo; ele só recebe os poucos ajustes descritos na seção de requisitos não funcionais.

- **O que entra:** cadastro, login, sessão persistente, logout, listar, agendar, editar e excluir treinos, e a identidade visual "Drew ⚡Speed" (tema escuro com destaque neon `#D0FF00`).
- **O que fica para depois:** modo offline completo, notificações de lembrete, integração com o Apple Saúde/Mi Fitness e uma versão iOS.
- **Como vamos trabalhar:** em 6 partes, cada uma entregue como um PR que compila e tem testes. Uma parte só começa depois que a anterior foi aceita.

## Inventário do sistema atual

O sistema atual tem duas entidades (User e Workout), um endpoint GraphQL único em `/graphql`, autenticação JWT e três telas.

| Camada | O que existe hoje | Onde fica |
| --- | --- | --- |
| Backend | Spring Boot, Spring GraphQL, Spring Security, JPA e PostgreSQL | `backend/` |
| Autenticação | JWT HMAC256, emissor `runner-training-api`, assunto = e-mail, validade de 2 h, header `Authorization: Bearer` | `TokenService`, `SecurityFilter` |
| Workout | `id`, `title`, `dateTime` (LocalDateTime), `distanceInKm` (Double), `durationInMinutes` (Integer), dono = User | `domain/model/Workout.java` |
| User | `id`, `name`, `email` (único), `password` (BCrypt) | `domain/model/User.java` |
| Frontend | Angular 21 com SSR, Apollo Angular e formulários reativos | `frontend/` |
| Telas | Login, Cadastro, Lista de treinos com modal de criar/editar/excluir e botão flutuante "+" | `features/` |

Regras de negócio que o app precisa respeitar:

1. Para criar um treino, a distância e a duração têm de ser maiores que zero e a data não pode estar no passado. Quem valida isso é o construtor de `Workout`.
2. Cada usuário só vê, edita e exclui os próprios treinos (`findAllByUser`, `findByIdAndUser`).
3. No formulário, o título precisa de pelo menos 3 caracteres, a distância de pelo menos 0,1 km e a duração de pelo menos 1 min. No cadastro, o nome precisa de pelo menos 3 caracteres e a senha de pelo menos 6, e o e-mail tem de ser válido.
4. A edição **não** repete as validações do construtor, porque usa os setters direto. O app deve validar do mesmo jeito nos dois casos.

## Stack e arquitetura Android

A proposta usa a mesma base do seu app [seldon-desafio](https://github.com/itsdrews/seldon-desafio): Clean/Hexagonal, Compose, Coroutines/Flow e CI no GitHub Actions. Assim o padrão fica igual nos dois projetos.

| Preocupação | Escolha | Por quê |
| --- | --- | --- |
| Linguagem / UI | Kotlin 2.x, Jetpack Compose, Material 3 | Nativo e declarativo, cumpre o mesmo papel dos componentes standalone do Angular |
| Cliente GraphQL | Apollo Kotlin 4 com codegen a partir do `schema.graphqls` | Equivale ao Apollo Angular; gera tipos a partir das mesmas queries |
| Injeção de dependência | Hilt | Faz o papel do `inject()` do Angular |
| Estado | ViewModel + `StateFlow` (UDF) | Substitui `BehaviorSubject` e `Subject` do RxJS |
| Navegação | Navigation Compose com rotas tipadas | Substitui o `app.routes.ts` e o `authGuard` |
| Sessão | DataStore guardando o token cifrado com uma chave do Android Keystore | Substitui o `localStorage`, com o token protegido |
| Data e hora | `java.time` + DatePicker/TimePicker do Material 3 | Substitui o `datetime-local` |
| Testes | JUnit 5, MockK, Turbine, Compose UI Test e `MockWebServer` do Apollo | Repete os testes `.spec.ts` existentes |
| Build | Gradle KTS com version catalog, minSdk 26, targetSdk 35 | O minSdk 26 já traz `java.time` sem desugaring |

Os módulos seguem as camadas do backend: `domain`, que guarda os modelos e as regras e não depende de Android, `data`, com Apollo, DataStore e as implementações dos repositórios, e `ui`, com as telas e os ViewModels. A dependência só aponta para dentro, até chegar em `domain`.

## Contrato da API

O app usa as mesmas 6 operações do frontend Angular, num `POST /graphql` com `Authorization: Bearer <token>` em todas as chamadas, exceto `login` e `register`.

| Operação | Tipo | Variáveis | Retorno usado | Autenticação |
| --- | --- | --- | --- | --- |
| `register` | Mutation | `input: UserInput { name, email, password }` | `token`, `user { id name email }` | Não |
| `login` | Mutation | `input: LoginInput { email, password }` | `token`, `user { id name email }` | Não |
| `workouts` | Query | — | `[Workout]` do usuário logado | Sim |
| `scheduleWorkout` | Mutation | `input: WorkoutInput` | `Workout` | Sim |
| `updateWorkout` | Mutation | `id: ID!`, `input: WorkoutInput` | `Workout` | Sim |
| `deleteWorkout` | Mutation | `id: ID!` | `Boolean` | Sim |

O campo `dateTime` vai e volta como string ISO-8601 **sem fuso** (`2026-12-10T06:30:00`), porque o backend usa `LocalDateTime`. O app envia a hora local do aparelho nesse formato e exibe o valor recebido sem converter.

Os erros chegam em `errors[]` com HTTP 200. Hoje elas chegam como \`INTERNAL\_ERROR\` genérico, e o ajuste B2 passa a classificá-las. A partir daí, o app trata \`UNAUTHORIZED\` como sessão expirada, que leva de volta ao login, e mostra os demais erros num snackbar.

## Requisitos funcionais por tela

O app tem 4 telas. O modal do Angular vira uma tela própria de formulário, que no celular é mais confortável para preencher.

### Login

- [ ] Campos de e-mail (com validação de formato) e senha (no mínimo 6 caracteres, com opção de mostrar ou ocultar).
- [ ] O botão "Entrar" fica desabilitado enquanto o formulário é inválido e mostra um indicador de carregamento durante a requisição.
- [ ] Se a autenticação falhar, aparece a mensagem "E-mail ou senha inválidos. Tente novamente."
- [ ] Quando dá certo, o token é salvo, o app vai para a Lista e o Login sai da pilha de navegação.
- [ ] Um link leva para o Cadastro.

### Cadastro

- [ ] Campos de nome (no mínimo 3 caracteres), e-mail e senha (no mínimo 6 caracteres).
- [ ] Quando dá certo, o comportamento é o mesmo do Login: salva o token e vai para a Lista.
- [ ] Quando dá errado, a mensagem aparece na tela. O Angular hoje só registra o erro no console.

### Lista de treinos ("Meus Treinos")

- [ ] Barra superior com "Drew ⚡Speed" e um botão "Sair", que apaga o token e volta ao Login.
- [ ] Cada card mostra a data no formato `dd MMM, HH:mm`, o título, a distância em km e a duração em min.
- [ ] Os treinos aparecem em ordem cronológica, do próximo para o mais distante. O Angular não ordena.
- [ ] Puxar a tela para baixo atualiza a lista. Sem treinos, aparece "Nenhum treino encontrado. Hora de se mexer! ⚡".
- [ ] Tocar num card abre o Formulário em modo edição, e o botão flutuante "+" abre em modo criação.

### Formulário de treino

- [ ] O título da tela muda entre "Agendar Treino" e "Editar Treino".
- [ ] Campos: Atividade, Data (DatePicker), Hora (TimePicker), Distância em km (decimal) e Tempo em min (inteiro).
- [ ] As validações seguem a seção de inventário, e a data não pode estar no passado.
- [ ] Os botões são "Salvar" ou "Atualizar". Na edição também aparece "Excluir Treino", que pede confirmação num AlertDialog.
- [ ] Depois de salvar ou excluir, o app volta para a Lista já atualizada, como faz o `refetchQueries` no Angular.

## Requisitos não funcionais e ajustes no backend

O backend serve ao app quase sem mudanças, mas encontrei 6 pontos no código que precisam de ajuste antes ou durante o port.

| # | Ponto encontrado | Impacto no Android | Ajuste proposto | Parte |
| --- | --- | --- | --- | --- |
| B1 | O segredo do JWT e a senha do Postgres estão commitados em `application.properties` | Risco de segurança, já que o repositório é público | Passar a ler de variáveis de ambiente e trocar o segredo e a senha atuais | 1 |
| B2 | As `RuntimeException` não têm um resolver; o Spring GraphQL as devolve como `INTERNAL_ERROR` genérico | O app não consegue distinguir senha errada, sessão expirada e dado inválido | Criar um `DataFetcherExceptionResolverAdapter` que mapeie para `UNAUTHORIZED`, `BAD_REQUEST` e `NOT_FOUND` | 1 |
| B3 | `updateWorkout` usa setters e pula as validações do construtor | É possível editar um treino para uma data passada ou distância 0 | Mover as validações para um método `update()` da entidade | 1 |
| B4 | A query `users` não exige autenticação | Qualquer pessoa consegue listar nomes e e-mails | Remover a query ou exigir autenticação | 1 |
| B5 | Cadastrar um e-mail que já existe quebra na constraint do banco | Aparece um erro genérico no app | Checar antes com `findByEmail` e retornar um erro claro | 1 |
| B6 | A validade do token é fixada com o fuso `-03:00` e a propriedade `api.security.token.expiration` não é usada | O token pode expirar 1 h antes ou depois do previsto em Manaus (UTC−4) | Usar `Instant.now().plus(...)` lendo a propriedade | 1 |

O CORS (`localhost:4200`) não afeta o app nativo, porque só o navegador aplica essa regra.

Requisitos do app:

- **Rede:** a URL base vem do `BuildConfig`: `http://10.0.2.2:8080/graphql` no emulador em debug e HTTPS em release. Tráfego em texto puro só é permitido na build de debug, via `network_security_config`.
- **Segurança:** o token fica cifrado com o Keystore, nunca aparece em log e é apagado no logout ou quando a sessão expira.
- **Desempenho:** a primeira tela abre em menos de 1 s num aparelho intermediário, e a lista usa `LazyColumn` com `key = id`.
- **Acessibilidade:** todos os elementos clicáveis têm `contentDescription`, área de toque de pelo menos 48 dp e contraste AA no tema escuro.
- **Idioma:** os textos ficam em `strings.xml` em pt-BR, e as datas são formatadas com `Locale("pt", "BR")`.
- **Qualidade:** cada parte entra com testes, e o CI roda `lint`, `ktlint`, os testes unitários e o build a cada PR.

## Plano em partes

São 6 partes em sequência, e cada uma vira um PR com testes e um critério de aceite. A Parte 1 é a próxima e não depende de nenhuma decisão em aberto além de onde o código vai ficar.

&#91;embedded content: plano de port · 6 partes em sequência\]

As Partes 2 e 3 já entregam um app utilizável só para leitura. A 4 completa o que o web faz hoje, e a 5 e a 6 deixam o app pronto para distribuir.

## Decisões em aberto

- [ ] **Onde fica o código:** um módulo `android/` dentro do `drew-angular-graphql` (sugestão, já que o contrato GraphQL fica no mesmo lugar) ou um repositório novo?
- [ ] **Ajustes no backend (B1–B6):** entram todos na Parte 1 ou só B1 e B2, deixando os outros para depois?
- [ ] **Renovação de sessão:** com o token de 2 h, o usuário tem de fazer login de novo com frequência. Vale criar um refresh token agora ou deixar para depois?
- [ ] **Treinos passados:** a lista mostra todos ou só os próximos, com uma aba de histórico?
- [ ] **Distribuição:** só APK de debug por enquanto ou Play Store (o que exige backend com HTTPS)?
